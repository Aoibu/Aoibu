#!/usr/bin/env python3
"""يولّد ملفين يحتاجهم الموقع، ويشتغل تلقائياً من GitHub Actions (update-feeds.yml):

1) نسخ مصغّرة من البوسترات  →  assets/thumbs/<kind>-<id>-360.webp و -720.webp
   + data/thumbs.json  ({ "episode:1223": {"src": رابط البوستر الأصلي, "f": اسم الملف, "v": بصمة} })
   الموقع يستخدم النسخة الصغيرة بالهواتف بدل الصورة الأصلية الكبيرة (أسرع بكثير وأقل استهلاك).
   إذا تغيّر رابط البوستر بالـ JSON تنعاد النسخة تلقائياً، وإذا فشل التنزيل يبقى الموقع يعرض الأصلية.

2) data/latest.json  — آخر 10 إضافات. يقرأها خادم أويبو حتى يعرف أكو حلقة جديدة ويرسل إشعار،
   ويقرأها عامل الخدمة (sw.js) حتى يعرض عنوان الحلقة وصورتها بالإشعار.

تشغيل يدوي (اختياري):  pip install pillow && python3 scripts/build_assets.py
"""
import hashlib, io, json, os, re, sys, time, urllib.error, urllib.parse, urllib.request
from PIL import Image, ImageOps

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
THUMBS = os.path.join(ROOT, "assets", "thumbs")
SIZES = (360, 720)
UA = "Mozilla/5.0 (compatible; AoibuThumbs/1.0; +https://github.com/Aoibu/Aoibu)"
KINDS = {"episodes": "episode", "movies": "movie", "manga": "manga"}
DEAD = set()


def load(name):
    with open(os.path.join(ROOT, "data", f"{name}.json"), encoding="utf-8") as f:
        return json.load(f)


def save_json(name, data):
    path = os.path.join(ROOT, "data", f"{name}.json")
    text = json.dumps(data, ensure_ascii=False, indent=1) + "\n"
    old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
    if old != text:
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)
        print(f"✏️  data/{name}.json")


def fetch(src):
    if not re.match(r"^https?://", src):
        path = os.path.normpath(os.path.join(ROOT, src.split("?")[0]))
        if not path.startswith(ROOT):
            raise ValueError("مسار غير صالح")
        return open(path, "rb").read()
    host = ".".join((urllib.parse.urlsplit(src).hostname or "").split(".")[-2:])  # top4top.io / ibb.co
    if os.environ.get("THUMBS_OFFLINE"):
        raise ConnectionError("THUMBS_OFFLINE")
    if host in DEAD:
        raise ConnectionError(f"{host} ما يستجيب — تخطّينا")
    last = None
    for i in range(3):
        try:
            req = urllib.request.Request(src, headers={"User-Agent": UA, "Accept": "image/avif,image/webp,image/*,*/*;q=0.8"})
            with urllib.request.urlopen(req, timeout=40) as r:
                data = r.read(25 * 1024 * 1024 + 1)
                if len(data) > 25 * 1024 * 1024:
                    raise ValueError("الصورة أكبر من 25MB")
                return data
        except urllib.error.HTTPError as e:
            if 400 <= e.code < 500 and e.code != 429:
                raise
            last = e
            time.sleep(2 * (i + 1))
        except (urllib.error.URLError, TimeoutError, ConnectionError) as e:
            last = e
            time.sleep(2 * (i + 1))
    DEAD.add(host)  # الموقع واقف: ما نضيّع وقت على باقي صوره بهالتشغيل
    raise last


def make_thumbs(raw, base):
    im = Image.open(io.BytesIO(raw))
    im = ImageOps.exif_transpose(im)
    if im.mode not in ("RGB", "RGBA"):
        im = im.convert("RGBA" if "transparency" in im.info or im.mode in ("LA", "P") else "RGB")
    for w in SIZES:
        t = im
        if im.width > w:
            t = im.resize((w, max(1, round(im.height * w / im.width))), Image.LANCZOS)
        t.save(os.path.join(THUMBS, f"{base}-{w}.webp"), "WEBP", quality=74, method=6)


def safe(s):
    return re.sub(r"[^A-Za-z0-9.-]", "_", str(s))[:40]


def build_thumbs(sets):
    os.makedirs(THUMBS, exist_ok=True)
    try:
        old = load("thumbs")
    except (FileNotFoundError, json.JSONDecodeError):
        old = {}
    out, made, failed = {}, 0, []
    for name, arr in sets.items():
        kind = KINDS[name]
        for x in arr:
            src = str(x.get("poster") or "").strip()
            if not src or not x.get("id"):
                continue
            key = f"{kind}:{x['id']}"
            base = f"{kind}-{safe(x['id'])}"
            v = hashlib.sha1(src.encode()).hexdigest()[:8]
            prev = old.get(key)
            have = all(os.path.exists(os.path.join(THUMBS, f"{base}-{w}.webp")) for w in SIZES)
            if prev and prev.get("src") == src and prev.get("v") == v and have:
                out[key] = prev
                continue
            try:
                make_thumbs(fetch(src), base)
                out[key] = {"src": src, "f": base, "v": v}
                made += 1
                print(f"🖼️  {key}")
            except Exception as e:  # noqa: BLE001 — أي فشل = نخلي الأصلية
                failed.append(f"{key}: {e}")
    # حذف الملفات اللي ما عادت مستخدمة
    keep = {f"{t['f']}-{w}.webp" for t in out.values() for w in SIZES}
    for f in os.listdir(THUMBS):
        if f.endswith(".webp") and f not in keep:
            os.remove(os.path.join(THUMBS, f))
            print(f"🗑️  {f}")
    save_json("thumbs", dict(sorted(out.items())))
    print(f"النسخ المصغّرة: {len(out)} جاهزة ({made} جديدة)" + (f" — {len(failed)} فشلت (الموقع يعرض الأصلية):" if failed else ""))
    for f in failed:
        print("   ⚠️ ", f)
    return out


def num(x):
    try:
        return float(re.sub(r"[^\d.]", "", str(x.get("number", x.get("id", "")))) or 0)
    except ValueError:
        return 0


def build_latest(sets, thumbs, site_url):
    rows = []
    for name, arr in sets.items():
        kind = KINDS[name]
        for i, x in enumerate(arr):
            if not x.get("id") or not x.get("date"):
                continue
            iid = str(x["id"])
            if kind == "episode":
                label = f"الحلقة {iid}"
            elif kind == "movie":
                label = f"الفيلم {int(num(x)) or iid}"
            else:
                label = "فصل خاص" if x.get("special") else f"الفصل {iid}"
            title = x.get("title") or label
            page = "read.html" if kind == "manga" else "watch.html"
            th = thumbs.get(f"{kind}:{iid}")
            if th:
                image = f"{site_url}assets/thumbs/{th['f']}-720.webp?v={th['v']}"
            else:
                p = str(x.get("poster") or "")
                image = p if re.match(r"^https?://", p) else (site_url + p if p else "")
            rows.append(((str(x["date"]), num(x), i), {
                "k": f"{kind}:{iid}", "kind": kind, "id": iid, "label": label, "title": title,
                "url": f"{site_url}{page}?id={urllib.parse.quote(iid)}", "image": image, "date": str(x["date"]),
            }))
    rows.sort(key=lambda r: r[0], reverse=True)
    save_json("latest", {"items": [r[1] for r in rows[:10]]})


def main():
    sets = {n: load(n) for n in KINDS}
    for n, arr in sets.items():
        if not isinstance(arr, list):
            sys.exit(f"data/{n}.json لازم يكون قائمة")
    site = load("site")
    site_url = (site.get("siteUrl") or "https://aoibu.github.io/Aoibu/").rstrip("/") + "/"
    thumbs = {} if "--no-thumbs" in sys.argv else build_thumbs(sets)
    if "--no-thumbs" in sys.argv:
        try:
            thumbs = load("thumbs")
        except (FileNotFoundError, json.JSONDecodeError):
            thumbs = {}
    build_latest(sets, thumbs, site_url)


if __name__ == "__main__":
    main()
