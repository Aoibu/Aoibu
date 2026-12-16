/* الصفحة الرئيسية: الواجهة + آخر الإضافات + المكتبة بالفلاتر */
(async function () {
  "use strict";
  const A = window.Aoibu;
  const { $, $$, esc, icon } = A;
  const site = await A.siteReady;

  let lib;
  try { lib = await A.loadLibrary(); } catch (e) { A.showDataError(e); return; }
  const all = [...lib.episodes, ...lib.movies, ...lib.manga];

  /* ---------- الواجهة (Hero) ---------- */
  const latestEp = lib.episodes.slice().sort(A.byDateDesc)[0];
  const featured = (site.featured && all.find((x) => x.id === String(site.featured))) || latestEp;
  const hero = $("#hero");
  if (featured) {
    const isEp = featured.kind === "episode";
    hero.innerHTML = `
      <div class="hero-bg">${featured.poster ? `<img src="${esc(A.thumbSrc(featured, "s"))}" alt="" referrerpolicy="no-referrer" onerror="this.remove()">` : ""}</div>
      <div class="container">
        <div>
          <div class="hero-eyebrow"><span class="live"></span>${isEp ? "أحدث حلقة مترجمة" : "مميز الآن"}${A.isNew(featured.date) ? '<span class="badge badge-new">جديد</span>' : ""}</div>
          <h1><span class="num">${isEp ? `المحقق كونان — الحلقة ${esc(featured.id)}` : featured.kind === "movie" ? `الفيلم ${featured.number}` : ""}</span>${esc(featured._title)}</h1>
          <div class="hero-meta">${A.typeBadge(featured)}${A.tagBadges(featured)}${featured.date ? `<span class="badge no-dot">${icon("clock")} ${esc(A.fmtDate(featured.date))}</span>` : ""}</div>
          ${featured.story ? `<p class="hero-story">${esc(featured.story)}</p>` : ""}
          <div class="hero-actions">
            <span class="lg-slot" data-slot="watch"><a class="btn btn-primary" href="${featured._url}">${icon("play", "fill")} شاهد الآن</a></span>
            <span class="lg-slot" data-slot="browse"><a class="btn" href="#library">${icon("list")} تصفّح المكتبة</a></span>
          </div>
          <div class="hero-stats">
            <div><b>${lib.episodes.length}</b><span>حلقة مترجمة</span></div>
            <div><b>${lib.movies.length}</b><span>أفلام</span></div>
            <div><b>${lib.manga.length}</b><span>فصل مانجا</span></div>
          </div>
        </div>
        <a class="hero-poster" href="${featured._url}" aria-label="شاهد ${esc(featured._title)}">
          ${featured.poster ? `<img src="${esc(featured.poster)}"${featured._thumb ? ` srcset="${esc(featured._thumb.m)} 720w, ${esc(featured.poster)} 1280w" sizes="(max-width: 900px) 92vw, 640px"` : ""} alt="${esc(featured._title)}" referrerpolicy="no-referrer" fetchpriority="high">` : ""}
          <span class="play-ring"><span class="play-circle">${icon("play", "fill")}</span></span>
        </a>
      </div>`;
    A.glass((LG) => {
      LG.button($('[data-slot="watch"]', hero), { label: "شاهد الآن", href: featured._url, icon: icon("play", "fill"), iconPosition: "start", material: "tinted", size: "lg", className: "bg-[#2f6bff] text-white" });
      LG.button($('[data-slot="browse"]', hero), { label: "تصفّح المكتبة", href: "#library", icon: icon("list"), iconPosition: "start", material: "clear", size: "lg" });
    });
  }

  /* ---------- البانر ---------- */
  const ann = site.announcement;
  if (ann && ann.show && ann.image) {
    $("#promo").innerHTML = `<div class="container section" style="padding-bottom:0"><a class="promo reveal" href="${esc(ann.link || "#")}"><img src="${esc(ann.image)}" alt="${esc(ann.alt || "")}" loading="lazy" width="2257" height="784"></a></div>`;
  }

  /* ---------- الشرائط الأفقية ---------- */
  function rail(id, title, subtitle, items, moreHref, wrap) {
    if (!items.length) return "";
    return `<section class="section" id="${id}"><div class="container">
      <div class="section-head"><div><h2>${title}</h2>${subtitle ? `<p>${subtitle}</p>` : ""}</div>
        <div class="rail-nav hide-mobile" data-rail-nav="${id}"><button class="icon-btn" data-rail="${id}" data-dir="1" aria-label="السابق">${icon("prev")}</button><button class="icon-btn" data-rail="${id}" data-dir="-1" aria-label="التالي">${icon("next")}</button></div>
        ${moreHref ? `<a class="link-more m" href="${moreHref}">عرض الكل ${icon("next")}</a>` : ""}
      </div>
      <div class="rail"><div class="rail-track">${items.map(wrap || A.card).join("")}</div></div>
    </div></section>`;
  }
  const byKey = new Map(all.map((x) => [x.kind + ":" + x.id, x]));
  const scrollRail = (id, dir) => { const track = $(`#${id} .rail-track`); track.scrollBy({ left: track.clientWidth * 0.85 * dir, behavior: "smooth" }); };
  function wireRails(scope) {
    $$("[data-rail]", scope).forEach((b) => b.addEventListener("click", () => scrollRail(b.dataset.rail, b.dataset.dir === "1" ? 1 : -1)));
    A.glass((LG) => $$("[data-rail-nav]", scope).forEach((nav) => {
      const id = nav.dataset.railNav;
      LG.group(nav, { ariaLabel: "تمرير القائمة", material: "clear", size: "md", items: [
        { icon: icon("prev"), ariaLabel: "السابق", onClick: () => scrollRail(id, 1) },
        { icon: icon("next"), ariaLabel: "التالي", onClick: () => scrollRail(id, -1) },
      ] });
    }));
  }
  function renderRails() {
    const seen = new Set();
    const hist = A.history.list().map((h) => byKey.get(h.kind + ":" + h.id)).filter((x) => x && !seen.has(x) && seen.add(x)).slice(0, 12);
    const fromList = (n) => A.lists.items(n).map((w) => byKey.get(w.key)).filter(Boolean).slice(0, 14);
    const latest = all.slice().sort(A.byDateDesc).slice(0, 14);
    $("#rails").innerHTML =
      rail("continue", "تابع من حيث توقفت", "آخر ما شاهدته", hist, hist.length > 4 ? "me.html?tab=continue" : "") +
      rail("favs", `${icon("heart", "fill")} مفضلتك`, "", fromList("fav"), "me.html?tab=fav") +
      rail("later", `${icon("bookmark")} شاهدها لاحقاً`, "", fromList("later"), "me.html?tab=later") +
      rail("latest", "أحدث الإضافات", "آخر ما أضافه فريق أويبو", latest, "./?tab=episodes&sort=added#library") +
      `<div id="top-rated"></div>`;
    wireRails($("#rails"));
    renderTopRated();
  }

  /* الأعلى تقييماً: متوسط «مرجّح» كي لا تتصدر حلقة لديها تقييم واحد 5/5 */
  let ratingsMap = null;
  async function renderTopRated() {
    if (!A.apiReady()) return;
    if (!ratingsMap) ratingsMap = await A.ratings.all().catch(() => ({}));
    const rows = Object.entries(ratingsMap || {}).filter(([k, r]) => byKey.has(k) && Array.isArray(r) && r[1] >= 3);
    if (rows.length < 4) return;
    const tot = rows.reduce((a, [, r]) => [a[0] + r[0], a[1] + r[1]], [0, 0]);
    const m = tot[0] / tot[1], C = 3;
    const top = rows.map(([k, r]) => ({ it: byKey.get(k), avg: r[0] / r[1], n: r[1], score: (C * m + r[0]) / (C + r[1]) }))
      .sort((a, b) => b.score - a.score || b.n - a.n).slice(0, 14);
    const box = $("#top-rated");
    if (!box) return;
    const avgOf = new Map(top.map((t) => [t.it, t]));
    box.innerHTML = rail("toprated", `${icon("star", "fill")} الأعلى تقييماً`, "حسب تقييمات المشاهدين", top.map((t) => t.it), "", (it) => {
      const t = avgOf.get(it);
      return `<div class="me-item">${A.card(it)}<span class="me-note">★ ${t.avg.toFixed(1)} <small>(${t.n})</small></span></div>`;
    });
    wireRails(box);
    A.reveal(box);
  }
  renderRails();
  window.addEventListener("aoibu:data", (e) => {
    const f = e.detail && e.detail.from;
    if (f === "sync" || f === "fav" || f === "later") { renderRails(); A.reveal($("#rails")); }
  });

  /* ---------- تنبيه الإشعارات (مرة واحدة، ويمكن إغلاقه) ---------- */
  (async () => {
    const off = A.store.get("nudgeOff", 0);
    if (off && Date.now() - off < 45 * 864e5) return;
    if (A.history.list().length < 2) return; // فقط لمن عاد إلى الموقع أكثر من مرة
    const si = await A.serverInfo().catch(() => null);
    if (!si || !si.vapid) return; // الخادم غير محدَّث بعد
    const st = await A.push.state().catch(() => "unsupported");
    if (st !== "off" && st !== "install") return;
    const box = document.createElement("div");
    box.className = "container section";
    box.style.paddingBottom = "0";
    box.innerHTML = `<div class="nudge reveal">${icon("bell")}<div><b>${st === "install" ? "هل تريد إشعاراً فور صدور حلقة جديدة؟" : "دع أويبو يُعلمك بالحلقات الجديدة 🔔"}</b><small>${st === "install" ? "أضف الموقع إلى الشاشة الرئيسية وفعّل الإشعارات من «مكتبتي»" : "إشعار واحد فقط عند صدور حلقة أو فيلم أو فصل — دون إزعاج"}</small></div>
      ${st === "install" ? `<a class="btn btn-sm btn-primary" href="me.html#notify">الطريقة</a>` : `<button class="btn btn-sm btn-primary" type="button" data-nudge="on">فعّل</button>`}
      <button class="icon-btn" type="button" data-nudge="x" aria-label="إغلاق">${icon("close")}</button></div>`;
    $("#rails").before(box);
    A.reveal(box);
    const hide = () => { A.store.set("nudgeOff", Date.now()); box.hidden = true; };
    box.addEventListener("click", async (e) => {
      const b = e.target.closest("[data-nudge]");
      if (!b) return;
      if (b.dataset.nudge === "x") return hide();
      b.disabled = true;
      try { await A.push.enable(); A.toast("تم تفعيل الإشعارات 🔔", "success"); box.hidden = true; }
      catch (err) { A.toast(err.message === "denied" ? "لم تسمح بالإشعارات — يمكنك تفعيلها لاحقاً من «مكتبتي»" : "تعذّر التفعيل حالياً — جرّب من صفحة «مكتبتي»", "warning"); hide(); }
    });
  })();

  /* ---------- المكتبة ---------- */
  const TABS = {
    episodes: { label: "الحلقات", icon: "tv", items: lib.episodes },
    movies: { label: "الأفلام", icon: "film", items: lib.movies },
    manga: { label: "المانجا", icon: "book", items: lib.manga },
  };
  const FILTERS = {
    episodes: [["all", "الكل"], ["manga", "مانجا (أساسية)"], ["filler", "فلر"], ["remaster", "مُعاد إنتاجها"], ["unwatched", "لم أشاهدها"]],
    movies: [["all", "الكل"]],
    manga: [["all", "الكل"], ["chapters", "الفصول"], ["special", "فصول خاصة"]],
  };
  const params = new URLSearchParams(location.search);
  const state = {
    tab: TABS[params.get("tab")] ? params.get("tab") : "episodes",
    type: params.get("type") || "all",
    sort: params.get("sort") || "desc",
    q: params.get("q") || "",
  };

  const tabsEl = $("#lib-tabs"), chipsEl = $("#lib-chips"), grid = $("#lib-grid"), info = $("#lib-info");
  const searchEl = $("#lib-search"), sortEl = $("#lib-sort");
  tabsEl.innerHTML = Object.entries(TABS).map(([k, t]) => `<button class="tab" role="tab" data-tab="${k}" aria-selected="${k === state.tab}">${icon(t.icon)}${t.label}<span class="count">${t.items.length}</span></button>`).join("");
  searchEl.value = state.q;
  sortEl.value = state.sort;

  function filtered() {
    const t = TABS[state.tab];
    let items = t.items.slice();
    const f = state.type;
    if (state.tab === "episodes" && f !== "all") items = f === "unwatched" ? items.filter((x) => !A.history.isWatched(x.kind, x.id)) : items.filter((x) => x.type === f);
    if (state.tab === "manga" && f !== "all") items = items.filter((x) => (f === "special" ? x.special : !x.special));
    const q = A.norm(state.q);
    if (q) { const tokens = q.split(" "); items = items.filter((x) => tokens.every((tk) => x._search.includes(tk))); }
    if (state.sort === "added") items.sort(A.byDateDesc);
    else items.sort(A.byNumber), state.sort === "desc" && items.reverse();
    return items;
  }
  function countFor(tab, key) {
    const items = TABS[tab].items;
    if (key === "all") return items.length;
    if (tab === "episodes") return key === "unwatched" ? items.filter((x) => !A.history.isWatched(x.kind, x.id)).length : items.filter((x) => x.type === key).length;
    if (tab === "manga") return items.filter((x) => (key === "special" ? x.special : !x.special)).length;
    return 0;
  }
  const g = {}; // مكونات الزجاج بعد جاهزيتها
  const SHORT = { manga: "مانجا", filler: "فلر", remaster: "مُعاد إنتاجها", unwatched: "لم أشاهدها", all: "الكل", chapters: "الفصول", special: "خاصة" };
  const chipOptions = () => FILTERS[state.tab].map(([k, l]) => ({ value: k, label: A.narrow(560) ? SHORT[k] || l : l, count: countFor(state.tab, k) }));
  function render() {
    $$(".tab", tabsEl).forEach((b) => b.setAttribute("aria-selected", b.dataset.tab === state.tab));
    const fl = FILTERS[state.tab];
    if (!fl.some(([k]) => k === state.type)) state.type = "all";
    if (g.chips) { chipsEl.hidden = fl.length < 2; if (fl.length > 1) g.chips.update({ options: chipOptions(), value: state.type }); }
    else chipsEl.innerHTML = fl.length > 1 ? fl.map(([k, l]) => `<button class="chip" data-type="${k}" aria-pressed="${k === state.type}">${l}<span class="count">${countFor(state.tab, k)}</span></button>`).join("") : "";
    if (g.tabs) g.tabs.update({ value: state.tab });
    const items = filtered();
    grid.className = "grid" + (state.tab === "movies" ? " grid-movies" : "");
    grid.innerHTML = items.length ? items.map(A.card).join("") : `<div class="empty-state" style="grid-column:1/-1">${icon("search")}<p>لا توجد نتائج مطابقة${state.q ? ` لـ «${esc(state.q)}»` : ""}.</p></div>`;
    info.textContent = `${items.length} ${state.tab === "episodes" ? "حلقة" : state.tab === "movies" ? "فيلم" : "فصل"}${state.q ? ` تطابق «${state.q}»` : ""}`;
    A.reveal(grid);
    const p = new URLSearchParams();
    if (state.tab !== "episodes") p.set("tab", state.tab);
    if (state.type !== "all") p.set("type", state.type);
    if (state.sort !== "desc") p.set("sort", state.sort);
    if (state.q) p.set("q", state.q);
    const qsStr = p.toString();
    history.replaceState(null, "", (qsStr ? "?" + qsStr : location.pathname) + location.hash);
  }
  tabsEl.addEventListener("click", (e) => { const b = e.target.closest("[data-tab]"); if (!b) return; state.tab = b.dataset.tab; state.type = "all"; render(); });
  chipsEl.addEventListener("click", (e) => { const b = e.target.closest("[data-type]"); if (!b) return; state.type = b.dataset.type; render(); });
  let t;
  searchEl.addEventListener("input", () => { clearTimeout(t); t = setTimeout(() => { state.q = searchEl.value.trim(); render(); }, 120); });
  sortEl.addEventListener("change", () => { state.sort = sortEl.value; render(); });

  /* الانتقال للقسم عند الضغط على روابط التبويب من الهيدر/الشريط السفلي */
  document.addEventListener("click", (e) => {
    const a = e.target.closest('a[href*="?tab="]');
    if (!a || !a.href.includes(location.pathname.replace(/index\.html$/, ""))) return;
    const u = new URL(a.href);
    if (u.pathname.replace(/index\.html$/, "") !== location.pathname.replace(/index\.html$/, "")) return;
    e.preventDefault();
    state.tab = u.searchParams.get("tab") || "episodes"; state.type = "all"; state.q = ""; searchEl.value = "";
    if (g.search) g.search.update({ value: "" });
    if (u.searchParams.get("sort")) { state.sort = u.searchParams.get("sort"); sortEl.value = state.sort; if (g.sort) g.sort.update({ value: state.sort }); }
    render();
    $("#library").scrollIntoView({ behavior: "smooth" });
  });

  /* اقتراح عشوائي */
  function randomPick() {
    const pool = filtered();
    if (!pool.length) return A.toast("لا توجد عناصر مطابقة");
    const pick = pool[Math.floor(Math.random() * pool.length)];
    A.toast(`🎲 ${pick.kind === "episode" ? "الحلقة " + pick.id : pick._title}`);
    setTimeout(() => (location.href = pick._url), 900);
  }
  $("#random-btn").addEventListener("click", randomPick);

  /* المكونات الزجاجية الأصلية فوق المكتبة */
  A.glass((LG) => {
    g.tabs = LG.tabs(tabsEl, { ariaLabel: "أقسام المكتبة", size: "lg", value: state.tab, options: Object.entries(TABS).map(([k, t]) => ({ value: k, label: t.label, count: t.items.length })), onChange: (v) => { state.tab = v; state.type = "all"; render(); } });
    tabsEl.classList.add("is-glass");
    g.chips = LG.tabs(chipsEl, { ariaLabel: "تصفية", size: "md", value: state.type, options: chipOptions(), onChange: (v) => { state.type = v; render(); } });
    chipsEl.classList.add("is-glass");
    g.search = LG.input($("#search-slot"), { placeholder: "فلترة بالرقم أو الاسم…", ariaLabel: "فلترة المكتبة", start: icon("search"), size: "lg", value: state.q, clearLabel: "مسح البحث", onChange: (v) => { state.q = v.trim(); render(); } });
    g.sort = LG.select($("#sort-slot"), { label: "الترتيب", value: state.sort, className: A.narrow(860) ? "w-full" : "w-44", options: [{ value: "desc", label: "الأحدث رقماً" }, { value: "asc", label: "الأقدم رقماً" }, { value: "added", label: "آخر ما أُضيف" }], onChange: (v) => { state.sort = v; render(); } });
    LG.button($("#random-slot"), { label: "اقتراح عشوائي", icon: icon("shuffle"), iconPosition: "start", material: "clear", size: "md", onClick: randomPick });
    render();
  });

  render();
  A.reveal();
  if (location.hash === "#library") setTimeout(() => $("#library").scrollIntoView(), 50);
})();
