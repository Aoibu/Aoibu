#!/usr/bin/env bash
# AOIBU Minecraft server - one command install for Ubuntu / Debian (Oracle Cloud, any VPS, or a PC with Ubuntu).
#   curl -fsSL https://raw.githubusercontent.com/Aoibu/Aoibu/main/minecraft/install.sh | bash
# Running it again updates the server and keeps the worlds.
set -euo pipefail

REPO="${REPO:-https://github.com/Aoibu/Aoibu.git}"
BRANCH="${BRANCH:-main}"
DIR="${DIR:-$HOME/aoibu-mc}"
SUDO=""
[ "$(id -u)" -ne 0 ] && SUDO="sudo"

say() { printf '\n\033[1;36m==> %s\033[0m\n' "$*"; }

say "1/5 Installing Docker and git (if missing)"
if ! command -v git >/dev/null 2>&1; then
  $SUDO apt-get update -y && $SUDO apt-get install -y git curl
fi
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | $SUDO sh
fi
$SUDO systemctl enable --now docker >/dev/null 2>&1 || true

say "2/5 Opening the ports on this machine (25565 Java, 19132-19133 Bedrock)"
open_port() { # proto port
  if command -v ufw >/dev/null 2>&1 && $SUDO ufw status 2>/dev/null | grep -q "Status: active"; then
    $SUDO ufw allow "$2/$1" >/dev/null
  fi
  if command -v iptables >/dev/null 2>&1; then
    $SUDO iptables -C INPUT -p "$1" --dport "$2" -j ACCEPT 2>/dev/null || $SUDO iptables -I INPUT -p "$1" --dport "$2" -j ACCEPT
  fi
}
open_port tcp 25565; open_port udp 19132; open_port tcp 19132; open_port udp 19133
if command -v netfilter-persistent >/dev/null 2>&1; then $SUDO netfilter-persistent save >/dev/null 2>&1 || true; fi

say "3/5 Downloading the server files"
if [ -d "$DIR/src/.git" ]; then
  git -C "$DIR/src" fetch --depth 1 origin "$BRANCH" && git -C "$DIR/src" reset --hard FETCH_HEAD
else
  mkdir -p "$DIR"
  git clone --depth 1 --branch "$BRANCH" "$REPO" "$DIR/src"
fi
cd "$DIR/src/minecraft"

say "4/5 Settings"
if [ ! -f .env ]; then
  cp .env.example .env
  MEM_MB=$(awk '/MemTotal/ {print int($2/1024)}' /proc/meminfo)
  MC_MB=$(( MEM_MB * 70 / 100 - 512 ))
  [ "$MC_MB" -gt 10240 ] && MC_MB=10240
  [ "$MC_MB" -lt 1536 ] && MC_MB=1536
  sed -i "s/^MC_MEMORY=.*/MC_MEMORY=${MC_MB}M/" .env
  IP=$(curl -fsS --max-time 5 https://api.ipify.org || true)
  [ -n "$IP" ] && sed -i "s/^SERVER_ADDRESS=.*/SERVER_ADDRESS=$IP/" .env
fi
echo "Settings file: $DIR/src/minecraft/.env"
grep -E '^(MC_MEMORY|SERVER_ADDRESS|MC_ONLINE_MODE)=' .env

say "5/5 Building and starting (first time: about 5 minutes)"
$SUDO docker compose up -d --build

IP=$(grep '^SERVER_ADDRESS=' .env | cut -d= -f2)
cat <<MSG

  ✅ The server is starting. Follow the log with:
       cd $DIR/src/minecraft && $SUDO docker compose logs -f
     It is ready when you see: Done (...)! For help, type "help"

  Java:     ${IP:-YOUR_IP}            (port 25565)
  Bedrock:  ${IP:-YOUR_IP}  port 19132

  Oracle Cloud: also open the ports in the web console
  (Networking > Virtual Cloud Networks > your VCN > Security Lists > Add Ingress Rules):
    TCP 25565, UDP 19132, TCP 19132, UDP 19133  from 0.0.0.0/0

  Become admin:  $SUDO docker exec aoibu-mc rcon-cli op YOUR_NAME
MSG
