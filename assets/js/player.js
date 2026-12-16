/* مشغّل أويبو الخاص — يشغّل أي رابط فيديو مباشر (mp4 / webm / m3u8) بدون إعلانات أو مشغّلات خارجية.
   الاستخدام: const p = Aoibu.player(host, { src, poster, title, id, next: { title, url }, onError, onWatched });  p.destroy();
   الواجهة نفسها LTR (شريط الوقت يتقدّم من اليسار مثل كل المشغّلات)، والنصوص العربية داخلها RTL. */
(function () {
  "use strict";
  const A = window.Aoibu || {};
  const store = A.store || { get: (k, d) => d, set: () => {} };
  const HLS_URL = "https://cdn.jsdelivr.net/npm/hls.js@1.5.20/dist/hls.min.js";
  const SPEEDS = [0.5, 0.75, 1, 1.25, 1.5, 2];
  const SKIP = 85; // طول شارة كونان تقريباً
  const P = (d, extra = "") => `<svg viewBox="0 0 24 24" aria-hidden="true" ${extra}>${d}</svg>`;
  const I = {
    play: P('<path d="M7 4.5v15a1 1 0 0 0 1.5.86l12.2-7.5a1 1 0 0 0 0-1.72L8.5 3.64A1 1 0 0 0 7 4.5Z" fill="currentColor" stroke="none"/>'),
    pause: P('<rect x="6" y="4" width="4.2" height="16" rx="1.3" fill="currentColor" stroke="none"/><rect x="13.8" y="4" width="4.2" height="16" rx="1.3" fill="currentColor" stroke="none"/>'),
    back: P('<path d="M11 5 6 9l5 4"/><path d="M6.5 9H14a6 6 0 1 1-5.6 8.2"/><text x="13.6" y="17.6" font-size="7" font-weight="700" fill="currentColor" stroke="none" text-anchor="middle" font-family="system-ui,sans-serif">10</text>'),
    fwd: P('<path d="m13 5 5 4-5 4"/><path d="M17.5 9H10a6 6 0 1 0 5.6 8.2"/><text x="10.4" y="17.6" font-size="7" font-weight="700" fill="currentColor" stroke="none" text-anchor="middle" font-family="system-ui,sans-serif">10</text>'),
    vol: P('<path d="M4 9.5v5h3.5L12 19V5L7.5 9.5H4Z" fill="currentColor"/><path d="M15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13"/>'),
    mute: P('<path d="M4 9.5v5h3.5L12 19V5L7.5 9.5H4Z" fill="currentColor"/><path d="m16 9.5 5 5m0-5-5 5"/>'),
    skip: P('<path d="M4 6v12l8-6-8-6Z" fill="currentColor" stroke="none"/><path d="M12 6v12l8-6-8-6Z" fill="currentColor" stroke="none"/>'),
    speed: P('<path d="M12 13.5 16 9"/><path d="M4.6 18a9 9 0 1 1 14.8 0"/><circle cx="12" cy="13.5" r="1.4" fill="currentColor"/>'),
    pip: P('<rect x="3" y="5" width="18" height="14" rx="2"/><rect x="12" y="11" width="7" height="6" rx="1" fill="currentColor" stroke="none"/>'),
    full: P('<path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/>'),
    exit: P('<path d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"/>'),
    retry: P('<path d="M20 11a8 8 0 1 0-2.3 5.7"/><path d="M20 4v7h-7"/>'),
  };
  const fmt = (s) => {
    if (!isFinite(s) || s < 0) s = 0;
    s = Math.floor(s);
    const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = String(s % 60).padStart(2, "0");
    return h ? `${h}:${String(m).padStart(2, "0")}:${x}` : `${m}:${x}`;
  };
  const touchy = () => matchMedia("(hover: none), (pointer: coarse)").matches;
  let hlsPromise;
  const loadHls = () => hlsPromise || (hlsPromise = new Promise((res, rej) => {
    const s = document.createElement("script"); s.src = HLS_URL; s.async = true;
    s.onload = () => (window.Hls ? res(window.Hls) : rej(new Error("hls"))); s.onerror = rej;
    document.head.appendChild(s);
  }));

  function player(host, o) {
    const key = o.id ? String(o.id) : o.src;
    const root = document.createElement("div");
    root.className = "ap is-paused show-ui";
    root.dir = "ltr";
    root.tabIndex = 0;
    root.setAttribute("role", "region");
    root.setAttribute("aria-label", `مشغّل الفيديو${o.title ? ": " + o.title : ""}`);
    const esc = (t) => String(t == null ? "" : t).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
    const canPip = !!(document.pictureInPictureEnabled || HTMLVideoElement.prototype.webkitSetPresentationMode);
    root.innerHTML = `
      <video playsinline webkit-playsinline preload="metadata" ${o.poster ? `poster="${esc(o.poster)}"` : ""}></video>
      <div class="ap-shade"></div>
      <div class="ap-spin" aria-hidden="true"></div>
      <div class="ap-ripple ap-ripple-l" aria-hidden="true">${I.back}<b>−10</b></div>
      <div class="ap-ripple ap-ripple-r" aria-hidden="true">${I.fwd}<b>+10</b></div>
      <div class="ap-top" dir="rtl"><span class="ap-title" dir="rtl">${esc(o.title || "")}</span><span class="ap-badge" dir="rtl">${esc(o.badge || "")}</span></div>
      <button class="ap-big" type="button" aria-label="تشغيل">${I.play}</button>
      <div class="ap-card ap-resume" dir="rtl" hidden><span>استُؤنفت المشاهدة من حيث توقفت <b class="ap-resume-at"></b></span><div><button type="button" class="ap-pill" data-act="restart">${I.retry} من البداية</button></div></div>
      <div class="ap-card ap-next" dir="rtl" hidden><span class="ap-ring" aria-hidden="true"><svg viewBox="0 0 36 36"><circle cx="18" cy="18" r="16"/><circle class="ap-ring-fill" cx="18" cy="18" r="16" pathLength="100"/></svg><b class="ap-count">10</b></span><small class="ap-next-when">التالي خلال <b class="ap-count2">10</b> ثوانٍ</small><strong class="ap-next-title"></strong><div><button type="button" class="ap-pill is-main" data-act="next">شغّل الآن</button><button type="button" class="ap-pill ap-stay" data-act="stay">إلغاء</button></div></div>
      <div class="ap-card ap-error" dir="rtl" hidden><strong>تعذّر تشغيل الفيديو من هذا السيرفر</strong><small class="ap-error-msg">قد يكون الرابط محذوفاً أو الاتصال ضعيفاً.</small><div><button type="button" class="ap-pill" data-act="retry">${I.retry} إعادة المحاولة</button>${o.onError ? `<button type="button" class="ap-pill is-main" data-act="other">جرّب سيرفر آخر</button>` : ""}</div></div>
      <div class="ap-bar">
        <div class="ap-prog" role="slider" tabindex="0" aria-label="شريط التقدّم" aria-valuemin="0" aria-valuemax="100" aria-valuenow="0">
          <div class="ap-rail"><div class="ap-buf"></div><div class="ap-fill"></div></div><div class="ap-knob"></div><div class="ap-tip">0:00</div>
        </div>
        <div class="ap-row">
          <button type="button" class="ap-btn" data-act="play" aria-label="تشغيل" title="تشغيل (K)">${I.play}</button>
          <button type="button" class="ap-btn" data-act="back" aria-label="رجوع 10 ثوانٍ" title="رجوع 10 ثوانٍ (J / ←)">${I.back}</button>
          <button type="button" class="ap-btn" data-act="fwd" aria-label="تقديم 10 ثوانٍ" title="تقديم 10 ثوانٍ (L / →)">${I.fwd}</button>
          <div class="ap-vol"><button type="button" class="ap-btn" data-act="mute" aria-label="كتم الصوت" title="كتم (M)">${I.vol}</button><input class="ap-vol-range" type="range" min="0" max="1" step="0.05" aria-label="مستوى الصوت"></div>
          <span class="ap-time"><span class="ap-cur">0:00</span><span class="ap-sep"> / </span><span class="ap-dur">0:00</span></span>
          <span class="ap-grow"></span>
          <button type="button" class="ap-btn ap-txt" data-act="skip" aria-label="تخطي الشارة ${SKIP} ثانية" title="تخطي الشارة (+${SKIP} ث)">${I.skip}<span>${SKIP}</span></button>
          <div class="ap-menu-wrap"><button type="button" class="ap-btn ap-txt" data-act="speed" aria-label="سرعة التشغيل" aria-haspopup="true" aria-expanded="false" title="السرعة">${I.speed}<span class="ap-speed-v">1×</span></button>
            <div class="ap-menu" role="menu" dir="rtl" hidden><small>سرعة التشغيل</small>${SPEEDS.map((s) => `<button type="button" role="menuitemradio" data-speed="${s}">${s === 1 ? "عادي" : `<span dir="ltr">${s}×</span>`}</button>`).join("")}</div></div>
          ${canPip ? `<button type="button" class="ap-btn" data-act="pip" aria-label="صورة داخل صورة" title="صورة داخل صورة">${I.pip}</button>` : ""}
          <button type="button" class="ap-btn" data-act="full" aria-label="ملء الشاشة" title="ملء الشاشة (F)">${I.full}</button>
        </div>
      </div>`;
    host.replaceChildren(root);

    const $ = (s) => root.querySelector(s);
    const v = $("video"), prog = $(".ap-prog"), fill = $(".ap-fill"), buf = $(".ap-buf"), knob = $(".ap-knob"), tip = $(".ap-tip");
    const cur = $(".ap-cur"), dur = $(".ap-dur"), big = $(".ap-big"), volR = $(".ap-vol-range"), menu = $(".ap-menu");
    const btn = (a) => root.querySelector(`[data-act="${a}"]`);
    let hls = null, hideT = 0, saveT = 0, countT = 0, resumeT = 0, scrubbing = false, watchedSent = false, destroyed = false;

    /* ---------- المصدر ---------- */
    const VIDEO_TYPES = { mp4: "video/mp4", m4v: "video/mp4", mov: "video/mp4", webm: "video/webm" };
    function setSource() {
      const src = o.src;
      root.classList.add("is-loading");
      if (/\.m3u8(\?|$)/i.test(src) && !v.canPlayType("application/vnd.apple.mpegurl")) {
        loadHls().then((Hls) => {
          if (destroyed) return;
          if (!Hls.isSupported()) return fail("المتصفح لا يدعم هذا النوع من البث.");
          hls = new Hls({ maxBufferLength: 60 });
          hls.on(Hls.Events.ERROR, (_, d) => { if (d.fatal) fail(); });
          hls.loadSource(src); hls.attachMedia(v);
        }).catch(() => fail("تعذّر تحميل مكتبة البث."));
      } else {
        /* نكتب نوع الملف صراحةً (<source type>): سيرفر أويبو (GitHub) يرسل الفيديو بنوع
           application/octet-stream، والآيفون/الآيباد (Safari) يرفض تشغيله إلا إذا عرف أنه video/mp4. */
        const type = VIDEO_TYPES[(src.split(/[?#]/)[0].match(/\.(\w+)$/) || [])[1]?.toLowerCase()];
        if (type) {
          const el = document.createElement("source");
          el.src = src; el.type = type;
          el.addEventListener("error", onMediaError);
          v.appendChild(el); v.load();
        } else v.src = src;
      }
    }
    function clearSource() {
      v.removeAttribute("src");
      v.querySelectorAll("source").forEach((el) => el.remove());
      v.load();
    }

    /* ---------- الحالة ---------- */
    const saved = store.get("player", {});
    v.volume = typeof saved.vol === "number" ? saved.vol : 1;
    v.muted = !!saved.muted;
    v.defaultPlaybackRate = v.playbackRate = SPEEDS.includes(saved.rate) ? saved.rate : 1;
    const remember = () => store.set("player", { vol: v.volume, muted: v.muted, rate: v.playbackRate });
    const positions = () => store.get("pos", {});
    function stamp() { const at = store.get("posAt", {}); at[key] = Date.now(); const ks = Object.keys(at); if (ks.length > 300) delete at[ks[0]]; store.set("posAt", at); }
    let lastSaved = -1;
    function savePos(force) {
      if (!v.duration || (!force && v.paused)) return;
      const all = positions();
      const t = v.currentTime;
      const val = t > 20 && t < v.duration - 60 ? Math.floor(t) : null;
      if (val === lastSaved) return;
      lastSaved = val;
      if (val != null) all[key] = val; else delete all[key];
      const ks = Object.keys(all); if (ks.length > 300) delete all[ks[0]];
      store.set("pos", all); stamp();
      flushWatch();
    }
    /* وقت المشاهدة الفعلي (لإحصائيات «مكتبتي») */
    let watchAcc = 0, lastT = null;
    function flushWatch() { if (watchAcc >= 1 && A.activity) { A.activity.add(key, watchAcc); watchAcc = 0; } }

    function paint() {
      const d = v.duration || 0, t = scrubbing ? scrubT : v.currentTime;
      const p = d ? Math.min(1, t / d) : 0;
      fill.style.transform = `scaleX(${p})`;
      knob.style.left = `${p * 100}%`;
      cur.textContent = fmt(t);
      prog.setAttribute("aria-valuenow", String(Math.round(p * 100)));
      prog.setAttribute("aria-valuetext", `${fmt(t)} من ${fmt(d)}`);
      let b = 0;
      for (let i = 0; i < v.buffered.length; i++) if (v.buffered.start(i) <= v.currentTime + 1) b = Math.max(b, v.buffered.end(i));
      buf.style.transform = `scaleX(${d ? Math.min(1, b / d) : 0})`;
    }
    function syncPlay() {
      const playing = !v.paused && !v.ended;
      root.classList.toggle("is-paused", !playing);
      btn("play").innerHTML = playing ? I.pause : I.play;
      btn("play").setAttribute("aria-label", playing ? "إيقاف مؤقت" : "تشغيل");
      btn("play").title = playing ? "إيقاف مؤقت (K)" : "تشغيل (K)";
      if (playing) poke(); else showUI(true);
    }
    function syncVol() {
      const m = v.muted || v.volume === 0;
      btn("mute").innerHTML = m ? I.mute : I.vol;
      btn("mute").setAttribute("aria-label", m ? "إلغاء الكتم" : "كتم الصوت");
      volR.value = String(v.muted ? 0 : v.volume);
      volR.style.setProperty("--p", `${(v.muted ? 0 : v.volume) * 100}%`);
    }
    function syncRate() {
      $(".ap-speed-v").textContent = `${v.playbackRate}×`;
      menu.querySelectorAll("[data-speed]").forEach((b) => b.setAttribute("aria-checked", String(+b.dataset.speed === v.playbackRate)));
    }
    const isFull = () => (document.fullscreenElement || document.webkitFullscreenElement) === root;
    function syncFull() {
      const f = isFull();
      root.classList.toggle("is-full", f);
      btn("full").innerHTML = f ? I.exit : I.full;
      btn("full").setAttribute("aria-label", f ? "الخروج من ملء الشاشة" : "ملء الشاشة");
    }

    /* ---------- إظهار/إخفاء الأدوات ---------- */
    function showUI(stay) {
      root.classList.add("show-ui");
      clearTimeout(hideT);
      if (!stay && !v.paused) hideT = setTimeout(() => { if (!v.paused && !scrubbing && menu.hidden) root.classList.remove("show-ui"); }, touchy() ? 3000 : 2400);
    }
    const poke = () => showUI(false);
    function hideUI() { if (!v.paused && menu.hidden) { clearTimeout(hideT); root.classList.remove("show-ui"); } }

    /* ---------- أفعال ---------- */
    function play() {
      const r = v.play();
      if (r && r.catch) r.catch(() => { syncPlay(); });
    }
    const toggle = () => (v.paused || v.ended ? play() : v.pause());
    function seekBy(s, side) {
      if (!v.duration) return;
      v.currentTime = Math.max(0, Math.min(v.duration - 0.5, v.currentTime + s));
      paint(); poke();
      if (side) { const r = $(`.ap-ripple-${side}`); r.classList.remove("on"); void r.offsetWidth; r.classList.add("on"); }
    }
    async function toggleFull() {
      try {
        if (isFull()) { await (document.exitFullscreen || document.webkitExitFullscreen).call(document); return; }
        if (root.requestFullscreen) await root.requestFullscreen({ navigationUI: "hide" });
        else if (root.webkitRequestFullscreen) root.webkitRequestFullscreen();
        else if (v.webkitEnterFullscreen) return v.webkitEnterFullscreen(); // آيفون
        if (screen.orientation && screen.orientation.lock && touchy()) screen.orientation.lock("landscape").catch(() => {});
      } catch (e) { if (v.webkitEnterFullscreen) v.webkitEnterFullscreen(); }
    }
    async function togglePip() {
      try {
        if (document.pictureInPictureElement) await document.exitPictureInPicture();
        else if (v.requestPictureInPicture) await v.requestPictureInPicture();
        else if (v.webkitSetPresentationMode) v.webkitSetPresentationMode(v.webkitPresentationMode === "picture-in-picture" ? "inline" : "picture-in-picture");
      } catch (e) { /* غير مدعوم */ }
    }
    function setMenu(open) {
      menu.hidden = !open;
      btn("speed").setAttribute("aria-expanded", String(open));
      if (open) { showUI(true); const c = menu.querySelector('[aria-checked="true"]'); if (c) c.focus(); } else poke();
    }
    function fail(msg) {
      root.classList.remove("is-loading");
      root.classList.add("has-error");
      $(".ap-error").hidden = false;
      if (msg) $(".ap-error-msg").textContent = msg;
      showUI(true);
    }
    function goNext() { if (o.next) location.href = o.next.url + (o.next.url.includes("?") ? "&" : "?") + "play=1"; }
    function cancelNext() { clearInterval(countT); $(".ap-next").hidden = true; }

    root.addEventListener("click", (e) => {
      const a = e.target.closest("[data-act]"), sp = e.target.closest("[data-speed]");
      if (sp) { v.defaultPlaybackRate = v.playbackRate = +sp.dataset.speed; remember(); syncRate(); setMenu(false); return; }
      if (!a) return;
      e.stopPropagation();
      switch (a.dataset.act) {
        case "play": toggle(); break;
        case "back": seekBy(-10); break;
        case "fwd": seekBy(10); break;
        case "skip": seekBy(SKIP); break;
        case "mute": v.muted = !v.muted; if (!v.muted && v.volume === 0) v.volume = 0.6; remember(); break;
        case "speed": setMenu(menu.hidden); break;
        case "pip": togglePip(); break;
        case "full": toggleFull(); break;
        case "restart": v.currentTime = 0; $(".ap-resume").hidden = true; play(); break;
        case "next": goNext(); break;
        case "stay": cancelNext(); break;
        case "retry": $(".ap-error").hidden = true; root.classList.remove("has-error"); if (hls) { hls.destroy(); hls = null; } clearSource(); setSource(); play(); break;
        case "other": o.onError && o.onError(); break;
      }
    });
    big.addEventListener("click", (e) => { e.stopPropagation(); play(); });
    volR.addEventListener("input", () => { v.volume = +volR.value; v.muted = v.volume === 0; remember(); });
    document.addEventListener("click", outside, true);
    function outside(e) { if (!menu.hidden && !e.target.closest(".ap-menu-wrap")) setMenu(false); }

    /* النقر على الصورة: كمبيوتر = تشغيل/إيقاف، دبل كليك = ملء الشاشة. لمس: نقرة = إظهار الأدوات، نقرتان على الطرف = ±10 */
    let lastTap = 0, tapT = 0;
    const surface = (e) => e.target === v || e.target.classList.contains("ap-shade");
    root.addEventListener("pointerup", (e) => {
      if (!surface(e) || e.button > 0) return;
      const now = Date.now(), rect = root.getBoundingClientRect(), x = (e.clientX - rect.left) / rect.width;
      if (e.pointerType === "mouse") {
        if (now - lastTap < 280) { clearTimeout(tapT); toggleFull(); lastTap = 0; return; }
        lastTap = now; tapT = setTimeout(toggle, 220); return;
      }
      if (now - lastTap < 300 && (x < 0.38 || x > 0.62)) { clearTimeout(tapT); seekBy(x < 0.5 ? -10 : 10, x < 0.5 ? "l" : "r"); lastTap = now; return; }
      lastTap = now;
      clearTimeout(tapT);
      tapT = setTimeout(() => { if (root.classList.contains("show-ui") && !v.paused) hideUI(); else poke(); }, 250);
    });
    root.addEventListener("pointermove", (e) => { if (e.pointerType === "mouse") poke(); });
    root.addEventListener("mouseleave", () => hideUI());
    root.addEventListener("focusin", () => showUI(!v.paused ? false : true));

    /* ---------- شريط التقدّم ---------- */
    let scrubT = 0, wasPlaying = false;
    const ratio = (e) => { const r = prog.getBoundingClientRect(); return Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)); };
    function moveTip(e) {
      if (!v.duration) return;
      const p = ratio(e), w = prog.getBoundingClientRect().width;
      tip.textContent = fmt(p * v.duration);
      const half = tip.offsetWidth / 2;
      tip.style.left = `${Math.max(half, Math.min(w - half, p * w))}px`;
    }
    prog.addEventListener("pointerdown", (e) => {
      if (!v.duration) return;
      scrubbing = true; wasPlaying = !v.paused; root.classList.add("is-scrubbing");
      prog.setPointerCapture(e.pointerId);
      scrubT = ratio(e) * v.duration; moveTip(e); paint(); showUI(true);
    });
    prog.addEventListener("pointermove", (e) => { moveTip(e); if (scrubbing) { scrubT = ratio(e) * v.duration; paint(); } });
    const endScrub = () => {
      if (!scrubbing) return;
      scrubbing = false; root.classList.remove("is-scrubbing");
      v.currentTime = scrubT; paint(); if (wasPlaying) play(); poke();
    };
    prog.addEventListener("pointerup", endScrub);
    prog.addEventListener("pointercancel", endScrub);
    prog.addEventListener("keydown", (e) => {
      if (e.key === "ArrowRight" || e.key === "ArrowUp") { seekBy(5); e.preventDefault(); e.stopPropagation(); }
      if (e.key === "ArrowLeft" || e.key === "ArrowDown") { seekBy(-5); e.preventDefault(); e.stopPropagation(); }
      if (e.key === "Home") { v.currentTime = 0; e.preventDefault(); }
      if (e.key === "End" && v.duration) { v.currentTime = v.duration - 1; e.preventDefault(); }
    });

    /* ---------- لوحة المفاتيح ---------- */
    function onKey(e) {
      if (e.altKey || e.ctrlKey || e.metaKey || destroyed) return;
      const t = e.target;
      if (/input|textarea|select/i.test(t.tagName) && !t.classList.contains("ap-vol-range")) return;
      if (t.isContentEditable) return;
      const inside = root.contains(t);
      if (!inside && t !== document.body && t !== document.documentElement) return;
      const k = e.key.toLowerCase();
      const map = {
        " ": () => { if (/^(button|a)$/i.test(t.tagName) && inside) return false; toggle(); },
        k: toggle, j: () => seekBy(-10, "l"), l: () => seekBy(10, "r"),
        arrowleft: () => seekBy(-5, "l"), arrowright: () => seekBy(5, "r"),
        arrowup: () => { if (!inside && !isFull()) return false; v.volume = Math.min(1, v.volume + 0.1); v.muted = false; remember(); poke(); },
        arrowdown: () => { if (!inside && !isFull()) return false; v.volume = Math.max(0, v.volume - 0.1); remember(); poke(); },
        f: toggleFull, m: () => { v.muted = !v.muted; remember(); poke(); },
        escape: () => { if (!menu.hidden) { setMenu(false); } else return false; },
      };
      const fn = map[k]; if (!fn) return;
      if (fn() !== false) e.preventDefault();
    }
    document.addEventListener("keydown", onKey);

    /* ---------- أحداث الفيديو ---------- */
    v.addEventListener("loadedmetadata", () => {
      dur.textContent = fmt(v.duration);
      root.classList.toggle("is-short", v.duration < 150);
      const at = positions()[key];
      if (at && at < v.duration - 60) {
        v.currentTime = at;
        $(".ap-resume-at").textContent = fmt(at);
        $(".ap-resume").hidden = false;
        resumeT = setTimeout(() => { $(".ap-resume").hidden = true; }, 8000);
      }
      paint();
    });
    v.addEventListener("loadeddata", () => root.classList.remove("is-loading"));
    v.addEventListener("waiting", () => root.classList.add("is-loading"));
    v.addEventListener("playing", () => { root.classList.remove("is-loading"); root.classList.add("has-played"); syncPlay(); });
    v.addEventListener("canplay", () => root.classList.remove("is-loading"));
    v.addEventListener("play", syncPlay);
    v.addEventListener("pause", () => { syncPlay(); savePos(true); });
    v.addEventListener("timeupdate", () => {
      if (!scrubbing) paint();
      const ct = v.currentTime;
      if (lastT != null && !v.paused && !v.seeking) { const dt = ct - lastT; if (dt > 0 && dt < 3) watchAcc += dt / (v.playbackRate || 1); }
      lastT = ct;
      if (!watchedSent && v.duration && v.currentTime / v.duration > 0.85) { watchedSent = true; o.onWatched && o.onWatched(); }
    });
    v.addEventListener("progress", paint);
    v.addEventListener("volumechange", syncVol);
    v.addEventListener("ratechange", syncRate);
    v.addEventListener("ended", () => {
      clearTimeout(resumeT); $(".ap-resume").hidden = true;
      const all = positions(); delete all[key]; store.set("pos", all); stamp(); lastSaved = null;
      flushWatch();
      syncPlay();
      if (!o.next) return;
      const auto = store.get("autonext", true);
      const card = $(".ap-next");
      $(".ap-next-title").textContent = o.next.title || "";
      card.classList.toggle("is-manual", !auto);
      card.hidden = false;
      showUI(true);
      clearInterval(countT);
      if (!auto) return;
      const TOTAL = 10;
      let n = TOTAL;
      const tick = () => {
        $(".ap-count").textContent = n; $(".ap-count2").textContent = n;
        card.style.setProperty("--p", String(((TOTAL - n) / TOTAL) * 100));
      };
      tick();
      countT = setInterval(() => { n -= 1; tick(); if (n <= 0) { clearInterval(countT); goNext(); } }, 1000);
    });
    v.addEventListener("seeking", cancelNext);
    /* روابط مؤقتة (مثل GitHub) تنتهي صلاحيتها أثناء المشاهدة: نعيد التحميل ونكمل من نفس الثانية بصمت */
    let lastGood = 0, recovers = 0, recovering = false;
    const mark = () => { if (v.currentTime > 0 && !recovering) lastGood = v.currentTime; };
    v.addEventListener("timeupdate", mark);
    v.addEventListener("seeking", mark);
    v.addEventListener("playing", () => { recovers = 0; recovering = false; if (!playedOnce) { playedOnce = true; o.onPlay && o.onPlay(); } });
    let playedOnce = false;
    function onMediaError() {
      if (hls || destroyed) return;
      if (lastGood > 0 && recovers < 3) {
        recovers += 1; recovering = true;
        const at = lastGood, go = !root.classList.contains("is-paused");
        root.classList.add("is-loading");
        clearSource(); setSource();
        v.addEventListener("loadedmetadata", () => { v.currentTime = at; $(".ap-resume").hidden = true; if (go) play(); }, { once: true });
        return;
      }
      /* ما اشتغل أبداً على هذا الجهاز؟ نحوّل للسيرفر الثاني تلقائياً بدل رسالة الخطأ */
      if (!playedOnce && o.autoFallback && o.onError) { destroyed = true; o.onError(true); return; }
      fail();
    }
    v.addEventListener("error", onMediaError);
    document.addEventListener("fullscreenchange", syncFull);
    document.addEventListener("webkitfullscreenchange", syncFull);
    saveT = setInterval(() => savePos(false), 5000);
    const onHide = () => { savePos(true); flushWatch(); };
    window.addEventListener("pagehide", onHide);

    /* شاشة القفل وسماعات البلوتوث */
    if ("mediaSession" in navigator) {
      try {
        navigator.mediaSession.metadata = new MediaMetadata({ title: o.title || "", artist: o.badge || "Aoibu", album: "المحقق كونان", artwork: o.poster ? [{ src: new URL(o.poster, location.href).href, sizes: "512x512" }] : [] });
        navigator.mediaSession.setActionHandler("seekbackward", () => seekBy(-10));
        navigator.mediaSession.setActionHandler("seekforward", () => seekBy(10));
        navigator.mediaSession.setActionHandler("nexttrack", o.next ? goNext : null);
      } catch (e) { /* متصفح قديم */ }
    }

    syncPlay(); syncVol(); syncRate(); syncFull();
    setSource();
    if (o.autoplay) play();

    return {
      el: root, video: v,
      destroy() {
        destroyed = true;
        savePos(true); flushWatch();
        clearInterval(saveT); clearInterval(countT); clearTimeout(hideT); clearTimeout(tapT); clearTimeout(resumeT);
        document.removeEventListener("keydown", onKey);
        document.removeEventListener("click", outside, true);
        document.removeEventListener("fullscreenchange", syncFull);
        document.removeEventListener("webkitfullscreenchange", syncFull);
        window.removeEventListener("pagehide", onHide);
        if (hls) hls.destroy();
        v.pause(); clearSource();
        root.remove();
      },
    };
  }

  if (window.Aoibu) window.Aoibu.player = player; else window.AoibuPlayer = player;
})();
