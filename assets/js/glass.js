/* ==========================================================================
   Aoibu Liquid Glass — محرّك زجاج سائل خفيف بدون أي مكتبات
   - انكسار حقيقي لحواف الزجاج (SVG displacement) في Chrome/Edge/Android
   - زجاج مُضبّب كبديل تلقائي في Safari و Firefox
   - عدسة تنتقل وتتمدد بين التبويبات، ضغطة "تنتفخ"، ولمعة تتبع الإصبع
   - يتوقف تماماً عند تفعيل "تقليل الحركة" أو "تقليل الشفافية"
   ========================================================================== */
(function () {
  "use strict";
  const root = document.documentElement;
  const mq = (q) => window.matchMedia && window.matchMedia(q).matches;
  const reduceMotion = mq("(prefers-reduced-motion: reduce)");
  const reduceGlass = mq("(prefers-reduced-transparency: reduce)");
  const ua = navigator.userAgent;
  // الانكسار عبر backdrop-filter:url() يعمل فقط في محركات Chromium
  // (كروم الآيفون CriOS يعمل بمحرك Safari فلا يدعمه)
  const brands = (navigator.userAgentData && navigator.userAgentData.brands) || [];
  const isChromium = brands.some((b) => /Chromium/i.test(b.brand)) || (/Chrome\/\d+/.test(ua) && !/CriOS|FxiOS|EdgiOS|Firefox/.test(ua));
  const lowEnd = (navigator.deviceMemory && navigator.deviceMemory < 3) || (navigator.hardwareConcurrency && navigator.hardwareConcurrency < 4);
  const REFRACT = isChromium && !reduceGlass && !lowEnd;

  root.classList.add("lg");
  if (REFRACT) root.classList.add("lg-refract");
  if (reduceGlass) root.classList.add("lg-solid");

  /* ---------------- خلفية ملوّنة متحركة خلف الزجاج ---------------- */
  function aurora() {
    if (reduceGlass || document.querySelector(".lg-aurora")) return;
    const a = document.createElement("div");
    a.className = "lg-aurora";
    a.setAttribute("aria-hidden", "true");
    a.innerHTML = "<i></i><i></i><i></i><i></i>";
    document.body.prepend(a);
  }

  /* ---------------- خرائط الانكسار (Displacement maps) ---------------- */
  let defs = null;
  const cache = new Map();
  let seq = 0;
  function svgDefs() {
    if (defs) return defs;
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("width", "0"); svg.setAttribute("height", "0"); svg.setAttribute("aria-hidden", "true");
    svg.style.cssText = "position:absolute;width:0;height:0;overflow:hidden;pointer-events:none";
    defs = document.createElementNS(svg.namespaceURI, "defs");
    svg.appendChild(defs);
    document.body.appendChild(svg);
    return defs;
  }
  // يرسم خريطة: الحواف (بعرض bezel) تسحب ما خلفها نحو الداخل مثل عدسة محدّبة، والوسط صافٍ
  function mapURL(w, h, r, bezel) {
    const k = Math.min(1, 360 / Math.max(w, h)); // دقة أقل = أسرع، والمتصفح يمدّها بنعومة
    const W = Math.max(2, Math.round(w * k)), H = Math.max(2, Math.round(h * k));
    const c = document.createElement("canvas"); c.width = W; c.height = H;
    const ctx = c.getContext("2d");
    const img = ctx.createImageData(W, H), d = img.data;
    const hw = w / 2, hh = h / 2, rr = Math.min(r, hw, hh);
    for (let j = 0; j < H; j++) {
      const py = (j + 0.5) / k - hh;
      for (let i = 0; i < W; i++) {
        const px = (i + 0.5) / k - hw;
        const qx = Math.abs(px) - (hw - rr), qy = Math.abs(py) - (hh - rr);
        const ox = Math.max(qx, 0), oy = Math.max(qy, 0);
        const dist = Math.hypot(ox, oy) + Math.min(Math.max(qx, qy), 0) - rr; // سالب = داخل الشكل
        const inset = -dist;
        let dx = 0, dy = 0;
        if (inset > 0 && inset < bezel) {
          let nx, ny;
          if (qx > 0 && qy > 0) { const l = Math.hypot(ox, oy) || 1; nx = ox / l; ny = oy / l; }
          else if (qx > qy) { nx = 1; ny = 0; } else { nx = 0; ny = 1; }
          nx *= Math.sign(px) || 1; ny *= Math.sign(py) || 1;
          const t = 1 - inset / bezel;
          const m = t * t * (3 - 2 * t); // smoothstep: أقوى عند الحافة
          dx = -nx * m; dy = -ny * m;
        }
        const o = (j * W + i) * 4;
        d[o] = 128 + dx * 127; d[o + 1] = 128 + dy * 127; d[o + 2] = 128; d[o + 3] = 255;
      }
    }
    ctx.putImageData(img, 0, 0);
    return c.toDataURL("image/png");
  }
  function filterFor(w, h, r, strength) {
    w = Math.round(w / 4) * 4; h = Math.round(h / 4) * 4; r = Math.round(r);
    const key = `${w}x${h}r${r}s${strength}`;
    if (cache.has(key)) return cache.get(key);
    const id = "lgf" + (++seq);
    const bezel = Math.max(8, Math.min(22, Math.min(w, h) * 0.32));
    const NS = "http://www.w3.org/2000/svg";
    const f = document.createElementNS(NS, "filter");
    f.setAttribute("id", id);
    f.setAttribute("filterUnits", "userSpaceOnUse");
    f.setAttribute("x", "0"); f.setAttribute("y", "0"); f.setAttribute("width", w); f.setAttribute("height", h);
    f.setAttribute("color-interpolation-filters", "sRGB");
    const im = document.createElementNS(NS, "feImage");
    im.setAttribute("href", mapURL(w, h, r, bezel));
    im.setAttribute("x", "0"); im.setAttribute("y", "0"); im.setAttribute("width", w); im.setAttribute("height", h);
    im.setAttribute("preserveAspectRatio", "none"); im.setAttribute("result", "map");
    const dm = document.createElementNS(NS, "feDisplacementMap");
    dm.setAttribute("in", "SourceGraphic"); dm.setAttribute("in2", "map");
    dm.setAttribute("scale", String(Math.round(bezel * 2.4 * strength)));
    dm.setAttribute("xChannelSelector", "R"); dm.setAttribute("yChannelSelector", "G");
    f.append(im, dm);
    svgDefs().appendChild(f);
    cache.set(key, id);
    return id;
  }

  /* يطبّق الانكسار على العناصر المحددة (ويعيد الحساب عند تغيّر الحجم) */
  const REFRACT_SEL = ".site-header, .tabbar, .search-dialog, .overlay-card, .tabs, .lg-lens, .publish-bar, .server-bar, [data-lg]";
  const ro = REFRACT ? new ResizeObserver((entries) => entries.forEach((e) => refract(e.target))) : null;
  const seen = new WeakSet();
  function refract(el) {
    const rect = el.getBoundingClientRect();
    if (rect.width < 8 || rect.height < 8) return;
    const cs = getComputedStyle(el);
    const r = parseFloat(cs.borderTopLeftRadius) || 0;
    const blur = el.dataset.lgBlur || cs.getPropertyValue("--lg-blur").trim() || "6px";
    const strength = parseFloat(el.dataset.lgStrength || cs.getPropertyValue("--lg-strength")) || 1;
    const id = filterFor(rect.width, rect.height, r, strength);
    const v = `url(#${id}) blur(${blur}) saturate(1.7) brightness(1.04)`;
    el.style.backdropFilter = v;
    el.style.webkitBackdropFilter = v;
  }
  function scanRefract(scope) {
    if (!REFRACT) return;
    (scope || document).querySelectorAll(REFRACT_SEL).forEach((el) => {
      if (seen.has(el)) return;
      seen.add(el); ro.observe(el); refract(el);
    });
  }

  /* ---------------- العدسة المتنقلة بين الخيارات ---------------- */
  const LENS_SEL = ".tabs, .filter-chips, .server-list, .tabbar nav, .type-opts";
  const ACTIVE = '[aria-selected="true"], [aria-pressed="true"], [aria-current="page"], input:checked + span';
  function activeIn(c) {
    return c.querySelector(ACTIVE);
  }
  function rectOf(c, el) {
    // نحسب الموضع نسبةً للحاوية مع مراعاة التمرير الأفقي
    const cr = c.getBoundingClientRect(), er = el.getBoundingClientRect();
    return { x: er.left - cr.left + c.scrollLeft - c.clientLeft, y: er.top - cr.top + c.scrollTop - c.clientTop, w: er.width, h: er.height };
  }
  function place(c, animate) {
    const lens = c._lgLens;
    if (lens.parentNode !== c) c.prepend(lens); // أُعيد رسم الحاوية (innerHTML) — نرجع العدسة
    const el = activeIn(c);
    if (!el || el.offsetParent === null) { lens.style.opacity = "0"; lens._r = null; return; }
    const r = rectOf(c, el), p = lens._r;
    lens.style.opacity = "1";
    lens.style.width = r.w + "px"; lens.style.height = r.h + "px";
    lens.style.transform = `translate(${r.x}px, ${r.y}px)`;
    const radius = getComputedStyle(el).borderTopLeftRadius;
    if (radius) lens.style.borderRadius = radius;
    lens._r = r;
    if (animate && p && !reduceMotion && (Math.abs(p.x - r.x) > 1 || Math.abs(p.y - r.y) > 1)) {
      const minX = Math.min(p.x, r.x), maxX = Math.max(p.x + p.w, r.x + r.w);
      const minY = Math.min(p.y, r.y), maxY = Math.max(p.y + p.h, r.y + r.h);
      const horiz = Math.abs(p.y - r.y) < 4;
      const mid = horiz
        ? { transform: `translate(${minX}px, ${r.y + r.h * 0.08}px)`, width: maxX - minX + "px", height: r.h * 0.84 + "px", offset: 0.42, easing: "cubic-bezier(.2,1.5,.4,1)" }
        : { transform: `translate(${minX}px, ${minY}px)`, width: maxX - minX + "px", height: maxY - minY + "px", offset: 0.42, easing: "cubic-bezier(.2,1.5,.4,1)" };
      lens.animate([
        { transform: `translate(${p.x}px, ${p.y}px)`, width: p.w + "px", height: p.h + "px", easing: "cubic-bezier(.5,0,.75,.4)" },
        mid,
        { transform: `translate(${r.x}px, ${r.y}px)`, width: r.w + "px", height: r.h + "px" },
      ], { duration: 560 });
      if (REFRACT) setTimeout(() => refract(lens), 580);
    }
  }
  function attachLens(c) {
    if (c._lgLens) return;
    const lens = document.createElement("span");
    lens.className = "lg-lens";
    lens.setAttribute("aria-hidden", "true");
    c.classList.add("lg-has-lens");
    c.prepend(lens);
    c._lgLens = lens;
    place(c, false);
    new MutationObserver(() => place(c, true)).observe(c, { subtree: true, attributes: true, attributeFilter: ["aria-selected", "aria-pressed", "aria-current"], childList: true });
    c.addEventListener("change", () => place(c, true));
    new ResizeObserver(() => place(c, false)).observe(c);
  }
  function scanLens(scope) { (scope || document).querySelectorAll(LENS_SEL).forEach(attachLens); }

  /* ---------------- لمعة تتبع الإصبع + ضغطة تنتفخ ---------------- */
  const SHEEN = ".btn, .chip, .tab, .icon-btn, .server-btn, .card, .dl-item, .credit, .ep-row, .search-item, .m-row, .topt span";
  let raf = 0, last = null;
  function onMove(e) {
    last = e;
    if (raf) return;
    raf = requestAnimationFrame(() => {
      raf = 0;
      const t = last.target && last.target.closest && last.target.closest(SHEEN);
      if (!t) return;
      const r = t.getBoundingClientRect();
      t.style.setProperty("--mx", ((last.clientX - r.left) / r.width * 100).toFixed(1) + "%");
      t.style.setProperty("--my", ((last.clientY - r.top) / r.height * 100).toFixed(1) + "%");
    });
  }

  /* ---------------- التشغيل ---------------- */
  function init() {
    aurora();
    scanLens(); scanRefract();
    document.addEventListener("pointermove", onMove, { passive: true });
    document.addEventListener("pointerdown", onMove, { passive: true });
    document.addEventListener("touchstart", () => {}, { passive: true }); // يفعّل :active في Safari
    let pend = 0;
    new MutationObserver(() => {
      if (pend) return;
      pend = requestAnimationFrame(() => { pend = 0; scanLens(); scanRefract(); });
    }).observe(document.body, { childList: true, subtree: true });
    window.addEventListener("load", () => document.querySelectorAll(".lg-has-lens").forEach((c) => place(c, false)));
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", init); else init();

  window.AoibuGlass = { refract, scan: () => { scanLens(); scanRefract(); }, enabled: REFRACT };
})();
