/* صفحة «مكتبتي»: الإحصائيات + المفضلة + لاحقاً + المزامنة + الإشعارات + الإعدادات.
   كل البيانات محفوظة على جهاز المشاهد (localStorage)، والمزامنة اختيارية بحساب Google. */
(async function () {
  "use strict";
  const A = window.Aoibu;
  const { $, $$, esc, icon } = A;
  await A.siteReady;
  const root = $("#me");

  let lib;
  try { lib = await A.loadLibrary(); } catch (e) { A.showDataError(e); return; }
  const all = [...lib.episodes, ...lib.movies, ...lib.manga];
  const byKey = new Map(all.map((x) => [x.kind + ":" + x.id, x]));
  const NOMINAL = { episode: 24 * 60, movie: 110 * 60, manga: 0 };

  const state = { tab: A.qs("tab") || "fav" };
  const TABS = {
    fav: { label: "المفضلة", icon: "heart", empty: "لا توجد عناصر في مفضلتك بعد — اضغط ❤️ في صفحة أي حلقة أو فيلم لإضافتها هنا." },
    later: { label: "شاهدها لاحقاً", icon: "bookmark", empty: "قائمتك فارغة — اضغط 🔖 «لاحقاً» في صفحة أي حلقة لحفظها هنا." },
    continue: { label: "تابع المشاهدة", icon: "clock", empty: "لم تبدأ مشاهدة أي شيء بعد على هذا الجهاز." },
    watched: { label: "شاهدتها", icon: "check", empty: "لم تُعلِّم أي حلقة بأنك «شاهدتها» بعد." },
  };

  root.innerHTML = `
    <section class="me-hero"><div class="container">
      <div><h1>مكتبتي</h1><p>كل ما يخصك في مكان واحد: المفضلة، وما تريد مشاهدته لاحقاً، وإحصائيات مشاهدتك. البيانات محفوظة على جهازك، ويمكنك مزامنتها مع أجهزتك الأخرى.</p></div>
      <a class="me-sync-chip" id="sync-chip" href="#sync"></a>
    </div></section>
    <section class="container"><div class="stats" id="stats"></div></section>
    <section class="section container" id="lists">
      <div class="me-tabs" role="tablist" id="me-tabs"></div>
      <div class="grid" id="me-grid"></div>
    </section>
    <section class="container me-cards">
      <div class="panel me-card" id="sync"></div>
      <div class="panel me-card" id="notify"></div>
      <div class="panel me-card" id="settings"></div>
    </section>`;

  /* ---------------- الإحصائيات ---------------- */
  const dayOf = (t) => { const d = new Date(Math.abs(t)); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`; };
  const fmtHours = (sec) => {
    const h = Math.floor(sec / 3600), m = Math.round((sec % 3600) / 60);
    if (h >= 1) return { n: h >= 10 ? String(h) : (sec / 3600).toFixed(1).replace(/\.0$/, ""), u: "ساعة" };
    return { n: String(m), u: "دقيقة" };
  };
  function computeStats() {
    const watched = A.lists.items("watched").filter((w) => byKey.has(w.key));
    const wt = A.store.get("wt", {});
    const days = Object.assign({}, A.store.get("days", {}));
    const eps = watched.filter((w) => w.kind === "episode");
    const movies = watched.filter((w) => w.kind === "movie");
    const mangaSeen = new Set([...watched.filter((w) => w.kind === "manga").map((w) => w.id), ...A.history.list().filter((h) => h.kind === "manga").map((h) => h.id)]);
    let seconds = 0;
    const watchedKeys = new Set(watched.map((w) => w.key));
    watched.forEach((w) => {
      const real = wt[w.key] || 0, nom = NOMINAL[w.kind] || 0;
      seconds += Math.max(real, nom);
      if (real < nom * 0.5) { const d = dayOf(w.t); days[d] = (days[d] || 0) + (nom - real); } // شوهدت بسيرفر خارجي: نحسبها تقديرياً
    });
    Object.entries(wt).forEach(([k, v]) => { if (!watchedKeys.has(k)) seconds += v; });
    // أيام متتالية
    const active = new Set(Object.entries(days).filter(([, v]) => v >= 60).map(([d]) => d));
    let streak = 0;
    const cur = new Date();
    if (!active.has(A.today())) cur.setDate(cur.getDate() - 1);
    while (active.has(dayOf(cur.getTime()))) { streak++; cur.setDate(cur.getDate() - 1); }
    // آخر 14 يوم
    const last = [];
    for (let i = 13; i >= 0; i--) { const d = new Date(); d.setDate(d.getDate() - i); const k = dayOf(d.getTime()); last.push({ k, min: Math.round((days[k] || 0) / 60), wd: d.toLocaleDateString("ar", { weekday: "narrow" }) }); }
    const manga = eps.filter((w) => (byKey.get(w.key) || {}).type === "manga").length;
    return { eps: eps.length, movies: movies.length, manga: mangaSeen.size, seconds, streak, last, mangaEps: manga, fillerEps: eps.length - manga, totalEps: lib.episodes.length, totalMovies: lib.movies.length };
  }
  function renderStats() {
    const s = computeStats();
    const pct = s.totalEps ? Math.round((s.eps / s.totalEps) * 100) : 0;
    const h = fmtHours(s.seconds);
    const max = Math.max(30, ...s.last.map((d) => d.min));
    const BADGES = [
      ["🎬", "أول حلقة", s.eps >= 1], ["🔟", "10 حلقات", s.eps >= 10], ["🕵️", "50 حلقة", s.eps >= 50],
      ["💯", "100 حلقة", s.eps >= 100], ["🍿", "كل الأفلام", s.totalMovies > 0 && s.movies >= s.totalMovies],
      ["🔥", "7 أيام متتالية", s.streak >= 7], ["⏱️", "10 ساعات", s.seconds >= 36000], ["🏅", "أكملت كل الحلقات", s.totalEps > 0 && s.eps >= s.totalEps],
    ];
    $("#stats").innerHTML = `
      <div class="stat stat-main">
        <div class="ring" style="--p:${pct}"><div><b>${pct}%</b><small>من الحلقات</small></div></div>
        <div class="stat-main-txt"><b>${s.eps} <small>من ${s.totalEps} حلقة مترجمة</small></b>
          <span>${s.mangaEps} مانجا (أساسية) • ${s.fillerEps} فلر</span>
          <div class="bars" aria-label="نشاطك آخر 14 يوم">${s.last.map((d) => `<i style="--h:${Math.round((d.min / max) * 100)}%" title="${d.k}: ${d.min} دقيقة"><span>${esc(d.wd)}</span></i>`).join("")}</div>
          <small class="bars-cap">نشاطك آخر أسبوعين</small></div>
      </div>
      <div class="stat">${icon("clock")}<b>${h.n} <small>${h.u}</small></b><span>وقت المشاهدة</span></div>
      <div class="stat">${icon("flame")}<b>${s.streak} <small>${s.streak === 1 ? "يوم" : "أيام"}</small></b><span>أيام متتالية</span></div>
      <div class="stat">${icon("film")}<b>${s.movies} <small>من ${s.totalMovies}</small></b><span>أفلام شاهدتها</span></div>
      <div class="stat">${icon("book")}<b>${s.manga}</b><span>فصول مانجا فتحتها</span></div>
      <div class="badges">${BADGES.map(([e, t, ok]) => `<span class="ach ${ok ? "is-on" : ""}" title="${ok ? "حصلت عليها" : "لم تحصل عليها بعد"}"><i>${e}</i>${t}</span>`).join("")}</div>`;
  }

  /* ---------------- القوائم ---------------- */
  function itemsFor(tab) {
    if (tab === "continue") {
      const pos = A.store.get("pos", {});
      const seen = new Set();
      return A.history.list().map((h) => byKey.get(h.kind + ":" + h.id)).filter((x) => x && !seen.has(x) && seen.add(x) && !A.history.isWatched(x.kind, x.id)).map((x) => ({ it: x, note: pos[x.kind + ":" + x.id] ? `تابع من ${fmtT(pos[x.kind + ":" + x.id])}` : "" }));
    }
    return A.lists.items(tab).map((w) => ({ it: byKey.get(w.key), t: w.t })).filter((x) => x.it);
  }
  const fmtT = (s) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
  function renderLists() {
    $("#me-tabs").innerHTML = Object.entries(TABS).map(([k, t]) => `<button class="chip" role="tab" type="button" data-tab="${k}" aria-selected="${k === state.tab}">${icon(t.icon)} ${t.label}<span class="count">${itemsFor(k).length}</span></button>`).join("");
    const items = itemsFor(state.tab);
    const removable = state.tab === "fav" || state.tab === "later" || state.tab === "watched";
    $("#me-grid").innerHTML = items.length
      ? items.map(({ it, note }) => `<div class="me-item">${A.card(it)}${note ? `<span class="me-note">${esc(note)}</span>` : ""}${removable ? `<button class="me-x" type="button" data-rm="${esc(it.kind + ":" + it.id)}" aria-label="إزالة من القائمة" title="إزالة">${icon("close")}</button>` : ""}</div>`).join("")
      : `<div class="me-empty">${icon(TABS[state.tab].icon)}<p>${TABS[state.tab].empty}</p><a class="btn btn-sm" href="./#library">${icon("list")} تصفّح المكتبة</a></div>`;
    A.reveal($("#me-grid"));
  }
  $("#me-tabs").addEventListener("click", (e) => {
    const b = e.target.closest("[data-tab]");
    if (!b) return;
    state.tab = b.dataset.tab;
    history.replaceState(null, "", `?tab=${state.tab}`);
    renderLists();
  });
  $("#me-grid").addEventListener("click", (e) => {
    const b = e.target.closest("[data-rm]");
    if (!b) return;
    e.preventDefault();
    const k = b.dataset.rm, i = k.indexOf(":");
    const kind = k.slice(0, i), id = k.slice(i + 1);
    if (state.tab === "watched") A.history.setWatched(kind, id, false); else A.lists.set(state.tab, kind, id, false);
    A.toast("أُزيلت من القائمة");
    renderLists(); renderStats();
  });

  /* ---------------- المزامنة ---------------- */
  const ago = (t) => {
    if (!t) return "";
    const m = Math.round((Date.now() - t) / 60e3);
    if (m < 1) return "قبل لحظات";
    if (m < 60) return `قبل ${m} دقيقة`;
    const h = Math.round(m / 60);
    return h < 24 ? `قبل ${h} ساعة` : new Date(t).toLocaleDateString("ar", { day: "numeric", month: "long" });
  };
  let serverOk = null;
  async function renderSync() {
    const box = $("#sync"), chip = $("#sync-chip");
    const linked = A.sync.linked();
    const info = A.sync.info();
    chip.innerHTML = linked ? `${icon("cloud")} مزامنة مفعّلة` : `${icon("cloud")} المزامنة متوقفة`;
    chip.classList.toggle("is-on", linked);
    const head = `<h2 class="panel-title">${icon("sync")} المزامنة بين أجهزتك</h2>`;
    if (serverOk === null) {
      box.innerHTML = head + `<p class="muted">لحظة…</p>`;
      const si = await A.serverInfo().catch(() => null);
      serverOk = !!(si && si.api >= 2 && si.clientId);
    }
    if (!serverOk) {
      box.innerHTML = head + `<p class="muted">المزامنة غير متاحة حالياً — يتطلب ذلك تحديث «خادم أويبو» من قِبل إدارة الموقع.</p>`;
      return;
    }
    if (linked) {
      box.innerHTML = head + `<p class="ok-line">${icon("check")} مربوطة بحساب Google ${info.devices > 1 ? `• <b>${info.devices}</b> أجهزة` : ""}</p>
        <p class="muted">المفضلة، وقائمة «لاحقاً»، وما شاهدته، وموضع توقفك — تُزامَن تلقائياً. آخر مزامنة: ${esc(ago(info.at)) || "—"}</p>
        <div class="me-actions"><button class="btn btn-primary btn-sm" type="button" data-act="sync-now">${icon("sync")} زامن الآن</button><button class="btn btn-sm btn-ghost" type="button" data-act="unlink">إيقاف على هذا الجهاز</button></div>`;
    } else {
      box.innerHTML = head + `<p class="muted">سجّل الدخول بحساب Google مرة واحدة، وتابع مشاهدتك من أي جهاز: الهاتف أو الآيباد أو الحاسوب. لا نطّلع على بريدك ولا نحفظه — نستخدم فقط معرّفاً مشفّراً يربط أجهزتك.</p>
        <div class="me-actions"><button class="btn btn-primary g-btn" type="button" data-act="link" disabled>${GOOGLE} ربط بحساب Google</button></div>`;
      A.gauth.prepare().then(() => { const b = $('[data-act="link"]', box); if (b) b.disabled = false; }).catch(() => {
        const b = $('[data-act="link"]', box); if (b) { b.disabled = false; b.dataset.retry = "1"; }
      });
    }
  }
  const GOOGLE = `<svg class="icon g-logo" viewBox="0 0 48 48" aria-hidden="true"><path fill="#FFC107" d="M43.6 20.5H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 12.9 4 4 12.9 4 24s8.9 20 20 20 20-8.9 20-20c0-1.3-.1-2.4-.4-3.5z"/><path fill="#FF3D00" d="m6.3 14.7 6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z"/><path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44z"/><path fill="#1976D2" d="M43.6 20.5H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.4-.4-3.5z"/></svg>`;
  $("#sync").addEventListener("click", async (e) => {
    const b = e.target.closest("[data-act]");
    if (!b || b.disabled) return;
    const act = b.dataset.act;
    if (act === "link") {
      if (b.dataset.retry || !A.gauth.ready()) {
        A.toast("لحظة… جارٍ تجهيز تسجيل الدخول", "info");
        A.gauth.prepare().then(() => { delete b.dataset.retry; A.toast("اضغط الزر مرة أخرى", "info"); }).catch(() => A.toast("تعذّر تحميل تسجيل دخول Google — تأكد من الإنترنت", "error"));
        return;
      }
      b.disabled = true;
      try {
        const r = await A.sync.link();
        A.toast(r.devices > 1 ? `تم الربط ✓ — جُمعت مكتبتك من ${r.devices} أجهزة` : "تم الربط ✓ — أصبحت مكتبتك محفوظة في حسابك", "success");
      } catch (err) {
        b.disabled = false;
        const m = String(err.message || "");
        A.toast(m === "popup_failed_to_open" ? "المتصفح منع نافذة Google — اسمح بالنوافذ المنبثقة" : /denied|cancel|popup_closed/.test(m) ? "تم إلغاء تسجيل الدخول" : "تعذّر الربط — حاول مرة أخرى", "warning");
      }
      renderAll();
    } else if (act === "sync-now") {
      b.disabled = true;
      try { await A.sync.run(true); A.toast("تمت المزامنة ✓", "success"); } catch (err) { A.toast(err.message === "nokey" ? "انتهى الربط — اربط حسابك من جديد" : "تعذّرت المزامنة — تأكد من الإنترنت", "error"); }
      renderAll();
    } else if (act === "unlink") {
      await A.sync.unlink();
      A.toast("أُوقفت المزامنة على هذا الجهاز (تبقى مكتبتك محفوظة عليه)");
      renderSync();
    }
  });

  /* ---------------- الإشعارات ---------------- */
  async function renderNotify() {
    const box = $("#notify");
    const st = await A.push.state();
    const head = `<h2 class="panel-title">${icon("bell")} إشعارات الحلقات الجديدة</h2>`;
    const views = {
      install: `<p class="muted">على الآيفون والآيباد، تعمل الإشعارات بعد إضافة الموقع إلى الشاشة الرئيسية:</p>
        <ol class="steps-ios"><li>اضغط زر <b>المشاركة</b> <span class="ios-share" aria-hidden="true">⬆︎</span> أسفل متصفح Safari</li><li>اختر <b>«إضافة إلى الشاشة الرئيسية»</b></li><li>افتح أويبو من أيقونته، ثم عُد إلى هذه الصفحة وفعّل الإشعارات 🔔</li></ol>`,
      unsupported: `<p class="muted">متصفحك الحالي لا يدعم الإشعارات. جرّب إصداراً حديثاً من Chrome أو Safari.</p>`,
      denied: `<p class="muted">لقد رفضت الإشعارات سابقاً. فعّلها من إعدادات المتصفح ← إعدادات الموقع ← الإشعارات، ثم عُد إلى هنا.</p>`,
      off: `<p class="muted">دع أويبو يُعلمك فور صدور حلقة أو فيلم أو فصل جديد — دون حساب ودون إزعاج.</p>
        <div class="me-actions"><button class="btn btn-primary" type="button" data-act="on">${icon("bell")} فعّل الإشعارات</button></div>`,
      on: `<p class="ok-line">${icon("check")} الإشعارات مفعّلة على هذا الجهاز</p>
        <div class="me-actions"><button class="btn btn-sm" type="button" data-act="test">إرسال إشعار تجريبي</button><button class="btn btn-sm btn-ghost" type="button" data-act="off">إيقاف</button></div>`,
    };
    box.innerHTML = head + (views[st] || views.unsupported);
  }
  $("#notify").addEventListener("click", async (e) => {
    const b = e.target.closest("[data-act]");
    if (!b || b.disabled) return;
    b.disabled = true;
    const act = b.dataset.act;
    try {
      if (act === "on") { await A.push.enable(); A.toast("تم تفعيل الإشعارات 🔔", "success"); }
      if (act === "off") { await A.push.disable(); A.toast("أُوقفت الإشعارات"); }
      if (act === "test") { await A.push.test(); A.toast("أُرسل إشعار تجريبي — سيصلك خلال ثوانٍ", "success"); }
    } catch (err) {
      const m = String(err.message || "");
      A.toast(m === "denied" ? "لم تسمح بالإشعارات" : m === "old-server" ? "تتطلب الإشعارات تحديث خادم أويبو من قِبل إدارة الموقع" : m === "wait" ? "انتظر دقيقة قبل إعادة التجربة" : "تعذّر ذلك — حاول مرة أخرى", "warning");
    }
    renderNotify();
  });

  /* ---------------- الإعدادات ---------------- */
  async function renderSettings() {
    const box = $("#settings");
    const mode = A.glassMode.get();
    const why = await A.liteReady;
    const theme = document.documentElement.getAttribute("data-theme") === "light" ? "light" : "dark";
    const auto = A.store.get("autonext", true);
    const seg = (name, val, opts) => `<div class="seg" role="radiogroup" data-seg="${name}">${opts.map(([v, l]) => `<button type="button" role="radio" data-v="${v}" aria-checked="${v === val}">${l}</button>`).join("")}</div>`;
    box.innerHTML = `<h2 class="panel-title">${icon("gear")} الإعدادات</h2>
      <div class="set-row"><div><b>مظهر الزجاج</b><small>${why ? `الآن: <b>الوضع الخفيف ⚡</b> — ${esc(A.LITE_WHY[why] || "")}` : "الآن: <b>زجاج سائل كامل ✨</b>"}</small></div>
        ${seg("glass", mode, [["auto", "تلقائي"], ["full", "زجاج كامل"], ["lite", "خفيف ⚡"]])}</div>
      <div class="set-row"><div><b>تشغيل الحلقة التالية تلقائياً</b><small>بعد 10 ثوانٍ من نهاية الحلقة (في مشغّل أويبو)</small></div>
        ${seg("autonext", auto ? "on" : "off", [["on", "مفعّل"], ["off", "متوقف"]])}</div>
      <div class="set-row"><div><b>المظهر</b><small>ليلي أو نهاري</small></div>
        ${seg("theme", theme, [["dark", "ليلي 🌙"], ["light", "نهاري ☀️"]])}</div>
      <div class="set-row"><div><b>مسح بياناتي</b><small>يمسح سجل المشاهدة والمفضلة والإحصائيات من هذا الجهاز${A.sync.linked() ? " (وتُوقَف المزامنة عليه، وتبقى نسختك في حساب Google محفوظة)" : ""}</small></div>
        <button class="btn btn-sm btn-ghost" type="button" data-act="wipe">${icon("trash")} مسح</button></div>`;
  }
  $("#settings").addEventListener("click", async (e) => {
    const b = e.target.closest("[data-v]");
    if (b) {
      const seg = b.closest("[data-seg]").dataset.seg, v = b.dataset.v;
      if (seg === "glass") {
        if (v === A.glassMode.get()) return;
        A.glassMode.set(v);
        A.toast("تم ✓ — ستُعاد تحميل الصفحة لتطبيق التغيير", "success");
        setTimeout(() => location.reload(), 700);
        return;
      }
      if (seg === "autonext") A.store.set("autonext", v === "on");
      if (seg === "theme") {
        document.documentElement.setAttribute("data-theme", v);
        A.store.set("theme", v);
        const m = $('meta[name="theme-color"]'); if (m) m.content = v === "light" ? "#f4f6fc" : "#060a17";
      }
      renderSettings();
      return;
    }
    const w = e.target.closest('[data-act="wipe"]');
    if (w) {
      if (!confirm("هل أنت متأكد من مسح سجل المشاهدة والمفضلة والإحصائيات من هذا الجهاز؟")) return;
      if (A.sync.linked()) await A.sync.unlink();
      ["fav", "later", "watched", "wt", "days", "pos", "posAt"].forEach((k) => A.store.set(k, {}));
      A.store.set("history", []);
      A.store.set("syncDirty", false);
      A.toast("تم المسح");
      renderAll();
    }
  });

  function renderAll() { renderStats(); renderLists(); renderSync(); renderNotify(); renderSettings(); }
  renderAll();
  if (location.hash) { const t = $(location.hash); if (t) setTimeout(() => t.scrollIntoView({ behavior: "smooth", block: "start" }), 200); }
  window.addEventListener("aoibu:data", (e) => { if (e.detail && (e.detail.from === "sync" || e.detail.from === "unlink")) { renderStats(); renderLists(); renderSync(); } });
  /* نزامن أول ما تنفتح الصفحة */
  if (A.sync.linked()) A.sync.run(true).then(() => renderSync()).catch(() => {});
})();
