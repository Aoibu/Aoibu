/* ==========================================================================
   Aoibu | مكتبة كونان — الكود المشترك لكل الصفحات
   - يحمّل البيانات من مجلد data/ (ملفات JSON)
   - يرسم الهيدر والفوتر وشريط الجوال والبحث الشامل
   - لا تحتاج تعديل هذا الملف لإضافة حلقات؛ عدّل ملفات data/*.json فقط
   ========================================================================== */
(function () {
  "use strict";

  const DATA_VERSION = "2"; // غيّره لو أردت إجبار المتصفحات على تحميل البيانات من جديد
  const STORE = "aoibu:";

  /* ---------------- أدوات عامة ---------------- */
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));
  const esc = (s) => String(s == null ? "" : s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const store = {
    get(k, d) { try { const v = localStorage.getItem(STORE + k); return v == null ? d : JSON.parse(v); } catch (e) { return d; } },
    set(k, v) { try { localStorage.setItem(STORE + k, JSON.stringify(v)); } catch (e) { /* وضع خاص */ } },
  };
  const qs = (k) => new URLSearchParams(location.search).get(k);

  /* أيقونات SVG */
  const ICONS = {
    home: '<path d="M3 10.5 12 3l9 7.5"/><path d="M5 9.5V21h14V9.5"/><path d="M10 21v-6h4v6"/>',
    tv: '<rect x="3" y="5" width="18" height="13" rx="2"/><path d="m8 21 4-3 4 3"/>',
    film: '<rect x="3" y="3" width="18" height="18" rx="2"/><path d="M7 3v18M17 3v18M3 8h4M3 16h4M17 8h4M17 16h4M3 12h18"/>',
    book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20V3H6.5A2.5 2.5 0 0 0 4 5.5z"/><path d="M4 19.5A2.5 2.5 0 0 0 6.5 22H20v-5"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
    moon: '<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/>',
    play: '<path d="M7 4.5v15a1 1 0 0 0 1.5.86l12.5-7.5a1 1 0 0 0 0-1.72L8.5 3.64A1 1 0 0 0 7 4.5z"/>',
    download: '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
    share: '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="m8.6 13.5 6.8 4M15.4 6.5l-6.8 4"/>',
    flag: '<path d="M4 22V4"/><path d="M4 4h13l-2 4 2 4H4"/>',
    next: '<path d="m15 18-6-6 6-6"/>',
    prev: '<path d="m9 18 6-6-6-6"/>',
    check: '<path d="M20 6 9 17l-5-5"/>',
    close: '<path d="M18 6 6 18M6 6l12 12"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 8h.01M11 12h1v5h1"/>',
    file: '<path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><path d="M14 3v6h6"/><path d="M8 13h8M8 17h5"/>',
    users: '<circle cx="9" cy="8" r="4"/><path d="M2 21a7 7 0 0 1 14 0"/><path d="M16 4a4 4 0 0 1 0 8M22 21a7 7 0 0 0-4-6.3"/>',
    chat: '<path d="M21 12a8 8 0 0 1-11.6 7.1L3 21l1.9-6.4A8 8 0 1 1 21 12z"/>',
    star: '<path d="m12 3 2.8 5.7 6.2.9-4.5 4.4 1 6.2L12 17.3 6.5 20.2l1-6.2L3 9.6l6.2-.9z"/>',
    heart: '<path d="M20.8 5.6a5.5 5.5 0 0 0-7.8 0L12 6.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 22l7.8-7.6 1-1a5.5 5.5 0 0 0 0-7.8z"/>',
    reply: '<path d="M9 14 4 9l5-5"/><path d="M4 9h10a6 6 0 0 1 6 6v5"/>',
    expand: '<path d="M8 3H5a2 2 0 0 0-2 2v3M21 8V5a2 2 0 0 0-2-2h-3M3 16v3a2 2 0 0 0 2 2h3M16 21h3a2 2 0 0 0 2-2v-3"/>',
    theater: '<rect x="2" y="6" width="20" height="12" rx="2"/>',
    server: '<rect x="3" y="4" width="18" height="7" rx="2"/><rect x="3" y="13" width="18" height="7" rx="2"/><path d="M7 7.5h.01M7 16.5h.01"/>',
    external: '<path d="M15 3h6v6"/><path d="M10 14 21 3"/><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/>',
    list: '<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>',
    eye: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
    shuffle: '<path d="M16 3h5v5M4 20 21 3M21 16v5h-5M15 15l6 6M4 4l5 5"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    sparkle: '<path d="M12 3v4M12 17v4M3 12h4M17 12h4M5.6 5.6l2.8 2.8M15.6 15.6l2.8 2.8M5.6 18.4l2.8-2.8M15.6 8.4l2.8-2.8"/>',
    telegram: '<path d="M21.5 4.5 2.5 11.8l6.2 2.1 2.3 6.6 3.5-4.3 5 3.7z"/><path d="m8.7 13.9 9.3-6.4-6.9 8.1"/>',
    x: '<path d="M4 4l16 16M20 4 4 20"/>',
    bookmark: '<path d="M6 3h12v18l-6-4.5L6 21z"/>',
    bell: '<path d="M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/>',
    cloud: '<path d="M17.5 19H7a5 5 0 1 1 1.1-9.9A6 6 0 0 1 19.6 11 4 4 0 0 1 17.5 19z"/>',
    sync: '<path d="M21 12a9 9 0 0 1-15.5 6.2L3 16"/><path d="M3 12a9 9 0 0 1 15.5-6.2L21 8"/><path d="M21 3v5h-5M3 21v-5h5"/>',
    gear: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
    trash: '<path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/>',
    chart: '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
    flame: '<path d="M12 22c4 0 7-2.7 7-7 0-4-3-6.5-4-9.5-1 2-2 3-3.5 3.5C12 6 11 4 9 2c0 4-4 6.5-4 12 0 4.3 3 8 7 8z"/>',
    bolt: '<path d="M13 2 4 14h7l-1 8 9-12h-7z"/>',
  };
  const icon = (name, cls = "") => `<svg class="icon ${cls}" viewBox="0 0 24 24" aria-hidden="true">${ICONS[name] || ""}</svg>`;

  /* ---------------- تطبيع النص العربي للبحث ---------------- */
  const AR_DIGITS = "٠١٢٣٤٥٦٧٨٩";
  function norm(s) {
    return String(s || "")
      .toLowerCase()
      .replace(/[٠-٩]/g, (d) => AR_DIGITS.indexOf(d))
      .replace(/[ً-ٰٟـ]/g, "") // تشكيل وتطويل
      .replace(/[أإآٱ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه").replace(/ؤ/g, "و").replace(/ئ/g, "ي")
      .replace(/[^\w؀-ۿ\s.]/g, " ")
      .replace(/\s+/g, " ").trim();
  }

  /* ---------------- الأنواع ---------------- */
  const TYPES = {
    manga: { label: "مانجا", cls: "badge-manga", long: "حلقة من المانجا (أساسية)" },
    filler: { label: "فلر", cls: "badge-filler", long: "حلقة فلر (غير أساسية)" },
    remaster: { label: "مُعاد إنتاجها", cls: "badge-remaster", long: "حلقة كلاسيكية مُعاد إنتاجها" },
    special: { label: "خاصة", cls: "badge-special", long: "حلقة خاصة" },
  };

  /* ---------------- تحويل الروابط تلقائياً ---------------- */
  const driveId = (u) => (String(u || "").match(/drive\.google\.com\/(?:file\/d\/|open\?id=|uc\?id=)([\w-]+)/) || [])[1];
  const megaKey = (u) => (String(u || "").match(/mega\.nz\/(?:file|embed)\/([^/?\s]+)/) || [])[1];
  function toEmbed(u) {
    u = String(u || "").trim();
    const d = driveId(u);
    if (d) return `https://drive.google.com/file/d/${d}/preview`;
    const m = megaKey(u);
    if (m) return `https://mega.nz/embed/${m}`;
    const yt = u.match(/(?:youtu\.be\/|youtube\.com\/(?:watch\?v=|embed\/|shorts\/))([\w-]{6,})/);
    if (yt) return `https://www.youtube.com/embed/${yt[1]}`;
    return u;
  }
  const isDirect = (u) => /\.(mp4|webm|m4v|mov|m3u8)(\?|#|$)/i.test(String(u || ""));
  function hostName(u) {
    const map = [["drive.google", "Google Drive"], ["mega.nz", "Mega"], ["mediafire", "MediaFire"], ["gofile", "Gofile"], ["tokyoinsider", "TokyoInsider"], ["streamtape", "Streamtape"], ["4shared", "4Shared"], ["4s.io", "4Shared"], ["subsource", "Subsource"], ["subdl", "SubDL"], ["nyaa", "Nyaa"], ["wistia", "Wistia"], ["vimeo", "Vimeo"], ["movearnpre", "EarnVids"], ["mivalyo", "EarnVids"], ["jumpshare", "Jumpshare"], ["youtube", "YouTube"], ["cubari", "Cubari"]];
    const hit = map.find(([k]) => String(u).includes(k));
    if (hit) return hit[1];
    try { return new URL(u).hostname.replace(/^www\./, ""); } catch (e) { return "رابط"; }
  }

  /* يحوّل عنصر JSON إلى شكل كامل (سيرفرات/تحميل/سوفت سب) */
  function expand(item, kind) {
    const it = Object.assign({}, item);
    it.kind = kind;
    it.id = String(it.id);
    if (it.number == null) it.number = parseFloat(it.id.replace(/[^\d.]/g, "")) || 0;
    const servers = [], downloads = [], soft = [];
    /* سيرفر أويبو: رابط فيديو مباشر يشتغل على المشغّل الخاص (بدون إعلانات) */
    if (it.video && /^https?:\/\//i.test(it.video)) {
      servers.push({ name: "سيرفر أويبو", note: it.videoNote || "بدون إعلانات", url: String(it.video).trim(), direct: true });
      if (!/\.m3u8(\?|$)/i.test(it.video)) downloads.push({ host: "سيرفر أويبو", quality: it.videoNote || it.quality || "تحميل مباشر", url: String(it.video).trim() });
    }
    if (it.drive) {
      servers.push({ name: "Google Drive", note: "متعدد الجودات", url: toEmbed(it.drive) });
      downloads.push({ host: "Google Drive", quality: it.quality || "1080p", url: it.drive });
    }
    if (it.mega) {
      servers.push({ name: "Mega", note: it.quality || "1080p", url: toEmbed(it.mega) });
      downloads.push({ host: "Mega", quality: it.quality || "1080p", url: it.mega });
    }
    (it.servers || []).forEach((s) => s && s.url && servers.push({ name: s.name || hostName(s.url), note: s.note || "", url: toEmbed(s.url), direct: isDirect(s.url) }));
    (it.downloads || []).forEach((d) => d && d.url && downloads.push({ host: d.host || hostName(d.url), quality: d.quality || d.format || "", url: d.url }));
    if (it.raw) soft.push({ label: "الفيديو الخام (RAW)", kind: "raw", url: it.raw });
    if (it.sub) soft.push({ label: "ملف الترجمة (ASS)", kind: "sub", url: it.sub });
    (it.softsub || []).forEach((s) => s && s.url && soft.push({ label: s.label || hostName(s.url), kind: /ترجمة|sub/i.test(s.label || "") ? "sub" : "raw", url: s.url }));
    it._servers = servers; it._downloads = downloads; it._soft = soft;
    it._title = it.title || (kind === "manga" ? (it.special ? "فصل خاص" : `الفصل ${it.number}`) : `الحلقة ${it.id}`);
    it._url = kind === "manga" ? `read.html?id=${encodeURIComponent(it.id)}` : `watch.html?id=${encodeURIComponent(it.id)}`;
    it._search = norm([it.id, it.number, it.title, it.titleEn, it.type && TYPES[it.type] ? TYPES[it.type].label : "", (it.tags || []).join(" "), kind === "movie" ? "فيلم movie" : kind === "manga" ? "مانجا فصل" : "حلقة"].join(" "));
    return it;
  }

  /* ---------------- تحميل البيانات ---------------- */
  const cache = {};
  async function loadJSON(name) {
    if (cache[name]) return cache[name];
    cache[name] = (async () => {
      const url = `data/${name}.json?v=${DATA_VERSION}`;
      let res;
      try { res = await fetch(url, { cache: "no-cache" }); } catch (e) { throw new DataError(name, "تعذّر الاتصال. تأكد من الإنترنت أو افتح الموقع عبر رابط GitHub Pages (وليس بفتح الملف مباشرة).", e); }
      if (!res.ok) throw new DataError(name, `الملف غير موجود (HTTP ${res.status})`);
      const text = await res.text();
      try { return JSON.parse(text); } catch (e) { throw new DataError(name, describeJSONError(text, e), e); }
    })();
    return cache[name];
  }
  class DataError extends Error { constructor(file, msg, cause) { super(msg); this.file = file; this.cause = cause; } }
  function describeJSONError(text, e) {
    const m = String(e.message).match(/position (\d+)/);
    if (!m) return "خطأ في صيغة JSON: " + e.message;
    const pos = +m[1];
    const before = text.slice(0, pos);
    const line = before.split("\n").length;
    const lines = text.split("\n");
    const from = Math.max(0, line - 3);
    const snippet = lines.slice(from, line + 1).map((l, i) => `${String(from + i + 1).padStart(4)} | ${l}`).join("\n");
    return `خطأ في صيغة JSON عند السطر ${line}.\nغالباً فاصلة ( , ) ناقصة أو زائدة، أو علامة تنصيص " غير مغلقة.\n\n${snippet}`;
  }

  async function loadSite() {
    try { return await loadJSON("site"); } catch (e) { console.warn(e); return {}; }
  }
  /* نسخ مصغّرة من البوسترات (يولّدها GitHub تلقائياً في assets/thumbs/) — أسرع بكثير على الهواتف */
  const loadThumbs = () => loadJSON("thumbs").catch(() => ({}));
  async function loadLibrary(parts = ["episodes", "movies", "manga"]) {
    const kinds = { episodes: "episode", movies: "movie", manga: "manga" };
    const out = {};
    const thumbs = loadThumbs();
    await Promise.all(parts.map(async (p) => {
      const raw = await loadJSON(p);
      if (!Array.isArray(raw)) throw new DataError(p, "يجب أن يكون الملف قائمة تبدأ بـ [ وتنتهي بـ ]");
      const th = (await thumbs) || {};
      out[p] = raw.map((x, i) => {
        const it = Object.assign(expand(x, kinds[p]), { _order: i });
        const t = th[it.kind + ":" + it.id];
        if (t && t.src === it.poster && t.v) it._thumb = { s: `assets/thumbs/${t.f}-360.webp?v=${t.v}`, m: `assets/thumbs/${t.f}-720.webp?v=${t.v}` };
        return it;
      });
    }));
    return out;
  }
  const thumbSrc = (it, size = "s") => (it._thumb ? it._thumb[size] : it.poster);
  const byNumber = (a, b) => a.number - b.number || a._order - b._order;
  const byDateDesc = (a, b) => (b.date || "").localeCompare(a.date || "") || b._order - a._order;

  function showDataError(err, target) {
    console.error(err);
    const box = document.createElement("div");
    box.className = "container";
    box.innerHTML = `<div class="error-box" role="alert"><h2>تعذّر تحميل المكتبة</h2><p style="color:var(--text-2);margin-bottom:12px">${err.file ? `مشكلة في الملف <b dir="ltr">data/${esc(err.file)}.json</b>` : "حدث خطأ غير متوقع"}</p><pre>${esc(err.message)}</pre><p style="margin-top:12px;font-size:14px;color:var(--text-3)">يمكنك فحص الملف عبر صفحة <a href="admin.html#validate" style="color:var(--brand)">أداة الإضافة والفحص</a>.</p></div>`;
    (target || $("main") || document.body).replaceChildren(box);
  }

  /* ---------------- معرّف الجهاز (رقم عشوائي، بدون أي معلومة شخصية) ---------------- */
  function deviceId() {
    let id = store.get("vote:device", null);
    if (!/^[a-z0-9-]{16,64}$/.test(id || "")) {
      const b = new Uint8Array(16);
      crypto.getRandomValues(b);
      id = "d" + Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("");
      store.set("vote:device", id);
    }
    return id;
  }
  const today = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`; };

  /* ---------------- مكتبتي: المفضلة / لاحقاً / شاهدتها ----------------
     كل قائمة = { "episode:1223": وقت }. الوقت السالب = أُزيلت بذلك الوقت (حتى المزامنة تعرف الأحدث). */
  const lists = {
    map(name) { return store.get(name, {}); },
    has(name, kind, id) { return (lists.map(name)[kind + ":" + id] || 0) > 0; },
    set(name, kind, id, on) {
      const m = lists.map(name);
      m[kind + ":" + id] = on ? Date.now() : -Date.now();
      store.set(name, m);
      changed(name);
    },
    toggle(name, kind, id) { const on = !lists.has(name, kind, id); lists.set(name, kind, id, on); return on; },
    items(name) {
      return Object.entries(lists.map(name)).filter(([, t]) => t > 0).sort((a, b) => b[1] - a[1])
        .map(([k, t]) => ({ key: k, kind: k.slice(0, k.indexOf(":")), id: k.slice(k.indexOf(":") + 1), t }));
    },
  };

  /* ---------------- سجل المشاهدة ---------------- */
  const history = {
    list() { return store.get("history", []); },
    push(kind, id) {
      const l = history.list().filter((h) => !(h.kind === kind && h.id === id));
      l.unshift({ kind, id, t: Date.now() });
      store.set("history", l.slice(0, 30));
      changed("history");
    },
    watched() { return lists.map("watched"); },
    isWatched(kind, id) { return lists.has("watched", kind, id); },
    setWatched(kind, id, v) {
      lists.set("watched", kind, id, v);
      if (v && lists.has("later", kind, id)) lists.set("later", kind, id, false); // شاهدتها ← تنشال من «لاحقاً»
    },
  };

  /* وقت المشاهدة الفعلي (للإحصائيات) */
  const activity = {
    add(key, sec) {
      if (!(sec > 0)) return;
      const wt = store.get("wt", {}); wt[key] = Math.round((wt[key] || 0) + sec); store.set("wt", wt);
      const days = store.get("days", {}); const d = today(); days[d] = Math.round((days[d] || 0) + sec);
      const ks = Object.keys(days).sort(); while (ks.length > 400) delete days[ks.shift()];
      store.set("days", days);
      changed("activity", true);
    },
  };

  /* ---------------- حالة «مكتبتي» الكاملة + الدمج (نفس منطق الخادم server/vote/Code.gs) ---------------- */
  const LWW = ["fav", "later", "watched"], MAXN = ["wt", "days", "rated"];
  function localState() {
    const rated = {};
    Object.entries(store.get("rated", {})).forEach(([k, v]) => { if (k.includes(":")) rated[k] = v; });
    return { v: 1, fav: lists.map("fav"), later: lists.map("later"), watched: lists.map("watched"), wt: store.get("wt", {}), days: store.get("days", {}), rated, pos: store.get("pos", {}), posAt: store.get("posAt", {}), hist: history.list() };
  }
  function mergeState(a, b) {
    a = a || {}; b = b || {};
    const out = { v: 1 };
    LWW.forEach((n) => { const o = Object.assign({}, a[n]); Object.entries(b[n] || {}).forEach(([k, v]) => { if (!(k in o) || Math.abs(v) > Math.abs(o[k])) o[k] = v; }); out[n] = o; });
    MAXN.forEach((n) => { const o = Object.assign({}, a[n]); Object.entries(b[n] || {}).forEach(([k, v]) => { if (!(k in o) || v > o[k]) o[k] = v; }); out[n] = o; });
    out.pos = {}; out.posAt = {};
    const ka = a.posAt || {}, kb = b.posAt || {};
    [...Object.keys(ka), ...Object.keys(kb)].forEach((k) => {
      const useB = (kb[k] || 0) > (ka[k] || 0) || !(k in ka);
      const src = useB ? b : a;
      out.posAt[k] = useB ? kb[k] : ka[k];
      if (src.pos && src.pos[k] != null) out.pos[k] = src.pos[k];
    });
    const seen = {};
    out.hist = [...(a.hist || []), ...(b.hist || [])].sort((x, y) => y.t - x.t).filter((h) => { const k = h.kind + ":" + h.id; if (seen[k]) return false; seen[k] = 1; return true; }).slice(0, 30);
    return out;
  }
  function applyState(s) {
    LWW.forEach((n) => store.set(n, s[n] || {}));
    store.set("wt", s.wt || {}); store.set("days", s.days || {});
    store.set("pos", s.pos || {}); store.set("posAt", s.posAt || {});
    store.set("history", s.hist || []);
    const r = store.get("rated", {}); Object.assign(r, s.rated || {}); store.set("rated", r);
    window.dispatchEvent(new CustomEvent("aoibu:data", { detail: { from: "sync" } }));
  }

  /* ---------------- خادم أويبو (Google Apps Script) ---------------- */
  let ENDPOINT = "";
  const apiReady = () => !!ENDPOINT;
  async function api(body) {
    if (!ENDPOINT) throw new Error("offline");
    const r = await fetch(ENDPOINT, { method: "POST", body: JSON.stringify(body) });
    const j = await r.json();
    if (!j || j.api !== 2) throw new Error("old-server");
    return j;
  }
  function beacon(body) {
    if (!ENDPOINT) return;
    const data = JSON.stringify(body);
    try { if (navigator.sendBeacon && navigator.sendBeacon(ENDPOINT, new Blob([data], { type: "text/plain;charset=utf-8" }))) return; } catch (e) { /* */ }
    fetch(ENDPOINT, { method: "POST", body: data, keepalive: true }).catch(() => {});
  }
  /* معلومات الخادم (مفتاح الإشعارات، معرّف Google) — تُحفظ 6 ساعات */
  async function serverInfo(force) {
    const c = store.get("srvInfo", null);
    if (!force && c && c.at > Date.now() - (c.api >= 2 ? 6 * 3600e3 : 10 * 60e3) && c.url === ENDPOINT) return c; // الخادم القديم: نعيد الفحص كل 10 دقائق لالتقاط التحديث
    if (!ENDPOINT) return null;
    try {
      const j = await (await fetch(`${ENDPOINT}?d=${encodeURIComponent(deviceId())}&t=${Date.now()}`)).json();
      const info = { at: Date.now(), url: ENDPOINT, api: j.api || 1, vapid: j.vapid || null, clientId: j.clientId || null };
      store.set("srvInfo", info);
      return info;
    } catch (e) { return c; }
  }

  /* ---------------- تسجيل الدخول بـ Google (لربط المزامنة) ---------------- */
  let gisP = null, tokenClient = null, tokenWait = null;
  function loadGIS() {
    if (window.google && window.google.accounts && window.google.accounts.oauth2) return Promise.resolve();
    gisP = gisP || new Promise((ok, bad) => {
      const s = document.createElement("script");
      s.src = "https://accounts.google.com/gsi/client"; s.async = true;
      s.onload = () => ok(); s.onerror = () => { gisP = null; bad(new Error("gis")); };
      document.head.appendChild(s);
    });
    return gisP;
  }
  const gauth = {
    /* جهّزه مسبقاً حتى تنفتح نافذة Google مباشرة عند الضغط (Safari يمنع النوافذ المتأخرة) */
    async prepare() {
      const info = await serverInfo();
      if (!info || !info.clientId) throw new Error("no-client");
      await loadGIS();
      if (!tokenClient) {
        tokenClient = window.google.accounts.oauth2.initTokenClient({
          client_id: info.clientId, scope: "openid",
          callback: (resp) => { const w = tokenWait; tokenWait = null; if (!w) return; if (!resp || resp.error || !resp.access_token) w.bad(new Error("denied")); else w.ok(resp.access_token); },
          error_callback: (err) => { const w = tokenWait; tokenWait = null; if (w) w.bad(new Error((err && err.type) || "cancel")); },
        });
      }
      return true;
    },
    ready: () => !!tokenClient,
    token() {
      if (!tokenClient) return Promise.reject(new Error("not-ready"));
      return new Promise((ok, bad) => { tokenWait = { ok, bad }; tokenClient.requestAccessToken({ prompt: "" }); });
    },
  };

  /* ---------------- المزامنة بين الأجهزة ---------------- */
  let syncT = 0, syncing = null;
  function changed(what, quiet) {
    store.set("syncDirty", true);
    if (!quiet) window.dispatchEvent(new CustomEvent("aoibu:data", { detail: { from: what } }));
    if (sync.linked()) { clearTimeout(syncT); syncT = setTimeout(() => sync.run(true).catch(() => {}), quiet ? 30000 : 4000); }
  }
  const sync = {
    linked: () => !!store.get("syncKey", ""),
    info: () => store.get("syncInfo", { at: 0, devices: 0 }),
    async link() {
      const token = await gauth.token();
      const r = await api({ a: "link", token, data: localState() });
      if (!r.ok) throw new Error(r.error || "link");
      store.set("syncKey", r.key);
      applyState(mergeState(localState(), r.data));
      store.set("syncDirty", false);
      store.set("syncInfo", { at: Date.now(), devices: r.devices || 1 });
      return r;
    },
    async run(force) {
      const key = store.get("syncKey", "");
      if (!key) return null;
      if (!force && Date.now() - sync.info().at < 90e3 && !store.get("syncDirty", false)) return null;
      if (syncing) return syncing;
      syncing = (async () => {
        try {
          store.set("syncDirty", false);
          const r = await api({ a: "sync", key, data: localState() });
          if (!r.ok) { if (r.error === "nokey") { store.set("syncKey", ""); window.dispatchEvent(new CustomEvent("aoibu:data", { detail: { from: "unlink" } })); } throw new Error(r.error || "sync"); }
          applyState(mergeState(localState(), r.data));
          store.set("syncInfo", { at: Date.now(), devices: r.devices || 1 });
          return r;
        } catch (e) { store.set("syncDirty", true); throw e; } finally { syncing = null; }
      })();
      return syncing;
    },
    async unlink() {
      const key = store.get("syncKey", "");
      store.set("syncKey", ""); store.set("syncInfo", { at: 0, devices: 0 });
      if (key) await api({ a: "unlink", key }).catch(() => {});
    },
    flush() {
      const key = store.get("syncKey", "");
      if (key && store.get("syncDirty", false)) { store.set("syncDirty", false); beacon({ a: "sync", key, data: localState() }); }
    },
  };

  /* ---------------- التقييم بالنجوم ---------------- */
  const ratings = {
    async all(force) {
      const c = store.get("ratingsCache", null);
      if (!force && c && c.at > Date.now() - 5 * 60e3 && c.url === ENDPOINT) return c.map;
      if (!ENDPOINT) return {};
      try {
        const j = await (await fetch(`${ENDPOINT}?a=ratings&t=${Math.floor(Date.now() / 60e3)}`)).json();
        if (!j || j.api !== 2) return {};
        store.set("ratingsCache", { at: Date.now(), url: ENDPOINT, map: j.ratings || {} });
        return j.ratings || {};
      } catch (e) { return c ? c.map : {}; }
    },
    mine(kind, id) { const r = store.get("rated", {}); return r[kind + ":" + id] || r[id] || 0; },
    async rate(kind, id, n) {
      const k = kind + ":" + id;
      const r = await api({ a: "rate", k, n, d: deviceId() });
      if (!r.ok) throw new Error(r.error || "rate");
      const mine = store.get("rated", {}); mine[k] = n; store.set("rated", mine);
      const c = store.get("ratingsCache", null);
      if (c) { c.map[k] = [r.sum, r.count]; store.set("ratingsCache", c); }
      changed("rated", true);
      return r;
    },
  };

  /* ---------------- عدّاد الزيارات والمشاهدات (للوحة الإحصائيات فقط) ---------------- */
  const oldServer = () => { const c = store.get("srvInfo", null); return !!(c && c.url === ENDPOINT && c.api < 2); };
  async function pingVisit() {
    const d = today();
    if (store.get("hitDay", "") === d) return;
    const si = await serverInfo();
    if (!si || si.api < 2) return; // الخادم القديم لا يحسب الزيارات
    store.set("hitDay", d);
    const fresh = !store.get("firstSeen", 0);
    if (fresh) store.set("firstSeen", Date.now());
    beacon({ a: "hit", d: deviceId(), fresh: fresh ? 1 : 0 });
  }
  function view(kind, id) {
    const k = kind + ":" + id, d = today();
    const seen = store.get("viewed", {});
    if (seen[k] === d || oldServer()) return;
    Object.keys(seen).forEach((x) => { if (seen[x] !== d) delete seen[x]; });
    seen[k] = d; store.set("viewed", seen);
    beacon({ a: "view", k });
  }

  /* ---------------- الإشعارات ---------------- */
  const isIOS = () => /iP(hone|ad|od)/.test(navigator.userAgent) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
  const standalone = () => window.matchMedia("(display-mode: standalone)").matches || navigator.standalone === true;
  const b64uToBytes = (s) => { const b = atob(s.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((s.length + 3) % 4)); return Uint8Array.from(b, (c) => c.charCodeAt(0)); };
  const push = {
    supported: () => "serviceWorker" in navigator && "PushManager" in window && "Notification" in window,
    async state() {
      if (isIOS() && !standalone()) return "install";
      if (!push.supported()) return "unsupported";
      if (Notification.permission === "denied") return "denied";
      try { const reg = await navigator.serviceWorker.getRegistration(); const sub = reg && (await reg.pushManager.getSubscription()); return sub ? "on" : "off"; } catch (e) { return "off"; }
    },
    async enable() {
      if (!push.supported()) throw new Error("unsupported");
      const perm = await Notification.requestPermission();
      if (perm !== "granted") throw new Error("denied");
      const info = await serverInfo(true);
      if (!info || !info.vapid) throw new Error("old-server");
      const reg = await registerSW();
      await navigator.serviceWorker.ready;
      let sub = await reg.pushManager.getSubscription();
      if (sub && store.get("pushKey", "") !== info.vapid) { await sub.unsubscribe().catch(() => {}); sub = null; }
      if (!sub) sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: b64uToBytes(info.vapid) });
      const r = await api({ a: "push-sub", sub: sub.toJSON() });
      if (!r.ok) throw new Error(r.error || "sub");
      store.set("pushKey", info.vapid);
      return true;
    },
    async disable() {
      const reg = await navigator.serviceWorker.getRegistration();
      const sub = reg && (await reg.pushManager.getSubscription());
      if (!sub) return;
      api({ a: "push-unsub", sub: { endpoint: sub.endpoint } }).catch(() => {});
      await sub.unsubscribe();
    },
    async test() {
      const reg = await navigator.serviceWorker.getRegistration();
      const sub = reg && (await reg.pushManager.getSubscription());
      if (!sub) throw new Error("off");
      const r = await api({ a: "push-test", sub: { endpoint: sub.endpoint } });
      if (!r.ok) throw new Error(r.error || "test");
      return r;
    },
  };

  /* ---------------- العمل بدون إنترنت (Service Worker) ---------------- */
  let swReg = null;
  function registerSW() {
    if (!("serviceWorker" in navigator)) return Promise.reject(new Error("unsupported"));
    return (swReg = swReg || navigator.serviceWorker.register("sw.js").catch((e) => { swReg = null; throw e; }));
  }

  /* ---------------- التواريخ ---------------- */
  const fmtDate = (d) => {
    if (!d) return "";
    try { return new Date(d + (d.length === 10 ? "T12:00:00" : "")).toLocaleDateString("ar", { year: "numeric", month: "long", day: "numeric" }); } catch (e) { return d; }
  };
  const isNew = (d, days = 14) => d && (Date.now() - new Date(d + "T12:00:00").getTime()) / 864e5 <= days;

  /* ---------------- رسم البطاقات ---------------- */
  function typeBadge(it) {
    if (it.kind === "movie") return `<span class="badge badge-movie">فيلم ${it.number}</span>`;
    if (it.kind === "manga") return it.special ? `<span class="badge badge-special">فصل خاص</span>` : `<span class="badge badge-manga">مانجا</span>`;
    const t = TYPES[it.type] || TYPES.filler;
    return `<span class="badge ${t.cls}">${t.label}</span>`;
  }
  function tagBadges(it) { return (it.tags || []).map((t) => `<span class="badge badge-tag">${esc(t)}</span>`).join(""); }
  function img(src, alt, it) {
    if (!src) return "";
    const t = it && it._thumb;
    const set = t ? ` srcset="${esc(t.s)} 360w, ${esc(t.m)} 720w" sizes="(max-width: 560px) 46vw, (max-width: 1024px) 30vw, 260px"` : "";
    return `<img src="${esc(t ? t.s : src)}"${set} alt="${esc(alt)}" loading="lazy" decoding="async" referrerpolicy="no-referrer" onload="this.classList.add('is-loaded')" onerror="${t ? `if(this.dataset.f){this.remove()}else{this.dataset.f=1;this.removeAttribute('srcset');this.src='${esc(src)}'}` : "this.remove()"}">`;
  }
  function mangaCover(it) {
    return `<div class="manga-cover"><div class="mc-top"><span>CONAN</span><span>${it.translator ? esc(it.translator) : "AOIBU"}</span></div><div><div class="mc-label">${it.special ? "فصل خاص" : "الفصل"}</div><div class="mc-num">${it.special ? "★" : esc(it.number)}</div></div></div>`;
  }
  function card(it) {
    const watched = history.isWatched(it.kind, it.id);
    const label = it.kind === "movie" ? "فيلم" : it.kind === "manga" ? (it.special ? "فصل خاص" : "الفصل") : "الحلقة";
    const media = it.kind === "manga" ? mangaCover(it) : img(it.poster, it._title, it);
    const fresh = isNew(it.date) ? `<span class="badge badge-new">جديد</span>` : "";
    const metaRight = it.kind === "movie" ? (it.year ? `${it.year}` : "") : it.kind === "manga" ? (it._downloads.length ? "قراءة + تحميل" : "قراءة أونلاين") : (TYPES[it.type] || {}).label || "";
    return `<a class="card is-${it.kind} reveal" href="${it._url}" data-id="${esc(it.id)}">
      <div class="card-media">${media}
        <div class="card-flags">${fresh}${it.kind === "episode" ? typeBadge(it) : ""}${tagBadges(it)}</div>
        ${it.kind !== "manga" ? `<div class="card-num"><small>${label}</small>${esc(it.kind === "movie" ? it.number : it.id)}</div>` : ""}
        ${watched ? `<span class="card-watched" title="شاهدتها">${icon("check")}</span>` : ""}
        <span class="card-play">${icon(it.kind === "manga" ? "book" : "play", it.kind === "manga" ? "" : "fill")}</span>
      </div>
      <div class="card-body">
        <div class="card-title">${esc(it.kind === "manga" && !it.title ? `الفصل ${it.number}` : it._title)}</div>
        <div class="card-meta"><span>${esc(metaRight)}</span><span>${esc(fmtDate(it.date))}</span></div>
      </div></a>`;
  }

  /* ظهور تدريجي عند التمرير */
  let io;
  function reveal(root = document) {
    const els = $$(".reveal:not(.in)", root);
    if (!("IntersectionObserver" in window)) { els.forEach((e) => e.classList.add("in")); return; }
    io = io || new IntersectionObserver((entries) => entries.forEach((e) => { if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); } }), { rootMargin: "0px 0px -40px 0px" });
    els.forEach((e) => io.observe(e));
  }

  /* ---------------- الزجاج السائل (Liquid Glass UI) ----------------
     assets/lg/liquid-glass.js يحمل المكونات الأصلية من مكتبة bilalgursen/liquid-glass.
     الصفحة ترسم عناصر عادية أولاً، وعندما يجهز الزجاج تُستبدل بالمكونات الأصلية. */
  const lgReady = new Promise((res) => {
    if (window.LG) return res(window.LG);
    window.addEventListener("lg:ready", () => res(window.LG), { once: true });
  });
  function glass(fn) { return lgReady.then((LG) => { try { return fn(LG); } catch (e) { console.warn("[glass]", e); } }); }
  const narrow = (px) => window.matchMedia(`(max-width: ${px}px)`).matches;

  /* ---------------- الوضع الخفيف ----------------
     مكتبة الزجاج السائل (~800KB) تُحمَّل فقط على الأجهزة القوية.
     الأجهزة الضعيفة / وضع توفير الطاقة / توفير البيانات → «وضع خفيف»: ضبابية CSS فقط (أسرع بكثير).
     يمكن للمشاهد تغييرها من صفحة «مكتبتي ← الإعدادات». */
  const LG_VER = "10";
  const LITE_WHY = {
    manual: "اخترت الوضع الخفيف يدوياً",
    motion: "إعداد «تقليل الحركة» أو «تقليل الشفافية» مفعّل في جهازك",
    data: "وضع توفير البيانات مفعّل أو الإنترنت بطيء",
    memory: "ذاكرة جهازك محدودة",
    cpu: "معالج جهازك محدود",
    power: "وضع توفير الطاقة مفعّل (أو الجهاز مشغول)",
    battery: "البطارية ضعيفة",
  };
  const glassMode = {
    get: () => store.get("glass", "auto"),
    set(v) { store.set("glass", v); try { sessionStorage.removeItem(STORE + "liteAuto"); } catch (e) { /* */ } },
  };
  function quickLite() {
    const mm = (q) => window.matchMedia && window.matchMedia(q).matches;
    if (mm("(prefers-reduced-motion: reduce)") || mm("(prefers-reduced-transparency: reduce)")) return "motion";
    const c = navigator.connection;
    if (c && (c.saveData || /(^|-)2g$/.test(c.effectiveType || ""))) return "data";
    if (navigator.deviceMemory && navigator.deviceMemory <= 4) return "memory";
    if (navigator.hardwareConcurrency && navigator.hardwareConcurrency <= 4) return "cpu";
    return "";
  }
  /* وضع توفير الطاقة بالآيفون يحدّد الرسم بـ 30 إطار/ثانية: نقيس متوسط زمن الإطار */
  function probeFrame() {
    return new Promise((res) => {
      if (document.visibilityState !== "visible" || !window.requestAnimationFrame) return res(0);
      const ts = [];
      const step = (t) => {
        ts.push(t);
        if (ts.length < 26) return requestAnimationFrame(step);
        const d = ts.slice(1).map((x, i) => x - ts[i]).sort((a, b) => a - b);
        res(d[d.length >> 1]);
      };
      requestAnimationFrame(step);
      setTimeout(() => res(0), 2500);
    });
  }
  async function detectLite() {
    const pref = glassMode.get();
    if (pref === "full") return "";
    if (pref === "lite") return "manual";
    const q = quickLite();
    if (q) return q;
    try { const c = JSON.parse(sessionStorage.getItem(STORE + "liteAuto") || "null"); if (c && Date.now() - c.t < 30 * 60e3) return c.v; } catch (e) { /* */ }
    let v = "";
    try {
      if (navigator.getBattery) {
        const b = await Promise.race([navigator.getBattery(), new Promise((r) => setTimeout(() => r(null), 300))]);
        if (b && !b.charging && b.level <= 0.2) v = "battery";
      }
    } catch (e) { /* */ }
    if (!v && (await probeFrame()) > 24) v = "power";
    try { sessionStorage.setItem(STORE + "liteAuto", JSON.stringify({ v, t: Date.now() })); } catch (e) { /* */ }
    return v;
  }
  function loadGlassBundle() {
    if (window.LG || document.querySelector('script[src*="liquid-glass.js"]')) return;
    const css = document.createElement("link");
    css.rel = "stylesheet"; css.href = `assets/lg/liquid-glass.css?v=${LG_VER}`;
    const js = () => { const s = document.createElement("script"); s.src = `assets/lg/liquid-glass.js?v=${LG_VER}`; s.async = true; document.head.appendChild(s); };
    css.onload = js; css.onerror = js;
    document.head.appendChild(css);
  }
  let liteReason = "";
  const liteReady = detectLite().then((why) => {
    liteReason = why;
    document.documentElement.classList.toggle("lite", !!why);
    if (!why) loadGlassBundle();
    return why;
  });

  /* ---------------- رسالة منبثقة ---------------- */
  let toastTimer;
  function toast(msg, kind) {
    if (window.LG) { const f = (kind && window.LG.toast[kind]) || window.LG.toast; f(msg); return; }
    let t = $(".toast");
    if (!t) { t = document.createElement("div"); t.className = "toast"; t.setAttribute("role", "status"); document.body.appendChild(t); }
    t.textContent = msg; t.classList.add("show");
    clearTimeout(toastTimer); toastTimer = setTimeout(() => t.classList.remove("show"), 2600);
  }
  async function share(title, url = location.href) {
    if (navigator.share) { try { await navigator.share({ title, url }); return; } catch (e) { if (e.name === "AbortError") return; } }
    try { await navigator.clipboard.writeText(url); toast("تم نسخ الرابط ✓"); } catch (e) { prompt("انسخ الرابط:", url); }
  }

  /* ---------------- الثيم ---------------- */
  function applyTheme(t) { document.documentElement.setAttribute("data-theme", t); const m = $('meta[name="theme-color"]'); if (m) m.content = t === "light" ? "#f4f6fc" : "#060a17"; }
  function toggleTheme() { const next = document.documentElement.getAttribute("data-theme") === "light" ? "dark" : "light"; applyTheme(next); store.set("theme", next); }

  /* ---------------- الهيدر والفوتر وشريط الجوال ---------------- */
  const NAV = [
    { key: "home", href: "./", label: "الرئيسية", icon: "home" },
    { key: "episodes", href: "./?tab=episodes#library", label: "الحلقات", icon: "tv" },
    { key: "movies", href: "./?tab=movies#library", label: "الأفلام", icon: "film" },
    { key: "manga", href: "./?tab=manga#library", label: "المانجا", icon: "book" },
    { key: "vote", href: "Vote.html", label: "التصويت 🏆", icon: "star", dot: true },
    { key: "me", href: "me.html", label: "مكتبتي", icon: "heart" },
  ];
  const TABBAR = ["home", "episodes", "movies", "manga", "me"];
  function renderChrome(site) {
    let page = document.body.dataset.page || "";
    if (page === "home" && ["episodes", "movies", "manga"].includes(qs("tab"))) page = qs("tab");
    if (page === "watch") page = /^m\d/i.test(qs("id") || "") ? "movies" : "episodes";
    const header = $("#site-header");
    if (header) {
      header.className = "site-header";
      header.innerHTML = `<div class="container">
        <a class="brand" href="./" aria-label="Aoibu — الصفحة الرئيسية">
          <img class="logo-light" src="assets/img/wordmark-light.png" alt="Aoibu" width="67" height="30">
          <img class="logo-dark" src="assets/img/wordmark.png" alt="Aoibu" width="67" height="30">
          <span class="brand-sub">مكتبة كونان</span>
        </a>
        <nav class="main-nav" aria-label="القائمة الرئيسية">
          ${NAV.map((n) => `<a href="${n.href}" data-nav="${n.key}" ${n.key === page ? 'aria-current="page"' : ""}>${n.dot ? '<span class="dot"></span>' : ""}${n.label}</a>`).join("")}
        </nav>
        <div class="header-actions">
          <span class="lg-slot" data-slot="search"><button class="search-trigger" type="button" data-open-search aria-label="بحث">${icon("search")}<span>ابحث برقم الحلقة أو اسمها…</span><kbd>/</kbd></button></span>
          <span class="lg-slot" data-slot="theme"><button class="icon-btn theme-toggle" type="button" aria-label="تبديل الوضع الليلي/النهاري">${icon("moon", "i-moon")}${icon("sun", "i-sun")}</button></span>
        </div></div>`;
      $(".theme-toggle", header).addEventListener("click", toggleTheme);
    }
    const tab = document.createElement("div");
    tab.className = "tabbar";
    tab.innerHTML = `<nav aria-label="تنقل سريع">
      ${TABBAR.map((k) => NAV.find((n) => n.key === k)).map((n) => `<a href="${n.href}" data-nav="${n.key}" ${n.key === page ? 'aria-current="page"' : ""}>${icon(n.icon)}<span>${n.label}</span></a>`).join("")}</nav>`;
    document.body.appendChild(tab);
    // الهيدر والشريط السفلي بزجاج "خفيف" (ضبابية CSS فقط) — مكتبة الزجاج السائل كانت ثقيلة عليهم في الهواتف.

    const footer = $("#site-footer");
    if (footer) {
      footer.className = "site-footer";
      const social = (site.social || []).map((s) => `<a class="icon-btn" href="${esc(s.url)}" target="_blank" rel="noopener" aria-label="${esc(s.name)}">${icon(s.icon || "external")}</a>`).join("");
      footer.innerHTML = `<div class="container">
        <div class="footer-about"><img class="logo-light-f" src="assets/img/wordmark-light.png" alt="Aoibu" width="76" height="34"><p>${esc(site.description || "فريق اويبو للترجمة — المحقق كونان مترجم للعربية.")}</p><div class="footer-social">${social}</div></div>
        <div><h4>المكتبة</h4><ul><li><a href="./?tab=episodes#library">كل الحلقات</a></li><li><a href="./?tab=movies#library">الأفلام</a></li><li><a href="./?tab=manga#library">فصول المانجا</a></li></ul></div>
        <div><h4>المجتمع</h4><ul><li><a href="congrats.html">تعليقاتكم للفريق 💬</a></li><li><a href="Vote.html">مسابقة تصويت الأفلام 🏆</a></li><li><a href="download.html">تطبيق أندرويد</a></li></ul></div>
        <div><h4>تابعنا</h4><ul>${(site.social || []).map((s) => `<li><a href="${esc(s.url)}" target="_blank" rel="noopener">${esc(s.name)}</a></li>`).join("")}<li><a href="rss.xml">خلاصة RSS</a></li><li><a href="privacy-policy.html">سياسة الخصوصية</a></li></ul></div>
      </div>
      <div class="footer-bottom"><div class="container"><span>© ${new Date().getFullYear()} Aoibu Team — جميع الحقوق محفوظة</span><span>صُنع بحب لمحبي المحقق كونان 💙</span></div></div>`;
      if (document.documentElement.getAttribute("data-theme") === "light") $(".logo-light-f", footer).src = "assets/img/wordmark.png";
    }
  }

  /* ---------------- البحث الشامل ---------------- */
  let searchData = null, searchSel = 0, searchItems = [];
  function buildSearch() {
    const ov = document.createElement("div");
    ov.className = "search-overlay";
    ov.innerHTML = `<div class="search-dialog" role="dialog" aria-modal="true" aria-label="البحث في المكتبة">
      <div class="search-input-row">${icon("search")}<input type="search" placeholder="رقم الحلقة، اسمها، فيلم، فصل مانجا…" autocomplete="off" enterkeyhint="go" aria-label="بحث"><button class="icon-btn" type="button" data-close aria-label="إغلاق">${icon("close")}</button></div>
      <div class="search-results" role="listbox"></div>
      <div class="search-foot hide-mobile"><span><kbd>↑</kbd> <kbd>↓</kbd> للتنقل</span><span><kbd>Enter</kbd> للفتح</span><span><kbd>Esc</kbd> للإغلاق</span></div></div>`;
    document.body.appendChild(ov);
    const input = $("input", ov), results = $(".search-results", ov);
    ov.addEventListener("click", (e) => { if (e.target === ov || e.target.closest("[data-close]")) closeSearch(); });
    input.addEventListener("input", () => runSearch(input.value, results));
    input.addEventListener("keydown", (e) => {
      if (e.key === "ArrowDown" || e.key === "ArrowUp") { e.preventDefault(); searchSel = Math.max(0, Math.min(searchItems.length - 1, searchSel + (e.key === "ArrowDown" ? 1 : -1))); paintSel(results); }
      if (e.key === "Enter" && searchItems[searchSel]) location.href = searchItems[searchSel]._url;
    });
    return ov;
  }
  async function openSearch() {
    const ov = $(".search-overlay") || buildSearch();
    ov.classList.add("open"); document.documentElement.style.overflow = "hidden";
    const input = $("input", ov); setTimeout(() => input.focus(), 30);
    if (!searchData) {
      $(".search-results", ov).innerHTML = `<div class="search-hint"><div class="spinner" style="margin:auto"></div></div>`;
      try { const lib = await loadLibrary(); searchData = [...lib.episodes, ...lib.movies, ...lib.manga]; } catch (e) { $(".search-results", ov).innerHTML = `<div class="search-hint">تعذّر تحميل البيانات</div>`; return; }
    }
    runSearch(input.value, $(".search-results", ov));
  }
  function closeSearch() { const ov = $(".search-overlay"); if (ov) ov.classList.remove("open"); document.documentElement.style.overflow = ""; }
  function scoreItem(it, q, tokens) {
    const id = norm(it.id);
    if (id === q || String(it.number) === q) return 100;
    if (id.startsWith(q)) return 80;
    if (!tokens.every((t) => it._search.includes(t))) return 0;
    return 40 + (norm(it.title).startsWith(q) ? 20 : 0);
  }
  function runSearch(raw, results) {
    if (!searchData) return;
    const q = norm(raw);
    if (!q) {
      const recent = history.list().slice(0, 6).map((h) => searchData.find((x) => x.kind === h.kind && x.id === h.id)).filter(Boolean);
      const latest = searchData.slice().sort(byDateDesc).slice(0, 6);
      searchItems = recent.length ? recent : latest;
      results.innerHTML = `<div class="search-group">${recent.length ? "شاهدتها مؤخراً" : "أحدث الإضافات"}</div>` + searchItems.map(searchRow).join("");
    } else {
      const tokens = q.split(" ");
      searchItems = searchData.map((it) => [it, scoreItem(it, q, tokens)]).filter((x) => x[1] > 0).sort((a, b) => b[1] - a[1] || b[0].number - a[0].number).slice(0, 30).map((x) => x[0]);
      results.innerHTML = searchItems.length ? searchItems.map((it) => searchRow(it, raw)).join("") : `<div class="search-hint">لا توجد نتائج لـ «${esc(raw)}»<br><small>جرّب رقم الحلقة فقط، مثل: 1204</small></div>`;
    }
    searchSel = 0; paintSel(results);
  }
  function searchRow(it) {
    const kind = it.kind === "movie" ? `فيلم ${it.number}${it.year ? " • " + it.year : ""}` : it.kind === "manga" ? (it.special ? "فصل خاص" : `مانجا • الفصل ${it.number}`) : `الحلقة ${it.id} • ${(TYPES[it.type] || {}).label || ""}`;
    const th = it.kind === "manga" ? `<span>${it.special ? "★" : esc(it.number)}</span>` : it.poster ? `<img src="${esc(thumbSrc(it))}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.remove()">` : "";
    return `<a class="search-item" role="option" href="${it._url}"><span class="thumb">${th}</span><span class="info"><b>${esc(it.kind === "episode" ? `${it.id} — ${it._title}` : it._title)}</b><span>${esc(kind)}</span></span></a>`;
  }
  function paintSel(results) { $$(".search-item", results).forEach((el, i) => el.setAttribute("aria-selected", i === searchSel ? "true" : "false")); const s = $$(".search-item", results)[searchSel]; if (s) s.scrollIntoView({ block: "nearest" }); }

  /* ---------------- التهيئة ---------------- */
  async function init() {
    if (!document.querySelector(".lg-aurora")) {
      const a = document.createElement("div"); a.className = "lg-aurora"; a.setAttribute("aria-hidden", "true"); a.innerHTML = "<i></i><i></i><i></i>";
      document.body.prepend(a);
    }
    const site = await loadSite();
    ENDPOINT = (site.endpoints || {}).api || (site.endpoints || {}).vote || "";
    renderChrome(site);
    document.addEventListener("click", (e) => { if (e.target.closest("[data-open-search]")) { e.preventDefault(); openSearch(); } });
    document.addEventListener("keydown", (e) => {
      const typing = /input|textarea|select/i.test((e.target.tagName || "")) || e.target.isContentEditable;
      if (!typing && (e.key === "/" || (e.key.toLowerCase() === "k" && (e.ctrlKey || e.metaKey)))) { e.preventDefault(); openSearch(); }
      if (e.key === "Escape") closeSearch();
    });
    reveal();
    /* خدمات الخلفية (لا تأخّر عرض الصفحة) */
    setTimeout(() => {
      if ("serviceWorker" in navigator) {
        if (site.sw === false) navigator.serviceWorker.getRegistrations().then((rs) => rs.forEach((r) => r.unregister())).catch(() => {});
        else if (document.body.dataset.page !== "admin") registerSW().catch(() => {});
      }
      if (document.body.dataset.page !== "admin") pingVisit();
      if (sync.linked()) sync.run().catch(() => {});
    }, 1200);
    window.addEventListener("pagehide", sync.flush);
    document.addEventListener("visibilitychange", () => { if (document.visibilityState === "hidden") sync.flush(); else if (sync.linked()) sync.run().catch(() => {}); });
    window.addEventListener("offline", () => toast("أنت غير متصل بالإنترنت — تُعرض لك النسخة المحفوظة", "warning"));
    window.addEventListener("online", () => toast("عاد الاتصال ✓", "success"));
    return site;
  }

  const ready = new Promise((r) => (document.readyState === "loading" ? document.addEventListener("DOMContentLoaded", r) : r()));
  const siteReady = ready.then(init);

  window.Aoibu = { glass, narrow, glassMode, liteReady, LITE_WHY, liteReason: () => liteReason, lists, activity, sync, gauth, ratings, push, view, api, apiReady, serverInfo, deviceId, today, thumbSrc, isIOS, standalone, registerSW, localState, $, $$, esc, icon, norm, store, qs, TYPES, expand, describeJSONError, loadJSON, loadLibrary, loadSite, siteReady, showDataError, history, fmtDate, isNew, card, typeBadge, tagBadges, reveal, toast, share, byNumber, byDateDesc, hostName, toEmbed, isDirect, openSearch, DataError };
})();
