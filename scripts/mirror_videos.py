#!/usr/bin/env python3
"""ينسخ الحلقات/الأفلام من Google Drive أو Mega إلى «سيرفر أويبو» (GitHub Releases لنفس المستودع)
ويحدّث حقل video في data/*.json تلقائياً. يشتغل داخل GitHub Actions (mirror-videos.yml).

  python3 scripts/mirror_videos.py              ← كل عنصر قيمته "video": "auto"
  python3 scripts/mirror_videos.py --ids 1223   ← أرقام محددة (1200-1223 ، M28 ، all)
  python3 scripts/mirror_videos.py --check      ← يطبع عدد العناصر المنتظرة فقط
"""
import argparse, glob, json, os, re, shutil, subprocess, sys, time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = {"episodes": "data/episodes.json", "movies": "data/movies.json"}
REPO = os.environ.get("REPO") or os.environ.get("GITHUB_REPOSITORY") or "Aoibu/Aoibu"
WORK = os.path.join(os.environ.get("RUNNER_TEMP", "/tmp"), "aoibu-mirror")
CAP = int(os.environ.get("CAP_BYTES") or 1.95 * 1024 ** 3)  # حد GitHub لكل ملف 2 جيجا
BUDGET = float(os.environ.get("BUDGET_MIN", "320")) * 60
T0 = time.time()


# ---------- نفس تنسيق ملفات البيانات حرفياً (مطابق للوحة النشر) ----------
def j(v):
    return json.dumps(v, ensure_ascii=False)


def fmt_item(d, ind="  "):
    lines = []
    for k, v in d.items():
        if isinstance(v, list) and v and isinstance(v[0], dict):
            inner = ",\n".join(ind + "    " + j(x) for x in v)
            lines.append(f"{ind}  {j(k)}: [\n{inner}\n{ind}  ]")
        elif isinstance(v, dict) and k in ("team", "endpoints", "announcement"):
            inner = ",\n".join(f"{ind}    {j(a)}: {j(b)}" for a, b in v.items())
            lines.append(f"{ind}  {j(k)}: {{\n{inner}\n{ind}  }}")
        else:
            lines.append(f"{ind}  {j(k)}: {j(v)}")
    return ind + "{\n" + ",\n".join(lines) + "\n" + ind + "}"


def dump(arr):
    out = "[\n" + ",\n".join(fmt_item(x) for x in arr) + "\n]\n"
    json.loads(out)
    return out


def load(name):
    with open(os.path.join(ROOT, DATA[name]), encoding="utf-8") as f:
        return json.load(f)


def save(name, arr):
    with open(os.path.join(ROOT, DATA[name]), "w", encoding="utf-8") as f:
        f.write(dump(arr))


def with_video(item, url):
    """يضيف/يحدّث video بنفس ترتيب لوحة النشر (بعد poster)."""
    if "video" in item:
        item["video"] = url
        return item
    out, done = {}, False
    for k, v in item.items():
        if not done and k in ("drive", "mega", "servers", "downloads", "raw", "sub", "softsub", "trailer", "story", "note", "credits"):
            out["video"] = url
            done = True
        out[k] = v
    if not done:
        out["video"] = url
    return out


# ---------- أدوات ----------
def run(cmd, **kw):
    print("$", " ".join(cmd) if isinstance(cmd, list) else cmd, flush=True)
    return subprocess.run(cmd, check=True, **kw)


def out(cmd):
    return subprocess.run(cmd, check=True, capture_output=True, text=True).stdout


def git_sync_write(name, iid, value):
    """يسحب آخر نسخة من main، يحدّث عنصر واحد، ويدفع (مع إعادة المحاولة عند التعارض)."""
    for attempt in range(6):
        run(["git", "fetch", "-q", "origin", "main"])
        run(["git", "reset", "-q", "--hard", "origin/main"])
        arr = load(name)
        hit = False
        for i, it in enumerate(arr):
            if str(it.get("id")).lower() == iid.lower():
                if it.get("video") == value:
                    return True
                arr[i] = with_video(it, value)
                hit = True
        if not hit:
            print(f"  ! {iid} لم يعد موجوداً في {name}")
            return False
        save(name, arr)
        run(["git", "add", DATA[name]])
        msg = f"سيرفر أويبو: رابط مباشر لـ {iid}" if value.startswith("http") else f"سيرفر أويبو: تعذّر نسخ {iid}"
        run(["git", "commit", "-q", "-m", msg])
        if subprocess.run(["git", "push", "-q", "origin", "HEAD:main"]).returncode == 0:
            return True
        time.sleep(3 + attempt * 4)
    return False


# ---------- اختيار المصدر ----------
def drive_id(u):
    m = re.search(r"drive\.google\.com/(?:file/d/|open\?id=|uc\?(?:export=\w+&)?id=)([\w-]{20,})", u or "")
    return m.group(1) if m else None


def is_mega(u):
    return bool(re.search(r"mega\.nz/(file/|folder/|embed/|#!|#F!)", u or ""))


def is_mediafire(u):
    return bool(re.search(r"^https?://(www\.)?mediafire\.com/file/", u or ""))


def is_direct(u):
    return bool(re.search(r"^https?://[^?#]+\.(mp4|mkv|m4v|webm|mov)(\?|#|$)", u or "", re.I))


def kind_of(u):
    if drive_id(u):
        return "drive"
    if is_mega(u):
        return "mega"
    if is_mediafire(u):
        return "mediafire"
    if is_direct(u):
        return "direct"
    return None


def sources(it):
    """كل الروابط اللي نقدر ننزّل منها: Drive و Mega و MediaFire وملفات mp4 مباشرة —
    من حقول drive/mega والتحميل والسيرفرات. Drive أولاً لأنه الأسرع."""
    cands = [it.get("drive"), it.get("mega")]
    cands += [d.get("url") for d in it.get("downloads") or [] if isinstance(d, dict)]
    cands += [s.get("url") for s in it.get("servers") or [] if isinstance(s, dict)]
    seen, res = set(), []
    for u in cands:
        if u and u not in seen and kind_of(u):
            seen.add(u)
            res.append(u)
    order = {"drive": 0, "mediafire": 1, "direct": 2, "mega": 3}
    return sorted(res, key=lambda u: order[kind_of(u)])


UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"


def curl_to(url, dest):
    name = os.path.join(dest, "video.bin")
    run(["curl", "-fL", "--retry", "3", "-sS", "-A", UA, "-o", name, url])
    return name


def mediafire_link(url):
    page = out(["curl", "-fsSL", "--retry", "3", "-A", UA, url])
    m = re.search(r'href="(https?://download\d*\.mediafire\.com/[^"]+)"', page)
    if m:
        return m.group(1)
    m = re.search(r'data-scrambled-url="([^"]+)"', page)
    if m:
        import base64
        return base64.b64decode(m.group(1)).decode()
    raise RuntimeError("ما لقيت رابط التحميل في صفحة MediaFire (الملف محذوف أو خاص؟)")


def mega_link(u):
    m = re.search(r"mega\.nz/embed/([\w-]+)#([\w-]+)", u)
    return f"https://mega.nz/file/{m.group(1)}#{m.group(2)}" if m else u


def download(url, dest, num=None):
    os.makedirs(dest, exist_ok=True)
    before = set(os.listdir(dest))
    k = kind_of(url)
    if k == "drive":
        run(["gdown", "--quiet", "--continue", drive_id(url), "-O", dest + "/"])
    elif k == "mega":
        run(["megatools", "dl", "--no-progress", "--path", dest, mega_link(url)])
    elif k == "mediafire":
        curl_to(mediafire_link(url), dest)
    else:
        curl_to(url, dest)
    files = [os.path.join(dest, f) for f in set(os.listdir(dest)) - before
             if not f.endswith((".part", ".megatmp")) and os.path.isfile(os.path.join(dest, f))]
    if not files:
        raise RuntimeError("لم يتم تحميل أي ملف")
    if len(files) > 1 and num:  # رابط مجلد نزّل أكثر من ملف → نختار ملف هذه الحلقة بالاسم
        mine = [f for f in files if re.search(rf"(?<!\d){re.escape(num)}(?!\d)", os.path.basename(f))]
        if len(mine) != 1:
            raise RuntimeError(f"المجلد فيه {len(files)} ملفات وما قدرت أحدد ملف الحلقة {num}")
        files = mine
    path = max(files, key=os.path.getsize)
    if os.path.getsize(path) < 5 * 1024 * 1024:
        raise RuntimeError(f"الملف صغير جداً ({os.path.getsize(path)} بايت) — غالباً صفحة خطأ وليس فيديو")
    return path


# ---------- التحويل إلى MP4 يشتغل على كل الأجهزة ----------
def probe(path):
    d = json.loads(out(["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", path]))
    st = d.get("streams", [])
    v = next((s for s in st if s.get("codec_type") == "video" and not s.get("disposition", {}).get("attached_pic")), None)
    a = next((s for s in st if s.get("codec_type") == "audio"), None)
    subs = [s for s in st if s.get("codec_type") == "subtitle" and s.get("codec_name") in ("ass", "ssa", "subrip", "mov_text", "webvtt")]
    return v, a, subs, float(d.get("format", {}).get("duration") or 0)


def convert(src, dst):
    v, a, subs, dur = probe(src)
    if not v:
        raise RuntimeError("لا يوجد مسار فيديو في الملف")
    print(f"  video={v.get('codec_name')} {v.get('width')}x{v.get('height')} {v.get('pix_fmt')} audio={a and a.get('codec_name')} subs={len(subs)} dur={dur:.0f}s size={os.path.getsize(src)/1e6:.0f}MB", flush=True)
    vf = []
    if subs:  # ترجمة منفصلة داخل الملف → نحرقها على الصورة (مع خطوطها المرفقة)
        pick = next((s for s in subs if (s.get("tags", {}).get("language") or "").lower() in ("ara", "ar")), subs[0])
        fonts = os.path.join(WORK, "fonts")
        shutil.rmtree(fonts, ignore_errors=True)
        os.makedirs(fonts)
        subprocess.run(["ffmpeg", "-v", "error", "-dump_attachment:t", "", "-i", os.path.abspath(src)], cwd=fonts)
        idx = subs.index(pick)
        esc = src.replace("\\", "\\\\").replace(":", "\\:").replace("'", "\\'")
        vf.append(f"subtitles='{esc}':si={idx}:fontsdir='{fonts}'")
    copy_v = not vf and v.get("codec_name") == "h264" and v.get("pix_fmt") in ("yuv420p", "yuvj420p")
    copy_a = a is not None and a.get("codec_name") == "aac"

    def encode(bitrate=None):
        cmd = ["ffmpeg", "-y", "-v", "error", "-stats", "-i", src, "-map", "0:v:0"]
        if a is not None:
            cmd += ["-map", "0:a:0"]
        if copy_v and not bitrate:
            cmd += ["-c:v", "copy"]
        else:
            if vf:
                cmd += ["-vf", ",".join(vf)]
            cmd += ["-c:v", "libx264", "-preset", "veryfast", "-pix_fmt", "yuv420p", "-profile:v", "high"]
            cmd += (["-b:v", str(bitrate), "-maxrate", str(int(bitrate * 1.5)), "-bufsize", str(bitrate * 2)] if bitrate else ["-crf", "21"])
        if a is not None:
            cmd += (["-c:a", "copy"] if copy_a and not bitrate else ["-c:a", "aac", "-b:a", "160k", "-ac", "2"])
        cmd += ["-sn", "-dn", "-map_metadata", "-1", "-movflags", "+faststart", dst]
        run(cmd)

    encode()
    if os.path.getsize(dst) > CAP:
        if not dur:
            raise RuntimeError("الملف أكبر من 2 جيجا ولا يمكن معرفة مدته")
        br = int((CAP * 0.97 * 8) / dur - 170_000)
        print(f"  الملف أكبر من 2 جيجا → إعادة الضغط بمعدل {br // 1000}kbps", flush=True)
        encode(bitrate=max(br, 400_000))
        if os.path.getsize(dst) > CAP:
            raise RuntimeError("تعذّر تصغير الملف تحت 2 جيجا")


# ---------- الرفع ----------
def upload(iid, label, path):
    tag = f"v-{iid}"
    name = f"{iid}.mp4"
    if subprocess.run(["gh", "release", "view", tag, "-R", REPO], capture_output=True).returncode != 0:
        run(["gh", "release", "create", tag, "-R", REPO, "--prerelease", "--latest=false",
             "--title", f"{label} — سيرفر أويبو", "--notes", f"ملف المشاهدة المباشرة لـ {label} على موقع أويبو (المشغّل الخاص).\nهذا الإصدار يُدار تلقائياً من لوحة النشر — لا تحذفه."])
    final = os.path.join(os.path.dirname(path), name)
    if path != final:
        os.replace(path, final)
    run(["gh", "release", "upload", tag, final, "-R", REPO, "--clobber"])
    return f"https://github.com/{REPO}/releases/download/{tag}/{name}"


def label_of(kind, it):
    return f"الفيلم {it.get('number', it['id'])}" if kind == "movies" else f"الحلقة {it['id']}"


def wanted(spec, iid, num):
    if spec.strip().lower() == "all":
        return True
    for part in re.split(r"[,\s،]+", spec.strip()):
        if not part:
            continue
        m = re.fullmatch(r"(\d+)-(\d+)", part)
        if m and re.fullmatch(r"\d+(\.\d+)?", iid) and int(m.group(1)) <= float(iid) <= int(m.group(2)):
            return True
        if part.lower() == iid.lower():
            return True
    return False


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ids", default="")
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    os.chdir(ROOT)
    todo = []
    for kind in DATA:
        for it in load(kind):
            iid, v = str(it.get("id")), it.get("video")
            if args.ids.strip():
                ok = wanted(args.ids, iid, it.get("number")) and (args.force or not (v or "").startswith("http"))
            else:
                ok = v == "auto"
            if ok:
                todo.append((kind, it))
    todo.sort(key=lambda t: (t[0] == "movies", -float(t[1].get("number") or 0)))  # الأحدث أولاً، والأفلام آخراً
    print(f"عناصر للنسخ: {len(todo)} — {', '.join(str(i['id']) for _, i in todo)}", flush=True)
    if args.check:
        with open(os.environ.get("GITHUB_OUTPUT", os.devnull), "a") as f:
            f.write(f"count={len(todo)}\n")
        return
    done, failed = [], []
    for kind, it in todo:
        iid = str(it["id"])
        if time.time() - T0 > BUDGET:
            print(f"⏱ انتهى الوقت المسموح — الباقي يُكمَل في التشغيل القادم (يبدأ من {iid})")
            break
        print(f"\n===== {kind} {iid} =====", flush=True)
        srcs = sources(it)
        if not srcs:
            print("  ! لا يوجد رابط Drive أو Mega أو MediaFire أو ملف mp4 مباشر لهذا العنصر")
            failed.append(iid)
            if it.get("video") == "auto":
                git_sync_write(kind, iid, "failed")
            continue
        shutil.rmtree(WORK, ignore_errors=True)
        os.makedirs(WORK)
        url, err = None, None
        for s in srcs:
            try:
                src = download(s, os.path.join(WORK, "in"), str(it.get("number") or "") or None)
                dst = os.path.join(WORK, "out.mp4")
                convert(src, dst)
                os.remove(src)
                url = upload(iid, label_of(kind, it), dst)
                break
            except Exception as e:  # نجرّب المصدر التالي
                err = e
                print(f"  ✗ {s[:60]}…: {e}", flush=True)
        if url and git_sync_write(kind, iid, url):
            print(f"  ✓ {url}")
            done.append(iid)
        else:
            failed.append(iid)
            print(f"  ✗ فشل {iid}: {err}")
            if it.get("video") == "auto":
                git_sync_write(kind, iid, "failed")
    shutil.rmtree(WORK, ignore_errors=True)
    summary = f"### سيرفر أويبو\n- ✅ تم: {', '.join(done) or '—'}\n- ❌ فشل: {', '.join(failed) or '—'}\n"
    print("\n" + summary)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as f:
            f.write(summary)
    if failed and not done:
        sys.exit(1)


if __name__ == "__main__":
    main()
