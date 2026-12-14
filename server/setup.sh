#!/bin/bash
# ============================================================================
#  سيرفر فيديو أويبو — سيرفر خاص ومجاني لملفات الحلقات (بدون إعلانات)
#  يُلصق كاملاً في Oracle Cloud عند إنشاء السيرفر:
#    Create instance ← Show advanced options ← Management ← Initialization script ← Paste
#  عدّل السطور الثلاثة التالية فقط، والباقي يشتغل وحده (حوالي 5 دقائق بعد التشغيل).
# ============================================================================
DOMAIN="aoibu-video.dynv6.net"          # النطاق المجاني (من dynv6.com أو desec.io)
PASSWORD="ChangeMe-Aoibu-2026"          # كلمة سر صفحة الرفع (12 حرفاً على الأقل، إنجليزي وأرقام)
SITE="aoibu.github.io"                  # الموقع المسموح له يشغّل الفيديوهات (يمنع سرقة السيرفر)
# ============================================================================

set -eux
export DEBIAN_FRONTEND=noninteractive
exec > >(tee -a /var/log/aoibu-setup.log) 2>&1

# 1) فتح المنفذين 80 و443 (أوبونتو في أوراكل يغلقهم افتراضياً)
for port in 80 443; do
  iptables -C INPUT -p tcp --dport "$port" -j ACCEPT 2>/dev/null || iptables -I INPUT 1 -p tcp --dport "$port" -j ACCEPT
done
apt-get update
apt-get install -y iptables-persistent curl debian-keyring debian-archive-keyring apt-transport-https gnupg
netfilter-persistent save

# 2) Caddy: يخدم الملفات + شهادة HTTPS مجانية تلقائياً
curl -1sLf https://dl.cloudsmith.io/public/caddy/stable/gpg.key | gpg --dearmor --yes -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
curl -1sLf https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt -o /etc/apt/sources.list.d/caddy-stable.list
apt-get update
apt-get install -y caddy

# 3) File Browser: صفحة رفع وإدارة الملفات من الموبايل
curl -fsSL https://raw.githubusercontent.com/filebrowser/get/master/get.sh | bash
id filebrowser >/dev/null 2>&1 || useradd --system --home /var/lib/filebrowser --shell /usr/sbin/nologin filebrowser
mkdir -p /srv/videos /var/lib/filebrowser
chown filebrowser:filebrowser /srv/videos /var/lib/filebrowser
chmod 755 /srv/videos
DB=/var/lib/filebrowser/filebrowser.db
FB="sudo -u filebrowser /usr/local/bin/filebrowser -d $DB"
if [ ! -f "$DB" ]; then
  $FB config init
  $FB config set --address 127.0.0.1 --port 8080 --root /srv/videos --baseurl /files \
    --branding.name "Aoibu Video" --branding.disableExternal --locale ar \
    --file-mode 0o644 --dir-mode 0o755 --perm.execute=false
  $FB users add admin "$PASSWORD" --perm.admin
fi
cat > /etc/systemd/system/filebrowser.service <<EOF
[Unit]
Description=Aoibu File Browser
After=network.target
[Service]
User=filebrowser
ExecStart=/usr/local/bin/filebrowser -d $DB
Restart=always
[Install]
WantedBy=multi-user.target
EOF

# 4) إعداد Caddy
SITE_RE=$(printf '%s' "$SITE" | sed 's/\./\\./g')
cat > /etc/caddy/Caddyfile <<EOF
$DOMAIN {
	# صفحة رفع الملفات (محمية بكلمة السر): https://$DOMAIN/files
	handle /files* {
		reverse_proxy 127.0.0.1:8080
	}
	# ملفات الفيديو: https://$DOMAIN/اسم-الملف.mp4
	handle {
		@foreign {
			header Referer *
			not header_regexp Referer ^https?://($SITE_RE|$(printf '%s' "$DOMAIN" | sed 's/\./\\./g'))(/|\$)
		}
		respond @foreign "Forbidden" 403
		header Access-Control-Allow-Origin *
		header Cache-Control "public, max-age=604800"
		root * /srv/videos
		file_server
	}
}
EOF
caddy fmt --overwrite /etc/caddy/Caddyfile || true

systemctl daemon-reload
systemctl enable --now filebrowser
systemctl restart caddy
echo "AOIBU-SETUP-DONE https://$DOMAIN/files"
