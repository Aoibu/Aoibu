#!/usr/bin/env python3
"""ينزّل بوسترات أفلام المحقق كونان (1 → آخر فيلم) من ويكيبيديا إلى assets/posters/movies/M<n>.webp
يُشغَّل من GitHub Actions (fetch-posters.yml). يحفظ مصدر كل صورة في sources.json."""
import io, json, os, sys, time, urllib.error, urllib.parse, urllib.request
from PIL import Image

OUT = "assets/posters/movies"
UA = "AoibuPosterFetcher/1.0 (https://github.com/Aoibu/Aoibu)"
EN = {
    1: "Case Closed: The Time Bombed Skyscraper", 2: "Case Closed: The Fourteenth Target",
    3: "Case Closed: The Last Wizard of the Century", 4: "Case Closed: Captured in Her Eyes",
    5: "Case Closed: Countdown to Heaven", 6: "Case Closed: The Phantom of Baker Street",
    7: "Case Closed: Crossroad in the Ancient Capital", 8: "Case Closed: Magician of the Silver Sky",
    9: "Case Closed: Strategy Above the Depths", 10: "Case Closed: The Private Eyes' Requiem",
    11: "Case Closed: Jolly Roger in the Deep Azure", 12: "Case Closed: Full Score of Fear",
    13: "Case Closed: The Raven Chaser", 14: "Case Closed: The Lost Ship in the Sky",
    15: "Case Closed: Quarter of Silence", 16: "Case Closed: The Eleventh Striker",
    17: "Case Closed: Private Eye in the Distant Sea", 18: "Case Closed: Dimensional Sniper",
    19: "Case Closed: Sunflowers of Inferno", 20: "Case Closed: The Darkest Nightmare",
    21: "Case Closed: The Crimson Love Letter", 22: "Case Closed: Zero the Enforcer",
    23: "Case Closed: The Fist of Blue Sapphire", 24: "Case Closed: The Scarlet Bullet",
    25: "Case Closed: The Bride of Halloween", 26: "Case Closed: Black Iron Submarine",
    27: "Detective Conan: The Million-dollar Pentagram", 28: "Detective Conan: One-Eyed Flashback",
    29: "Detective Conan: Fallen Angel of the Highway",
}
JA = {29: "名探偵コナン ハイウェイの堕天使"}


def get(url, tries=4):
    for i in range(tries):
        try:
            return _get(url)
        except urllib.error.HTTPError as e:
            if e.code != 429 or i == tries - 1:
                raise
            time.sleep(20 * (i + 1))


def _get(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def page_image(lang, title):
    time.sleep(1.5)  # ويكيبيديا ترفض الطلبات السريعة
    q = urllib.parse.urlencode({"action": "query", "titles": title, "prop": "pageimages", "piprop": "original",
                                "pilicense": "any", "redirects": 1, "format": "json"})
    d = json.loads(get(f"https://{lang}.wikipedia.org/w/api.php?{q}"))
    for p in d.get("query", {}).get("pages", {}).values():
        if p.get("original"):
            return p["original"]["source"], f"https://{lang}.wikipedia.org/wiki/{urllib.parse.quote(p['title'].replace(' ', '_'))}"
    return None, None


def search_image(n):
    time.sleep(1.5)
    q = urllib.parse.urlencode({"action": "query", "list": "search", "format": "json",
                                "srsearch": f"Detective Conan film {n} Case Closed movie", "srlimit": 5})
    d = json.loads(get(f"https://en.wikipedia.org/w/api.php?{q}"))
    for hit in d.get("query", {}).get("search", []):
        src, page = page_image("en", hit["title"])
        if src:
            return src, page
    return None, None


def main():
    os.makedirs(OUT, exist_ok=True)
    srcfile = os.path.join(OUT, "sources.json")
    sources = json.load(open(srcfile)) if os.path.exists(srcfile) else {}
    missing = []
    for n, title in EN.items():
        dst = os.path.join(OUT, f"M{n}.webp")
        try:
            src, page = page_image("en", title)
            if not src and n in JA:
                src, page = page_image("ja", JA[n])
            if not src:
                src, page = search_image(n) if n not in JA else (None, None)
            if not src:
                raise RuntimeError("no image")
            time.sleep(2)
            im = Image.open(io.BytesIO(get(src))).convert("RGB")
            w = 600
            if im.width > w:
                im = im.resize((w, round(im.height * w / im.width)), Image.LANCZOS)
            im.save(dst, "WEBP", quality=84, method=6)
            sources[f"M{n}"] = {"image": src, "page": page}
            print(f"✓ M{n}: {im.width}x{im.height} ← {src}")
        except Exception as e:
            missing.append(n)
            print(f"✗ M{n}: {e}")
    # نسخ عالية الدقة من بوسترات الموقع نفسه (data/movies.json) إن وُجدت
    for it in json.load(open("data/movies.json")):
        u = it.get("poster") or ""
        if not u.startswith("http"):
            continue
        try:
            time.sleep(1)
            im = Image.open(io.BytesIO(get(u))).convert("RGB")
            if im.width > 900:
                im = im.resize((900, round(im.height * 900 / im.width)), Image.LANCZOS)
            im.save(os.path.join(OUT, f"{it['id']}-hd.webp"), "WEBP", quality=86, method=6)
            print(f"✓ {it['id']}-hd: {im.width}x{im.height}")
        except Exception as e:
            print(f"✗ {it['id']}-hd: {e}")
    json.dump(sources, open(srcfile, "w"), ensure_ascii=False, indent=1)
    print("missing:", missing or "none")


if __name__ == "__main__":
    sys.exit(main())
