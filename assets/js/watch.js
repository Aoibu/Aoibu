/* صفحة المشاهدة: watch.html?id=1204  أو  watch.html?id=M28 */
(async function () {
  "use strict";
  const A = window.Aoibu;
  const { $, $$, esc, icon } = A;
  const site = await A.siteReady;
  const main = $("main");

  const id = (A.qs("id") || "").trim();
  let lib;
  try { lib = await A.loadLibrary(["episodes", "movies"]); } catch (e) { A.showDataError(e); return; }

  const isMovie = /^m\d/i.test(id);
  const list = (isMovie ? lib.movies : lib.episodes).slice().sort(A.byNumber);
  const item = list.find((x) => x.id.toLowerCase() === id.toLowerCase());

  if (!item) {
    document.title = "غير موجود | Aoibu";
    main.innerHTML = `<div class="container center-card"><div class="panel" style="padding:40px 24px">
      <div style="font-size:52px">🔍</div><h1 style="font-size:26px;margin:8px 0">${id ? `الحلقة «${esc(id)}» غير متوفرة` : "لم يتم تحديد حلقة"}</h1>
      <p style="color:var(--text-2)">قد تكون لم تُترجم بعد أو الرابط غير صحيح.</p>
      <div style="display:flex;gap:10px;justify-content:center;flex-wrap:wrap;margin-top:20px"><a class="btn btn-primary" href="./">${icon("home")} الرئيسية</a><button class="btn" data-open-search>${icon("search")} ابحث عن حلقة</button></div></div></div>`;
    return;
  }

  const kindWord = isMovie ? "الفيلم" : "الحلقة";
  const label = isMovie ? `الفيلم ${item.number}` : `الحلقة ${item.id}`;
  const idx = list.indexOf(item);
  const prev = list[idx - 1], next = list[idx + 1];

  /* ---------- SEO ---------- */
  const fullTitle = `المحقق كونان ${label} مترجم${isMovie ? "" : "ة"}: ${item._title} | Aoibu`;
  const desc = (item.story ? item.story.slice(0, 150) + "…" : `مشاهدة وتحميل ${label} من المحقق كونان مترجمة للعربية بجودة عالية — ${item._title}. ترجمة فريق أويبو.`);
  document.title = fullTitle;
  const setMeta = (sel, attr, val) => { let m = $(sel); if (!m) { m = document.createElement("meta"); const [k, v] = sel.replace(/[\[\]"]/g, "").replace("meta", "").split("="); m.setAttribute(k, v); document.head.appendChild(m); } m.setAttribute(attr, val); };
  setMeta('meta[name="description"]', "content", desc);
  setMeta('meta[property="og:title"]', "content", fullTitle);
  setMeta('meta[property="og:description"]', "content", desc);
  if (item.poster) setMeta('meta[property="og:image"]', "content", new URL(item.poster, location.href).href);
  const canon = $('link[rel="canonical"]'); if (canon) canon.href = `${site.siteUrl || ""}watch.html?id=${encodeURIComponent(item.id)}`;
  const ld = document.createElement("script"); ld.type = "application/ld+json";
  ld.textContent = JSON.stringify(isMovie
    ? { "@context": "https://schema.org", "@type": "Movie", name: `المحقق كونان: ${item._title}`, alternateName: item.titleEn ? `Detective Conan: ${item.titleEn}` : undefined, image: item.poster, description: desc, dateCreated: item.year ? String(item.year) : undefined, inLanguage: "ar" }
    : { "@context": "https://schema.org", "@type": "TVEpisode", name: item._title, episodeNumber: String(item.id), image: item.poster, description: desc, inLanguage: "ar", partOfSeries: { "@type": "TVSeries", name: "المحقق كونان (Detective Conan)" }, datePublished: item.date });
  document.head.appendChild(ld);

  A.history.push(item.kind, item.id);

  /* ---------- البناء ---------- */
  const servers = item._servers;
  const prefer = A.store.get("srv", ""); // يُحفظ فقط عند اختيار المشاهد لسيرفر بنفسه
  let current = Math.max(0, servers.findIndex((s) => s.name === prefer));
  /* سيرفر أويبو فشل على هذا الجهاز خلال آخر 12 ساعة؟ نبدأ بالسيرفر الثاني مباشرة */
  if (!prefer && servers[current] && servers[current].direct && servers.length > 1 && Date.now() - A.store.get("srvFail", 0) < 12 * 3600e3) current = servers.findIndex((s) => !s.direct) >= 0 ? servers.findIndex((s) => !s.direct) : current;
  const credits = item.credits === "default" ? site.defaultCredits || [] : Array.isArray(item.credits) ? item.credits : [];
  const team = site.team || {};
  const meta = !isMovie ? (A.TYPES[item.type] || A.TYPES.filler) : null;

  main.innerHTML = `
  <div class="container">
    <nav class="crumbs" aria-label="مسار التنقل"><a href="./">الرئيسية</a>${icon("next")}<a href="./?tab=${isMovie ? "movies" : "episodes"}#library">${isMovie ? "الأفلام" : "الحلقات"}</a>${icon("next")}<span aria-current="page">${esc(label)}</span></nav>
    <div class="watch-layout">
      <div class="watch-main">
        <div class="player-shell" id="player-shell">
          <div class="player" id="player">
            ${servers.length ? `<button class="player-cover" id="player-cover" type="button" aria-label="تشغيل ${esc(label)}">
              ${item.poster ? `<img src="${esc(item.poster)}"${item._thumb ? ` srcset="${esc(item._thumb.m)} 720w, ${esc(item.poster)} 1280w" sizes="(max-width: 1024px) 100vw, 860px"` : ""} alt="" referrerpolicy="no-referrer" onerror="this.remove()">` : ""}
              <span class="pc-inner"><span class="play-circle">${icon("play", "fill")}</span><span class="pc-hint">اضغط للتشغيل • ${esc(servers[current].name)}</span></span>
            </button>` : `<div class="player-cover" style="cursor:default"><span class="pc-inner"><span class="pc-hint">لا يوجد سيرفر مشاهدة — استخدم روابط التحميل في الأسفل</span></span></div>`}
          </div>
          ${servers.length ? `<div class="server-bar"><span class="label">${icon("server")} السيرفرات</span><div class="server-list" id="server-slot" role="group" aria-label="اختيار السيرفر">
            ${servers.map((s, i) => `<button class="server-btn" type="button" data-server="${i}" aria-pressed="${i === current}">${esc(s.name)}${s.note ? `<span class="q">${esc(s.note)}</span>` : ""}</button>`).join("")}
          </div></div>` : ""}
        </div>

        <div class="watch-toolbar">
          ${list.length > 1 ? `<div class="ep-nav">
            <span class="lg-slot" data-slot="prev"><a class="btn btn-sm ${prev ? "" : "is-disabled"}" ${prev ? `href="${prev._url}"` : 'aria-disabled="true"'} title="${prev ? esc(prev._title) : ""}">${icon("prev")}<span class="btn-label">${kindWord} السابق${isMovie ? "" : "ة"}</span></a></span>
            <span class="lg-slot" data-slot="next"><a class="btn btn-sm ${next ? "btn-primary" : "is-disabled"}" ${next ? `href="${next._url}"` : 'aria-disabled="true"'} title="${next ? esc(next._title) : ""}"><span class="btn-label">${kindWord} التالي${isMovie ? "" : "ة"}</span>${icon("next")}</a></span>
          </div>` : ""}
          <span class="spacer hide-mobile"></span>
          <div class="lg-row" id="actions-slot"><button class="btn btn-sm" type="button" id="watched-btn" aria-pressed="false">${icon("check")}<span class="btn-label">تمت المشاهدة</span></button>
          <button class="btn btn-sm icon-only" type="button" id="fav-btn" aria-pressed="false" title="المفضلة" aria-label="إضافة للمفضلة">${icon("heart")}<span class="btn-label">المفضلة</span></button>
          <button class="btn btn-sm icon-only" type="button" id="later-btn" aria-pressed="false" title="شاهدها لاحقاً" aria-label="شاهدها لاحقاً">${icon("bookmark")}<span class="btn-label">لاحقاً</span></button>
          <button class="btn btn-sm hide-mobile" type="button" id="theater-btn">${icon("theater")}<span class="btn-label">وضع السينما</span></button>
          <button class="btn btn-sm icon-only" type="button" id="share-btn" title="مشاركة" aria-label="مشاركة">${icon("share")}<span class="btn-label">مشاركة</span></button>
          <button class="btn btn-sm icon-only" type="button" id="report-btn" title="إبلاغ عن مشكلة" aria-label="إبلاغ عن مشكلة">${icon("flag")}<span class="btn-label">إبلاغ</span></button></div>
        </div>

        <header class="watch-title">
          <div class="kicker">${isMovie ? `<span class="badge badge-movie">الفيلم ${item.number}</span>${item.year ? `<span class="badge no-dot">${item.year}</span>` : ""}` : `<span>المحقق كونان — الحلقة ${esc(item.id)}</span>${A.typeBadge(item)}`}${A.tagBadges(item)}${item.date ? `<span class="badge no-dot">${icon("clock")} ${esc(A.fmtDate(item.date))}</span>` : ""}</div>
          <h1>${esc(item._title)}</h1>
          ${item.titleEn ? `<p class="en">Detective Conan: ${esc(item.titleEn)}</p>` : ""}
        </header>

        ${item.story || item.note || meta ? `<section class="panel"><h2 class="panel-title">${icon("info")} ${isMovie ? "قصة الفيلم" : "عن الحلقة"}</h2>
          ${item.story ? `<p class="story">${esc(item.story)}</p>` : `<p class="story" style="color:var(--text-3)">${meta ? meta.long : ""}.</p>`}
          ${item.note ? `<div class="note">${icon("book")}<span>${esc(item.note)}</span></div>` : ""}
        </section>` : ""}

        ${item.trailer ? `<section class="panel"><h2 class="panel-title">${icon("play")} الإعلان الرسمي</h2><div class="player" style="border-radius:12px;overflow:hidden"><iframe src="${esc(A.toEmbed(item.trailer))}" title="الإعلان" loading="lazy" allowfullscreen allow="autoplay; encrypted-media; picture-in-picture"></iframe></div></section>` : ""}

        ${item._downloads.length ? `<section class="panel" id="downloads"><h2 class="panel-title">${icon("download")} روابط التحميل</h2><div class="dl-grid">
          ${item._downloads.map((d) => dlItem(d.host, d.quality ? `جودة ${d.quality}` : "تحميل مباشر", d.url)).join("")}
        </div></section>` : ""}

        ${item._soft.length ? `<section class="panel"><h2 class="panel-title">${icon("file")} ملفات السوفت سب (Soft-sub)</h2>
          <p style="color:var(--text-3);font-size:14px;margin:-6px 0 14px">حمّل الفيديو الخام وملف الترجمة المنفصل للمشاهدة بأعلى جودة على مشغّلك المفضّل.</p>
          <div class="dl-grid">${item._soft.map((s) => dlItem(s.label, A.hostName(s.url), s.url, s.kind === "sub" ? "ASS" : "RAW")).join("")}</div></section>` : ""}

        ${credits.length ? `<section class="panel"><h2 class="panel-title">${icon("users")} طاقم العمل</h2><div class="credits">
          ${credits.map((c) => { const link = c.link || team[c.name]; const tag = link ? "a" : "div"; return `<${tag} class="credit" ${link ? `href="${esc(link)}" target="_blank" rel="noopener"` : ""}><span class="avatar">${esc((c.name || "?").replace(/[^A-Za-z؀-ۿ]/g, "").charAt(0).toUpperCase() || "?")}</span><div><b>${esc(c.name)}</b><span>${esc(c.role)}</span></div></${tag}>`; }).join("")}
        </div></section>` : ""}

        <section class="panel"><h2 class="panel-title">${icon("star")} قيّم ${kindWord}</h2>
          <div class="rating"><div class="stars" id="stars" role="radiogroup" aria-label="التقييم">${[1, 2, 3, 4, 5].map((n) => `<button type="button" data-rate="${n}" aria-label="${n} من 5">★</button>`).join("")}</div><span class="rating-avg" id="rating-avg" hidden></span><span class="rating-msg" id="rating-msg">شاركنا رأيك</span></div>
        </section>

        <section class="panel" id="comments"><div class="c-head"><h2 class="panel-title">${icon("chat")} التعليقات <span class="c-count" id="c-count"></span></h2></div>
          <form class="comment-form" id="comment-form">
            <div class="reply-status" id="reply-status"><span>الرد على <b id="reply-name"></b></span><button type="button" class="btn btn-sm btn-ghost" id="reply-cancel">${icon("close")} إلغاء</button></div>
            <input class="input" id="c-name" maxlength="40" placeholder="الاسم (اختياري)" autocomplete="nickname">
            <textarea class="textarea" id="c-content" maxlength="1500" placeholder="اكتب تعليقك هنا… وإن كان يتضمّن حرقاً فعّل خيار «الحرق» في الأسفل 🙏" required></textarea>
            <label class="c-spoil"><input type="checkbox" id="c-spoiler"> <span>تعليقي يتضمّن حرقاً 🤫 <small>— يبقى مخفياً حتى يضغط عليه القارئ. ولإخفاء كلمة فقط: <b dir="ltr">||كلمة||</b></small></span></label>
            <div id="send-slot"><button class="btn btn-primary" type="submit">${icon("chat")} إرسال التعليق</button></div>
          </form>
          <div class="seg c-sort" role="radiogroup" aria-label="ترتيب التعليقات" id="c-sort" hidden><button type="button" role="radio" data-sort="best">الأفضل</button><button type="button" role="radio" data-sort="new">الأحدث</button><button type="button" role="radio" data-sort="old">الأقدم</button></div>
          <div class="comment-list" id="comment-list"><div class="spinner" style="margin:20px auto"></div></div>
        </section>
      </div>

      <aside class="side">
        <div class="ep-list-panel">
          <div class="ep-list-head"><h3>${isMovie ? "كل الأفلام" : "قائمة الحلقات"} <small>${idx + 1} / ${list.length}</small></h3>
            ${list.length > 8 ? `<div id="epf-slot"><label class="field">${icon("search")}<input id="ep-filter" type="search" inputmode="search" placeholder="انتقل إلى حلقة… (مثال: 1187)"></label></div>` : ""}
          </div>
          <div class="ep-list" id="ep-list">${list.map(epRow).join("")}</div>
        </div>
      </aside>
    </div>
  </div>`;

  function dlItem(title, sub, url, logo) {
    const name = logo || title.replace(/[^A-Za-z0-9]/g, "").slice(0, 2).toUpperCase() || "⇩";
    return `<a class="dl-item" href="${esc(url)}" target="_blank" rel="noopener nofollow"><span class="dl-logo" style="${logoColor(title)}">${esc(name)}</span><span class="dl-info"><b>${esc(title)}</b><span>${esc(sub)}</span></span>${icon("download")}</a>`;
  }
  function logoColor(t) {
    const s = t.toLowerCase();
    const c = s.includes("mega") ? "#d9272e" : s.includes("drive") ? "#1a73e8" : s.includes("mediafire") ? "#1299f3" : s.includes("gofile") ? "#3b6fe0" : s.includes("tokyo") ? "#7b3fe4" : s.includes("ترجمة") || s.includes("ass") ? "#0f9a6a" : s.includes("خام") || s.includes("raw") ? "#e07a12" : "";
    return c ? `background:${c}` : "";
  }
  function epRow(e) {
    const cur = e === item;
    const seen = A.history.isWatched(e.kind, e.id);
    return `<a class="ep-row" href="${e._url}" ${cur ? 'aria-current="true"' : ""} data-s="${esc(e._search)}">
      <span class="thumb">${e.poster ? `<img src="${esc(e.poster)}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.remove()">` : ""}<span class="n">${esc(e.kind === "movie" ? "M" + e.number : e.id)}</span>${cur ? `<span class="now">${icon("play", "fill")}</span>` : ""}</span>
      <span class="info"><b>${esc(e._title)}</b><span>${e.kind === "movie" ? (e.year || "") : esc((A.TYPES[e.type] || {}).label || "")}${seen ? ` • <span class="seen">${icon("check")} شاهدتها</span>` : ""}</span></span></a>`;
  }

  /* ---------- المشغّل ---------- */
  const g = {}; // مكونات الزجاج بعد جاهزيتها
  const player = $("#player");
  let own = null; // المشغّل الخاص الحالي
  function load(i, opts = {}) {
    const s = servers[i]; if (!s) return;
    current = i;
    $$(".server-btn").forEach((b) => b.setAttribute("aria-pressed", String(+b.dataset.server === i)));
    if (g.servers) g.servers.update({ value: String(i) });
    if (own) { own.destroy(); own = null; }
    if (s.direct && A.player) {
      player.innerHTML = "";
      own = A.player(player, {
        src: s.url, poster: item.poster, id: `${item.kind}:${item.id}`, title: item._title, badge: label, autoplay: opts.autoplay !== false,
        next: next ? { title: `${kindWord} ${isMovie ? "التالي" : "التالية"}: ${next._title}`, url: next._url } : null,
        onWatched: () => { if (!A.history.isWatched(item.kind, item.id)) setWatched(true, true); },
        onPlay: () => { A.view(item.kind, item.id); A.store.set("srvFail", 0); },
        autoFallback: servers.length > 1,
        onError: servers.length > 1 ? (auto) => {
          const n = (i + 1) % servers.length;
          if (auto) { A.store.set("srvFail", Date.now()); A.toast(`${s.name} لم يعمل على جهازك — تم التحويل تلقائياً إلى ${servers[n].name}`, "info"); }
          else A.toast(`تم التحويل إلى ${servers[n].name}`);
          load(n, { autoplay: true });
        } : null,
      });
      if (opts.focus !== false) own.el.focus({ preventScroll: true });
      return;
    }
    player.innerHTML = `<div class="player-loading"><div class="spinner"></div></div><iframe src="${esc(s.url)}" title="${esc(label)} — ${esc(s.name)}" allow="autoplay; fullscreen; encrypted-media; picture-in-picture" allowfullscreen referrerpolicy="origin"></iframe>`;
    const media = $("iframe", player);
    media.addEventListener("load", () => { const l = $(".player-loading", player); if (l) l.remove(); A.view(item.kind, item.id); }, { once: true });
    setTimeout(() => { const l = $(".player-loading", player); if (l) l.remove(); }, 8000);
    if (!A.history.isWatched(item.kind, item.id)) setWatched(true, true);
  }
  const pick = (i) => { A.store.set("srv", servers[i] ? servers[i].name : ""); load(i); };
  const cover = $("#player-cover");
  if (cover) cover.addEventListener("click", () => load(current));
  $$(".server-btn").forEach((b) => b.addEventListener("click", () => pick(+b.dataset.server)));
  /* جاي من «الحلقة التالية» داخل المشغّل: نبدأ مباشرة */
  if (A.qs("play") === "1" && servers[current] && servers[current].direct) load(current);

  /* ---------- الأزرار ---------- */
  const wBtn = $("#watched-btn");
  function setWatched(v, silent) {
    A.history.setWatched(item.kind, item.id, v);
    wBtn.setAttribute("aria-pressed", String(v));
    wBtn.classList.toggle("btn-accent", false);
    wBtn.style.borderColor = v ? "var(--c-success)" : "";
    wBtn.style.color = v ? "var(--c-success)" : "";
    $(".btn-label", wBtn).textContent = v ? "شاهدتها ✓" : "تمت المشاهدة";
    if (g.actions) g.actions.update({ items: actionItems() });
    if (!silent) A.toast(v ? "أُضيفت إلى ما شاهدته" : "أُزيلت مما شاهدته", v ? "success" : undefined);
  }
  setWatched(A.history.isWatched(item.kind, item.id), true);
  wBtn.addEventListener("click", () => setWatched(wBtn.getAttribute("aria-pressed") !== "true"));
  /* المفضلة و«شاهدها لاحقاً» */
  const LIST_UI = {
    fav: { btn: "#fav-btn", on: "في المفضلة ❤️", off: "المفضلة", added: "أُضيفت إلى المفضلة ❤️", removed: "أُزيلت من المفضلة", color: "#ff5a7a" },
    later: { btn: "#later-btn", on: "في قائمة «لاحقاً»", off: "لاحقاً", added: "أُضيفت إلى قائمة «شاهدها لاحقاً» 🔖", removed: "أُزيلت من «لاحقاً»", color: "#f2c14e" },
  };
  function paintList(name) {
    const u = LIST_UI[name], on = A.lists.has(name, item.kind, item.id), b = $(u.btn);
    b.setAttribute("aria-pressed", String(on));
    b.style.color = on ? u.color : ""; b.style.borderColor = on ? u.color : "";
    $(".btn-label", b).textContent = on ? u.on : u.off;
  }
  function toggleList(name) {
    const on = A.lists.toggle(name, item.kind, item.id);
    paintList(name);
    if (g.actions) g.actions.update({ items: actionItems() });
    A.toast(on ? LIST_UI[name].added : LIST_UI[name].removed, on ? "success" : undefined);
  }
  ["fav", "later"].forEach((n) => { paintList(n); $(LIST_UI[n].btn).addEventListener("click", () => toggleList(n)); });
  window.addEventListener("aoibu:data", (e) => {
    if (e.detail && e.detail.from !== "sync") return;
    ["fav", "later"].forEach(paintList);
    setWatched(A.history.isWatched(item.kind, item.id), true);
  });
  const toggleTheater = () => { document.body.classList.toggle("theater"); $("#player-shell").scrollIntoView({ behavior: "smooth", block: "center" }); };
  const doShare = () => A.share(`المحقق كونان ${label}: ${item._title}`);
  const doReport = () => {
    const srv = servers[current] ? ` (السيرفر: ${servers[current].name})` : "";
    const text = `توجد مشكلة في ${label} من أنمي المحقق كونان${srv}، يُرجى إصلاحها.\n${location.href}`;
    window.open(`https://x.com/intent/tweet?text=${encodeURIComponent(text)}&screen_name=${encodeURIComponent(site.reportTo || "TheConanSign")}`, "_blank", "noopener");
  };
  $("#theater-btn").addEventListener("click", toggleTheater);
  $("#share-btn").addEventListener("click", doShare);
  $("#report-btn").addEventListener("click", doReport);
  function actionItems() {
    const w = A.history.isWatched(item.kind, item.id);
    return [
      { icon: icon("check"), reveal: w ? "شاهدتها ✓" : "تمت المشاهدة", pressed: w, className: w ? "!text-[#3ddc97]" : "", onClick: () => setWatched(!A.history.isWatched(item.kind, item.id)) },
      ...["fav", "later"].map((n) => { const on = A.lists.has(n, item.kind, item.id); return { icon: icon(n === "fav" ? "heart" : "bookmark"), reveal: on ? LIST_UI[n].on : LIST_UI[n].off, pressed: on, className: on ? `!text-[${LIST_UI[n].color}]` : "", onClick: () => toggleList(n) }; }),
      ...(A.narrow(860) ? [] : [{ icon: icon("theater"), reveal: "وضع السينما", onClick: toggleTheater }]),
      { icon: icon("share"), reveal: "مشاركة", onClick: doShare },
      { icon: icon("flag"), reveal: "إبلاغ عن مشكلة", onClick: doReport },
    ];
  }
  document.addEventListener("keydown", (e) => {
    if (/input|textarea/i.test(e.target.tagName)) return;
    if (e.key === "Escape") document.body.classList.remove("theater");
    if (e.altKey && e.key === "ArrowLeft" && next) location.href = next._url;
    if (e.altKey && e.key === "ArrowRight" && prev) location.href = prev._url;
  });

  /* ---------- قائمة الحلقات الجانبية ---------- */
  const epList = $("#ep-list");
  const curRow = $('.ep-row[aria-current="true"]', epList);
  if (curRow) epList.scrollTop = curRow.offsetTop - epList.clientHeight / 2 + curRow.clientHeight / 2;
  const filterRows = (v) => { const q = A.norm(v); $$(".ep-row", epList).forEach((r) => { r.style.display = !q || r.dataset.s.includes(q) ? "" : "none"; }); };
  const goFirst = () => { const first = $$(".ep-row", epList).find((r) => r.style.display !== "none"); if (first) location.href = first.href; };
  const filter = $("#ep-filter");
  if (filter) {
    filter.addEventListener("input", () => filterRows(filter.value));
    filter.addEventListener("keydown", (e) => { if (e.key === "Enter") goFirst(); });
  }

  /* ---------- التقييم ---------- */
  const ep = site.endpoints || {};
  const stars = $$("#stars button"), msg = $("#rating-msg"), avgEl = $("#rating-avg");
  const paint = (n) => stars.forEach((s, i) => s.classList.toggle("on", i < n));
  let mine = A.ratings.mine(item.kind, item.id);
  const newSystem = A.apiReady();
  function showAvg(r) {
    if (!avgEl) return;
    if (!r || !r[1]) { avgEl.hidden = true; return; }
    avgEl.hidden = false;
    avgEl.innerHTML = `<b>${(r[0] / r[1]).toFixed(1)}</b><span class="st">★</span><small>${r[1]} ${r[1] === 1 ? "تقييم" : r[1] <= 10 ? "تقييمات" : "تقييم"}</small>`;
  }
  const mineText = (n) => `تقييمك: ${n}/5 — يمكنك تغييره في أي وقت`;
  if (mine) { paint(mine); msg.textContent = newSystem ? mineText(mine) : `قيّمتها ${mine}/5 — شكراً لك!`; }
  if (newSystem) A.ratings.all().then((m) => showAvg(m[item.kind + ":" + item.id]));
  stars.forEach((s) => {
    s.addEventListener("mouseenter", () => paint(+s.dataset.rate));
    s.addEventListener("click", async () => {
      const n = +s.dataset.rate;
      if (n === mine) return A.toast(`تقييمك ${n}/5 مسجّل ✓`);
      paint(n); msg.textContent = `جاري إرسال تقييمك (${n}/5)…`; msg.style.color = "";
      try {
        if (newSystem) {
          try {
            const r = await A.ratings.rate(item.kind, item.id, n);
            showAvg([r.sum, r.count]);
          } catch (err) {
            if (err.message !== "old-server") throw err;
            if (ep.rating) await fetch(`${ep.rating}?episode=${encodeURIComponent(item.id)}&rating=${n}`, { method: "POST", mode: "no-cors" });
            const r2 = A.store.get("rated", {}); r2[item.kind + ":" + item.id] = n; A.store.set("rated", r2);
          }
        } else {
          if (mine) return A.toast("لقد قيّمت هذه الحلقة سابقاً");
          if (ep.rating) await fetch(`${ep.rating}?episode=${encodeURIComponent(item.id)}&rating=${n}`, { method: "POST", mode: "no-cors" });
          const r2 = A.store.get("rated", {}); r2[item.kind + ":" + item.id] = n; A.store.set("rated", r2);
        }
        mine = n;
        msg.textContent = mineText(n) ; msg.style.color = "var(--c-success)";
        A.toast(`شكراً! قيّمتها ${n}/5 ⭐`, "success");
      } catch (e) { paint(mine); msg.textContent = "تعذّر الإرسال، حاول لاحقاً"; msg.style.color = "var(--c-danger)"; }
    });
  });
  $("#stars").addEventListener("mouseleave", () => paint(mine || 0));

  /* ---------- التعليقات ---------- */
  const cList = $("#comment-list"), form = $("#comment-form");
  let parentId = "";
  const nameEl = $("#c-name");
  nameEl.value = A.store.get("name", "");
  const liked = A.store.get("liked", {});

  async function fetchComments() {
    if (!ep.comments) { cList.innerHTML = ""; return; }
    try {
      const r = await fetch(`${ep.comments}?episode=${encodeURIComponent(item.id)}`);
      const data = await r.json();
      renderComments(Array.isArray(data) ? data : []);
    } catch (e) { cList.innerHTML = `<p style="color:var(--text-3);text-align:center">تعذّر تحميل التعليقات حالياً.</p>`; }
  }
  /* الحرق: التعليق كله يبدأ بـ «[حرق]»، أو جزء منه بين ||…|| */
  const SPOIL = /^\s*\[حرق\]\s*/;
  const ago = (d) => {
    const m = Math.round((Date.now() - d) / 60e3);
    if (m < 1) return "الآن";
    if (m < 60) return `قبل ${m} د`;
    const h = Math.round(m / 60);
    if (h < 24) return `قبل ${h} س`;
    const dd = Math.round(h / 24);
    if (dd < 7) return dd === 1 ? "أمس" : `قبل ${dd} أيام`;
    return d.toLocaleDateString("ar", { year: "numeric", month: "short", day: "numeric" });
  };
  const bodyHTML = (text) => {
    let t = String(text || "");
    const full = SPOIL.test(t);
    if (full) t = t.replace(SPOIL, "");
    const inner = esc(t).replace(/\|\|([\s\S]+?)\|\|/g, (_, x) => `<span class="spoil" role="button" tabindex="0" title="اضغط للإظهار">${x}</span>`);
    return full ? `<div class="spoil-box" role="button" tabindex="0"><span class="spoil-cover">${icon("eye")} يتضمّن حرقاً — اضغط للإظهار</span><div class="spoil-text">${inner}</div></div>` : inner;
  };
  let cData = [], cSort = A.store.get("cSort", "best"), cShown = 8;
  const score = (c) => (+c.likes || 0) * 2 + c.children.length + c.children.reduce((a, x) => a + (+x.likes || 0), 0) * 0.5;
  const time = (c) => +new Date(c.timestamp) || 0;
  function renderComments(data) {
    if (data) {
      const map = {}; data.forEach((c) => { c.children = []; map[c.id] = c; });
      cData = [];
      data.forEach((c) => (c.parent_id && map[c.parent_id] ? map[c.parent_id].children.push(c) : cData.push(c)));
      $("#c-count").textContent = data.length ? `(${data.length})` : "";
    }
    const sortEl = $("#c-sort");
    sortEl.hidden = cData.length < 3;
    $$("[data-sort]", sortEl).forEach((b) => b.setAttribute("aria-checked", b.dataset.sort === cSort));
    if (!cData.length) { cList.innerHTML = `<p style="color:var(--text-3);text-align:center;padding:10px">لا توجد تعليقات بعد — كن أول من يعلّق! ✨</p>`; return; }
    const roots = cData.slice().sort(cSort === "old" ? (a, b) => time(a) - time(b) : cSort === "new" ? (a, b) => time(b) - time(a) : (a, b) => score(b) - score(a) || time(b) - time(a));
    const top = cData.reduce((m, c) => ((+c.likes || 0) > (+(m && m.likes) || 0) ? c : m), null);
    const topId = top && +top.likes >= 3 ? top.id : null;
    cList.innerHTML = roots.slice(0, cShown).map((c) => commentHTML(c, topId)).join("") +
      (roots.length > cShown ? `<button class="btn btn-sm btn-ghost c-more" type="button" data-more>${roots.length - cShown > 10 ? `عرض 10 تعليقات أخرى (باقي ${roots.length - cShown})` : `عرض باقي التعليقات (${roots.length - cShown})`}</button>` : "");
  }
  function commentHTML(c, topId, isReply) {
    const name = c.name || "متابع";
    const d = c.timestamp ? new Date(c.timestamp) : null;
    const kids = c.children.slice().sort((a, b) => time(a) - time(b));
    const hidden = kids.length > 2 ? kids.length - 1 : 0;
    return `<div class="comment${c.id === topId ? " is-top" : ""}" data-cid="${esc(c.id)}"><span class="avatar">${esc(name.trim().charAt(0) || "؟")}</span>
      <div class="comment-box">${c.id === topId ? `<span class="c-top">⭐ الأكثر إعجاباً</span>` : ""}<div class="comment-head"><b>${esc(name)}</b>${d && !isNaN(d) ? `<time datetime="${esc(d.toISOString())}" title="${esc(d.toLocaleString("ar"))}">${ago(d)}</time>` : ""}</div>
      <div class="comment-body">${bodyHTML(c.content)}</div>
      <div class="comment-actions"><button type="button" class="${liked[c.id] ? "liked" : ""}" data-like="${esc(c.id)}" aria-label="إعجاب">${icon("heart", liked[c.id] ? "fill" : "")} <span>${+c.likes || 0}</span></button><button type="button" data-reply="${esc(isReply ? c.parent_id : c.id)}" data-name="${esc(name)}">${icon("reply")} رد</button></div></div>
      ${kids.length ? `<div class="comment-replies">${hidden ? `<button class="c-more-replies" type="button" data-replies>${icon("chat")} عرض ${hidden} ${hidden === 1 ? "رد" : hidden <= 10 ? "ردود" : "رد"}</button><div class="c-hidden" hidden>${kids.slice(0, hidden).map((x) => commentHTML(x, topId, true)).join("")}</div>${commentHTML(kids[hidden], topId, true)}` : kids.map((x) => commentHTML(x, topId, true)).join("")}</div>` : ""}</div>`;
  }
  $("#c-sort").addEventListener("click", (e) => {
    const b = e.target.closest("[data-sort]");
    if (!b || b.dataset.sort === cSort) return;
    cSort = b.dataset.sort; A.store.set("cSort", cSort); cShown = 8;
    renderComments();
  });
  const reveal = (el) => { el.classList.add("is-open"); };
  cList.addEventListener("keydown", (e) => { if ((e.key === "Enter" || e.key === " ") && e.target.matches(".spoil, .spoil-box")) { e.preventDefault(); reveal(e.target); } });
  cList.addEventListener("click", (e) => {
    const sp = e.target.closest(".spoil:not(.is-open), .spoil-box:not(.is-open)");
    if (sp) { reveal(sp); return; }
    if (e.target.closest("[data-more]")) { cShown += 10; renderComments(); return; }
    const mr = e.target.closest("[data-replies]");
    if (mr) { mr.nextElementSibling.hidden = false; mr.remove(); return; }
    const like = e.target.closest("[data-like]");
    if (like) {
      const cid = like.dataset.like; if (liked[cid]) return;
      const span = $("span", like); span.textContent = +span.textContent + 1; like.classList.add("liked", "pop");
      like.querySelector(".icon").classList.add("fill");
      const cc = cData.concat(...cData.map((x) => x.children)).find((x) => String(x.id) === cid); if (cc) cc.likes = (+cc.likes || 0) + 1;
      liked[cid] = 1; A.store.set("liked", liked);
      const fd = new FormData(); fd.append("action", "like"); fd.append("id", cid);
      fetch(ep.comments, { method: "POST", body: fd }).catch(() => {});
    }
    const rep = e.target.closest("[data-reply]");
    if (rep) { parentId = rep.dataset.reply; $("#reply-name").textContent = rep.dataset.name; $("#reply-status").classList.add("show"); $("#c-content").focus(); }
  });
  $("#reply-cancel").addEventListener("click", () => { parentId = ""; $("#reply-status").classList.remove("show"); });
  /* يرسل التعليق ويرجع Promise (زر الزجاج يعرض الانتظار والنتيجة عليه) */
  async function sendComment() {
    const content = $("#c-content").value.trim();
    if (!content) { $("#c-content").focus(); A.toast("اكتب تعليقك أولاً"); throw new Error("empty"); }
    A.store.set("name", nameEl.value.trim());
    const fd = new FormData();
    const spoiler = $("#c-spoiler").checked && !SPOIL.test(content);
    fd.append("action", "add_comment"); fd.append("episode", item.id); fd.append("name", nameEl.value.trim()); fd.append("content", spoiler ? "[حرق] " + content : content); fd.append("parent_id", parentId);
    const r = await fetch(ep.comments, { method: "POST", body: fd }); const d = await r.json();
    if (d.result !== "success") throw new Error("failed");
    $("#c-content").value = ""; $("#c-spoiler").checked = false; parentId = ""; $("#reply-status").classList.remove("show");
    fetchComments();
  }
  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const btn = $("button[type=submit]", form);
    if (!btn) return; // زر الزجاج يتولى الإرسال
    btn.disabled = true; const old = btn.innerHTML; btn.innerHTML = `<span class="spinner" style="width:18px;height:18px;border-width:2px"></span> جاري الإرسال…`;
    try { await sendComment(); A.toast("تم نشر تعليقك ✓", "success"); }
    catch (err) { if (err.message !== "empty") A.toast("فشل الإرسال، حاول مرة أخرى", "error"); }
    finally { btn.disabled = false; btn.innerHTML = old; }
  });

  /* ---------- المكونات الزجاجية الأصلية ---------- */
  A.glass((LG) => {
    const sv = $("#server-slot");
    if (sv && servers.length) {
      const small = A.narrow(560);
      const fits = servers.length <= (small ? 3 : 4) && servers.every((s) => s.name.length <= 22);
      g.servers = fits
        ? LG.tabs(sv, { ariaLabel: "اختيار السيرفر", size: "md", value: String(current), options: servers.map((s, i) => ({ value: String(i), label: s.name, count: (!small && s.note) || undefined })), onChange: (v) => pick(+v) })
        : LG.select(sv, { label: "السيرفر", value: String(current), className: A.narrow(560) ? "w-full" : "w-64", options: servers.map((s, i) => ({ value: String(i), label: s.note ? `${s.name} · ${s.note}` : s.name })), onChange: (v) => pick(+v) });
      sv.classList.add("is-glass");
      if (!fits) { const lb = sv.closest(".server-bar") && sv.closest(".server-bar").querySelector(".label"); if (lb) lb.hidden = true; }
    }
    const pv = $('[data-slot="prev"]'), nx = $('[data-slot="next"]');
    const suffix = isMovie ? "" : "ة";
    if (pv) LG.button(pv, { label: `${kindWord} السابق${suffix}`, href: prev && prev._url, disabled: !prev, title: prev ? prev._title : "", icon: icon("prev"), iconPosition: "start", material: "clear", size: "md" });
    if (nx) LG.button(nx, { label: `${kindWord} التالي${suffix}`, href: next && next._url, disabled: !next, title: next ? next._title : "", icon: icon("next"), iconPosition: "end", material: "tinted", className: "bg-[#2f6bff] text-white", size: "md" });
    g.actions = LG.group($("#actions-slot"), { ariaLabel: `أدوات ${kindWord}`, size: "md", material: "clear", items: actionItems() });
    LG.action($("#send-slot"), { label: "إرسال التعليق", pendingLabel: "جاري الإرسال", successLabel: "تم النشر", errorLabel: "تعذّر الإرسال — اضغط مجدداً", material: "tinted", className: "bg-[#2f6bff] text-white", size: "md", resetAfter: 2200, onAction: sendComment, onError: (err) => { if (err && err.message !== "empty") A.toast("فشل الإرسال، حاول مرة أخرى", "error"); } });
    const epf = $("#epf-slot");
    if (epf) LG.input(epf, { placeholder: "انتقل إلى حلقة… (مثال: 1187)", ariaLabel: "البحث في القائمة", start: icon("search"), size: "md", inputMode: "search", clearLabel: "مسح", onChange: filterRows, onEnter: goFirst });
  });
  if ("IntersectionObserver" in window) {
    const ob = new IntersectionObserver((en) => { if (en[0].isIntersecting) { ob.disconnect(); fetchComments(); } }, { rootMargin: "400px" });
    ob.observe($("#comments"));
  } else fetchComments();
})();
