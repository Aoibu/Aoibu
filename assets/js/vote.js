/* مسابقة أفضل فيلم للمحقق كونان — صفحة التصويت (Vote.html)
   الخادم: Google Apps Script (server/vote/Code.gs) ورابطه في data/site.json → endpoints.vote
   - صوت واحد لكل حساب Google ولكل جهاز (الخادم هو الذي يقرر، لا المتصفح)
   - النتائج ما تنرسل من الخادم إلا بعد وقت الإعلان */
(async function () {
  "use strict";
  const A = window.Aoibu;
  const { $, $$, esc, icon } = A;
  const site = await A.siteReady;

  let V;
  try { V = await A.loadJSON("vote"); } catch (e) { A.showDataError(e); return; }
  const MOVIES = V.movies;
  const byN = Object.fromEntries(MOVIES.map((m) => [m.n, m]));
  const ENDPOINT = (site.endpoints || {}).vote || "";
  const GOLD_FILL = "bg-[#f2c14e] text-[#14123a]";

  /* ---------------- الحالة ---------------- */
  const S = {
    status: null, // ما يرجعه الخادم
    offset: 0, // فرق ساعة الجهاز عن ساعة الخادم
    endAt: Date.parse(V.endAt),
    startAt: Date.parse(V.startAt),
    selected: A.store.get("vote:pick", null),
    myVote: A.store.get("vote:mine", null), // آخر صوت أكّده الخادم لهذا الجهاز
    token: null, // رمز Google (بالذاكرة فقط)
    tab: null,
  };
  const now = () => Date.now() + S.offset;
  const deviceId = (() => {
    let id = A.store.get("vote:device", null);
    if (!/^[a-z0-9-]{16,64}$/.test(id || "")) {
      const b = new Uint8Array(16);
      crypto.getRandomValues(b);
      id = "d" + Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("");
      A.store.set("vote:device", id);
    }
    return id;
  })();

  /* جزر الزجاج: نفكّها قبل ما نبدّل محتوى العنصر (وإلا React يحاول يشيل عناصر مو موجودة) */
  function island(kind, host, props) {
    if (!host || !window.LG || !window.LG[kind]) return null;
    const h = window.LG[kind](host, props);
    host.setAttribute("data-lg", "");
    return h;
  }
  function wipe(el) {
    if (!window.LG) return;
    [...el.querySelectorAll("[data-lg]")].reverse().forEach((h) => { window.LG.unmount(h); h.removeAttribute("data-lg"); });
    if (el.hasAttribute("data-lg")) { window.LG.unmount(el); el.removeAttribute("data-lg"); }
  }

  /* ---------------- تواريخ للعرض ---------------- */
  const fmtWhen = (ms) => {
    try {
      return new Intl.DateTimeFormat("ar-u-nu-latn", { weekday: "long", day: "numeric", month: "long", hour: "numeric", minute: "2-digit", timeZone: "Asia/Baghdad" }).format(ms) + " (بتوقيت بغداد)";
    } catch (e) { return new Date(ms).toLocaleString(); }
  };
  const shortWhen = (ms) => { try { return new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "numeric", timeZone: "Asia/Baghdad" }).format(ms); } catch (e) { return "20/12"; } };

  /* ---------------- الخادم ---------------- */
  async function api(body) {
    if (!ENDPOINT) throw new Error("offline");
    // Apps Script لا يقبل الطلبات المسبقة (preflight): GET عادي، وPOST بنص عادي.
    const r = body
      ? await fetch(ENDPOINT, { method: "POST", body: JSON.stringify(body) })
      : await fetch(`${ENDPOINT}${ENDPOINT.includes("?") ? "&" : "?"}d=${encodeURIComponent(deviceId)}&t=${Date.now()}`);
    if (!r.ok) throw new Error("HTTP " + r.status);
    return r.json();
  }
  async function refresh() {
    try {
      const t0 = Date.now();
      const st = await api();
      if (!st || !st.ok) throw new Error((st && st.error) || "bad");
      S.offset = st.now - Math.round((t0 + Date.now()) / 2);
      S.status = st;
      S.endAt = Date.parse(st.endAt) || S.endAt;
      S.startAt = Date.parse(st.startAt) || S.startAt;
      if (st.myVote) remember(st.myVote);
      return st;
    } catch (e) {
      S.status = S.status || { ok: false, offline: !ENDPOINT, error: String(e.message || e) };
      return S.status;
    }
  }
  function remember(n) { S.myVote = Number(n); A.store.set("vote:mine", S.myVote); }
  const phase = () => {
    const t = now();
    if (S.status && S.status.revealed && S.status.results) return "results";
    if (t >= S.endAt) return "counting"; // انتهى الوقت وننتظر الخادم
    if (t < S.startAt) return "soon";
    if (!ENDPOINT || (S.status && S.status.offline)) return "soon";
    return "open";
  };

  /* ---------------- البطل (Hero) ---------------- */
  const hero = $("#vh");
  // البوسترات الطايرة بالخلفية — نفس أسلوب صور النشر
  const sky = $(".vh-sky", hero);
  const few = A.narrow(640);
  const picks = MOVIES.slice().sort((a, b) => ((a.n * 7) % 29) - ((b.n * 7) % 29)).slice(0, few ? 9 : 16);
  sky.innerHTML = picks.map((m, i) => {
    const col = i % (few ? 3 : 8), row = Math.floor(i / (few ? 3 : 8));
    const x = (col + 0.5) / (few ? 3 : 8) * 100 + ((i * 37) % 11) - 5;
    const y = row * (few ? 34 : 52) + ((i * 53) % 18) - 6;
    const r = ((i * 47) % 30) - 15;
    const s = 0.75 + ((i * 29) % 40) / 100;
    return `<span class="vh-poster" style="--x:${x.toFixed(1)}%;--y:${y}%;--r:${r}deg;--s:${s.toFixed(2)};--d:${(i % 5) * -1.7}s;--t:${9 + (i % 4) * 2}s"><img src="${esc(m.poster)}" alt="" loading="lazy" decoding="async"></span>`;
  }).join("");

  const units = [["d", "يوم"], ["h", "ساعة"], ["m", "دقيقة"], ["s", "ثانية"]];
  $("#cd").innerHTML = units.map(([k, l]) => `<div class="cd-u"><span class="cd-n" data-u="${k}">00</span><small>${l}</small></div>`).join('<span class="cd-sep" aria-hidden="true">:</span>');
  const counters = {};
  let totalCounter = null;
  A.glass((LG) => {
    if (!LG.counter) return;
    // لوحة العدّ زجاج شفاف فوق البوسترات الطايرة (تتحرك وراها، فـ live)
    island("card", $("#vh-panel"), { live: true, tint: 0.12, blur: 5, className: "w-full rounded-[30px] p-0" });
    for (const [k] of units) counters[k] = LG.counter($(`.cd-n[data-u="${k}"]`), { value: 0, minDigits: 2, follow: true });
    const t = (S.status && S.status.total) || 0;
    totalCounter = LG.counter($("#total"), { value: t });
    tick();
  });
  function tick() {
    const target = now() < S.startAt ? S.startAt : S.endAt;
    let left = Math.max(0, Math.floor((target - now()) / 1000));
    const v = { d: Math.floor(left / 86400), h: Math.floor((left % 86400) / 3600), m: Math.floor((left % 3600) / 60), s: left % 60 };
    for (const [k] of units) {
      if (counters[k]) { if (counters[k].props().value !== v[k]) counters[k].update({ value: v[k] }); }
      else { const el = $(`.cd-n[data-u="${k}"]`); if (el) el.textContent = String(v[k]).padStart(2, "0"); }
    }
    if (left === 0 && phase() === "counting" && !tick.waiting) { tick.waiting = true; setTimeout(async () => { await refresh(); tick.waiting = false; render(); }, 2500); }
  }
  function setTotal(n) {
    if (n == null) return;
    if (totalCounter) totalCounter.update({ value: n });
    else $("#total").textContent = n;
  }

  function renderHero() {
    const p = phase();
    const chip = $("#vh-chip");
    const label = { open: "التصويت مفتوح الآن", soon: "التصويت يبدأ قريباً", counting: "انتهى التصويت — جارٍ تجهيز النتائج", results: "النتائج النهائية" }[p];
    chip.className = "vh-chip is-" + p;
    chip.innerHTML = `<span class="pulse"></span>${label}`;
    $("#cd-title").textContent = p === "soon" && now() < S.startAt ? "يبدأ التصويت بعد" : p === "results" ? "انتهى التصويت" : "تُعلن النتائج بعد";
    $("#cd").hidden = p === "results";
    $("#vh-when").textContent = p === "results" ? `أُعلنت النتائج ${fmtWhen(S.endAt)}` : `النتائج: ${fmtWhen(S.endAt)}`;
    if (S.status && S.status.total != null) setTotal(S.status.total);
    $("#total-label").textContent = p === "results" || p === "counting" ? "مجموع الأصوات" : "صوت حتى الآن";
  }

  /* ---------------- التبويبات والبحث ---------------- */
  function tabsFor(p) {
    return p === "results"
      ? [{ value: "results", label: "🏆 النتائج" }, { value: "prev", label: "تصويت 2025" }]
      : [{ value: "vote", label: "🗳️ صوّت" }, { value: "results", label: "🔒 النتائج" }, { value: "prev", label: "تصويت 2025" }];
  }
  let tabsHandle = null, lastTabsKey = "";
  function renderTabs() {
    const p = phase();
    const opts = tabsFor(p);
    if (!S.tab || !opts.some((o) => o.value === S.tab)) S.tab = (location.hash.slice(1) && opts.some((o) => o.value === location.hash.slice(1))) ? location.hash.slice(1) : opts[0].value;
    const key = opts.map((o) => o.value).join() + "|" + S.tab;
    const host = $("#vote-tabs");
    if (key !== lastTabsKey) {
      lastTabsKey = key;
      wipe(host);
      host.innerHTML = `<div class="seg" role="tablist">${opts.map((o) => `<button type="button" role="tab" data-tab="${o.value}" aria-selected="${o.value === S.tab}">${o.label}</button>`).join("")}</div>`;
      $$("[data-tab]", host).forEach((b) => b.addEventListener("click", () => showTab(b.dataset.tab)));
      tabsHandle = null;
      A.glass(() => { tabsHandle = island("tabs", host, { ariaLabel: "أقسام المسابقة", value: S.tab, options: opts, onChange: showTab }); });
    }
    $("#pane-vote").hidden = S.tab !== "vote";
    $("#pane-results").hidden = S.tab !== "results";
    $("#pane-prev").hidden = S.tab !== "prev";
    $("#vote-search").hidden = S.tab !== "vote";
  }
  function showTab(t) {
    S.tab = t;
    history.replaceState(null, "", "#" + t);
    if (tabsHandle && tabsHandle.props().value !== t) tabsHandle.update({ value: t });
    lastTabsKey = "";
    renderTabs();
    renderPanes();
    renderDock();
  }

  let query = "";
  const searchHost = $("#vote-search");
  searchHost.innerHTML = `<input class="input" type="search" placeholder="ابحث باسم الفيلم أو رقمه…" aria-label="ابحث عن فيلم">`;
  $("input", searchHost).addEventListener("input", (e) => { query = e.target.value; filterGrid(); });
  A.glass((LG) => LG.input(searchHost, { placeholder: "ابحث باسم الفيلم أو رقمه…", ariaLabel: "ابحث عن فيلم", start: icon("search"), onChange: (v) => { query = v; filterGrid(); } }));
  function filterGrid() {
    const q = A.norm(query).trim();
    let shown = 0;
    $$(".vcard", $("#grid")).forEach((c) => {
      const m = byN[c.dataset.n];
      const hit = !q || A.norm(`${m.n} ${m.title} ${m.en} ${m.year}`).includes(q);
      c.hidden = !hit;
      shown += hit;
    });
    $("#grid-empty").hidden = shown > 0;
  }

  /* ---------------- شبكة الأفلام ---------------- */
  const grid = $("#grid");
  grid.innerHTML = MOVIES.map((m) => `
    <button type="button" class="vcard" data-n="${m.n}" aria-pressed="false" aria-label="الفيلم ${m.n}: ${esc(m.title)}">
      <span class="vcard-media">
        <img src="${esc(m.poster)}" alt="" loading="lazy" decoding="async" onload="this.classList.add('is-loaded')">
        <span class="vcard-num"><small>الفيلم</small>${m.n}</span>
        ${m.new ? '<span class="vcard-new">جديد</span>' : ""}
        <span class="vcard-check" aria-hidden="true">${icon("check")}</span>
        <span class="vcard-mine">صوتك ✓</span>
      </span>
      <span class="vcard-body"><span class="vcard-title">${esc(m.title)}</span><span class="vcard-meta" dir="auto">${m.year} · ${esc(m.en)}</span></span>
    </button>`).join("");
  grid.addEventListener("click", (e) => {
    const c = e.target.closest(".vcard");
    if (!c || grid.classList.contains("is-locked")) return;
    select(Number(c.dataset.n));
  });
  function select(n) {
    S.selected = S.selected === n ? null : n;
    A.store.set("vote:pick", S.selected);
    paintGrid();
    renderDock();
  }
  function paintGrid() {
    const locked = !!S.myVote || phase() !== "open";
    grid.classList.toggle("is-locked", locked);
    grid.classList.toggle("has-mine", !!S.myVote);
    $$(".vcard", grid).forEach((c) => {
      const n = Number(c.dataset.n);
      const on = !locked && S.selected === n;
      c.classList.toggle("is-selected", on);
      c.classList.toggle("is-mine", S.myVote === n);
      c.setAttribute("aria-pressed", String(on));
      c.disabled = locked && S.myVote !== n;
    });
  }

  /* ---------------- لوحة «صوتك» ---------------- */
  function renderMine() {
    const box = $("#my-vote");
    const p = phase();
    const m = S.myVote && byN[S.myVote];
    let html = "";
    if (m) {
      html = `<div class="mine-in">
        <img class="mine-poster" src="${esc(m.poster)}" alt="">
        <div class="mine-text"><span class="mine-eyebrow">تم تسجيل صوتك ✓</span><b>الفيلم ${m.n}: ${esc(m.title)}</b>
          <p>شكراً لمشاركتك! ${p === "results" ? "النتائج متاحة الآن." : `تُعلن النتائج ${esc(fmtWhen(S.endAt))}.`} ادعُ أصدقاءك للتصويت لفيلمهم المفضل.</p>
          <div class="mine-actions"><span class="lg-slot" data-slot="share"><button class="btn" type="button">${icon("share")} شارك المسابقة</button></span></div></div></div>`;
    } else if (p === "soon") {
      html = `<div class="mine-in is-note"><div class="mine-text"><span class="mine-eyebrow">قريباً</span><b>التصويت يفتح ${S.startAt > now() ? esc(fmtWhen(S.startAt)) : "خلال وقت قصير"}</b><p>يمكنك تصفّح الأفلام الآن واختيار فيلمك المفضل، وفور فتح التصويت أكّد صوتك.</p></div></div>`;
    } else if (p === "open") {
      html = `<div class="mine-in is-note"><div class="mine-text"><span class="mine-eyebrow">كيف أصوّت؟</span><b>اختر فيلمك المفضل من الـ ${MOVIES.length} فيلم، ثم ${S.status && S.status.mode === "google" ? "سجّل دخولك بحساب Google و" : ""}اسحب زر التأكيد.</b><p>صوت واحد فقط لكل شخص ولا يمكن تغييره بعد التأكيد — فاختر بعناية 😉</p></div></div>`;
    }
    box.hidden = !html;
    if (!html) return;
    const key = html;
    if (box.dataset.key === key) return;
    box.dataset.key = key;
    wipe(box);
    box.innerHTML = `<div class="mine-card">${html}</div>`;
    const shareBtn = $('[data-slot="share"] button', box);
    if (shareBtn) shareBtn.addEventListener("click", doShare);
    A.glass((LG) => {
      if (!LG.card) return;
      const s = $('[data-slot="share"]', box);
      if (s) island("button", s, { label: "شارك المسابقة", icon: icon("share"), iconPosition: "start", material: "clear", size: "md", onClick: doShare });
      island("card", $(".mine-card", box), { className: "w-full rounded-[26px] p-4 sm:p-6" });
    });
  }
  const doShare = () => A.share("صوّت لأفضل فيلم للمحقق كونان — مسابقة فريق اويبو", location.href.split("#")[0]);

  /* ---------------- الشريط السفلي (اختيار + تسجيل دخول + تأكيد) ---------------- */
  const dock = $("#dock");
  let dockKey = "";
  function renderDock() {
    const p = phase();
    const m = S.selected && byN[S.selected];
    const show = S.tab === "vote" && p === "open" && !S.myVote && m;
    document.body.classList.toggle("has-dock", !!show);
    if (!show) { if (dockKey) wipe(dock); dock.hidden = true; dockKey = ""; return; }
    const google = S.status && S.status.mode === "google";
    const needLogin = google && !S.token;
    const key = `${m.n}|${needLogin}`;
    dock.hidden = false;
    if (key === dockKey) return;
    dockKey = key;
    wipe(dock);
    dock.innerHTML = `<div class="dock-card"><div class="dock-in">
      <img class="dock-poster" src="${esc(m.poster)}" alt="">
      <div class="dock-text"><small>اخترت</small><b>الفيلم ${m.n}: ${esc(m.title)}</b></div>
      <button class="dock-x" type="button" aria-label="إلغاء الاختيار">${icon("close")}</button>
      <div class="dock-act">${needLogin
        ? `<span class="lg-slot" data-slot="login"><button class="btn btn-primary g-btn" type="button">${GOOGLE} سجّل دخولك بـ Google للتصويت</button></span>`
        : `<span class="lg-slot" data-slot="slide"><button class="btn btn-primary" type="button">أكّد صوتك</button></span>`}</div>
      </div>${needLogin ? '<p class="dock-hint">نستخدم حساب Google فقط لضمان صوت واحد لكل شخص — لا نطّلع على بريدك ولا نحفظه.</p>' : ""}</div>`;
    $(".dock-x", dock).addEventListener("click", () => select(S.selected));
    const loginBtn = $('[data-slot="login"] button', dock);
    if (loginBtn) loginBtn.addEventListener("click", login);
    const plain = $('[data-slot="slide"] button', dock);
    if (plain) plain.addEventListener("click", () => castVote().catch(() => {}));
    A.glass((LG) => {
      if (!LG.card || !LG.slide) return;
      const l = $('[data-slot="login"]', dock);
      if (l) island("button", l, { label: "سجّل دخولك بـ Google للتصويت", icon: GOOGLE, iconPosition: "start", material: "tinted", size: "lg", className: "w-full bg-[#2f6bff] text-white", onClick: login });
      const s = $('[data-slot="slide"]', dock);
      if (s) island("slide", s, { label: "اسحب لتأكيد صوتك", pendingLabel: "جارٍ تسجيل صوتك…", successLabel: "تم التصويت!", errorLabel: "لم يُسجَّل — حاول مرة أخرى", size: "lg", fillClassName: GOLD_FILL, hint: true, className: "w-full", onConfirm: castVote, onError: () => {} });
      island("card", $(".dock-card", dock), { live: true, className: "w-full rounded-[30px] p-0" });
    });
  }
  const GOOGLE = `<svg class="icon g-logo" viewBox="0 0 48 48" aria-hidden="true"><path fill="#FFC107" d="M43.6 20.5H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 12.9 4 4 12.9 4 24s8.9 20 20 20 20-8.9 20-20c0-1.3-.1-2.4-.4-3.5z"/><path fill="#FF3D00" d="m6.3 14.7 6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z"/><path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44z"/><path fill="#1976D2" d="M43.6 20.5H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.4-.4-3.5z"/></svg>`;

  /* ---------------- تسجيل الدخول بـ Google ---------------- */
  let gisLoading = null, tokenClient = null;
  function loadGIS() {
    if (window.google && window.google.accounts && window.google.accounts.oauth2) return Promise.resolve();
    gisLoading = gisLoading || new Promise((ok, bad) => {
      const s = document.createElement("script");
      s.src = "https://accounts.google.com/gsi/client";
      s.async = true;
      s.onload = () => ok();
      s.onerror = () => { gisLoading = null; bad(new Error("gis")); };
      document.head.appendChild(s);
    });
    return gisLoading;
  }
  function login() {
    const cid = S.status && S.status.clientId;
    if (!cid) return;
    if (!tokenClient) {
      A.toast("لحظة… جارٍ تجهيز تسجيل الدخول", "info");
      loadGIS().then(() => A.toast("اضغط الزر مرة أخرى لتسجيل الدخول", "info")).catch(() => A.toast("تعذّر تحميل تسجيل دخول Google — تأكد من الإنترنت أو افتح الصفحة في متصفح Safari/Chrome", "error"));
      return;
    }
    tokenClient.requestAccessToken({ prompt: "" });
  }
  function initTokenClient() {
    const cid = S.status && S.status.clientId;
    if (!cid || tokenClient || !(window.google && google.accounts && google.accounts.oauth2)) return;
    tokenClient = google.accounts.oauth2.initTokenClient({
      client_id: cid,
      scope: "openid",
      callback: (resp) => {
        if (!resp || resp.error || !resp.access_token) { A.toast("لم يتم تسجيل الدخول — حاول مرة أخرى", "warning"); return; }
        S.token = resp.access_token;
        A.toast("تم تسجيل الدخول ✓ — اسحب الآن لتأكيد صوتك", "success");
        renderDock();
      },
      error_callback: (err) => {
        const t = err && err.type;
        A.toast(t === "popup_failed_to_open" ? "المتصفح منع نافذة Google — اسمح بالنوافذ المنبثقة أو افتح الصفحة في متصفح Safari/Chrome" : "تم إلغاء تسجيل الدخول", "warning");
      },
    });
  }

  /* ---------------- إرسال الصوت ---------------- */
  async function castVote() {
    const n = S.selected;
    if (!n || S.myVote) return;
    let res;
    try {
      res = await api({ a: "vote", movie: n, d: deviceId, token: S.token || undefined });
    } catch (e) {
      A.toast("تعذّر الاتصال بخادم التصويت — تأكد من الاتصال بالإنترنت وحاول مرة أخرى", "error");
      throw e;
    }
    if (res && res.ok) {
      remember(res.movie);
      if (S.status) S.status.total = res.total;
      setTotal(res.total);
      celebrate();
      A.toast(`تم تسجيل صوتك للفيلم ${res.movie} 🎉`, "success");
      setTimeout(render, 1400);
      return;
    }
    const err = (res && res.error) || "bad";
    if (err === "already" || err === "device") {
      remember(res.movie);
      A.toast(err === "already" ? `سبق لهذا الحساب التصويت للفيلم ${res.movie} — صوت واحد لكل شخص` : `سبق لهذا الجهاز التصويت للفيلم ${res.movie} — صوت واحد لكل شخص`, "warning");
      setTimeout(render, 900);
      throw new Error(err);
    }
    if (err === "auth") { S.token = null; A.toast("انتهت صلاحية تسجيل الدخول — سجّل دخولك مرة أخرى", "warning"); setTimeout(renderDock, 900); throw new Error(err); }
    if (err === "closed" || err === "notyet") { A.toast(err === "closed" ? "انتهى وقت التصويت" : "التصويت لم يبدأ بعد", "warning"); await refresh(); setTimeout(render, 900); throw new Error(err); }
    A.toast("حدث خطأ — حاول مرة أخرى", "error");
    throw new Error(err);
  }
  function celebrate() {
    if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const box = document.createElement("div");
    box.className = "confetti";
    box.innerHTML = Array.from({ length: 70 }, (_, i) => `<i style="--x:${(i * 37) % 100}vw;--d:${((i * 13) % 10) / 10}s;--r:${(i * 53) % 360}deg;--c:${["#f2c14e", "#ffe29a", "#4b86ff", "#ff2d78", "#ffffff"][i % 5]}"></i>`).join("");
    document.body.appendChild(box);
    setTimeout(() => box.remove(), 4200);
  }

  /* ---------------- النتائج ---------------- */
  function ranked(votes) {
    const list = Object.entries(votes).map(([n, v]) => ({ m: byN[n], v: Number(v) || 0 })).filter((x) => x.m);
    const distinct = [...new Set(list.map((x) => x.v))].sort((a, b) => b - a);
    list.forEach((x) => (x.rank = distinct.indexOf(x.v) + 1));
    list.sort((a, b) => b.v - a.v || a.m.n - b.m.n);
    return list;
  }
  function renderResults(box, votes, { title, note }) {
    const list = ranked(votes);
    const total = list.reduce((s, x) => s + x.v, 0) || 1;
    const max = list[0] ? list[0].v || 1 : 1;
    const medal = ["🥇", "🥈", "🥉"];
    const top = list.filter((x) => x.v > 0).slice(0, 3);
    const order = top.length === 3 ? [top[1], top[0], top[2]] : top;
    wipe(box);
    box.innerHTML = `
      <div class="res-head"><h2>${esc(title)}</h2>${note ? `<p>${note}</p>` : ""}</div>
      <div class="podium">${order.map((x) => `
        <div class="pod pod-${x.rank}" data-rank="${x.rank}"><div class="pod-card">
          <div class="pod-in"><span class="pod-medal">${medal[x.rank - 1] || ""}</span>
          <img src="${esc(x.m.poster)}" alt="" loading="lazy">
          <b>الفيلم ${x.m.n}</b><span class="pod-title">${esc(x.m.title)}</span>
          <span class="pod-votes"><span class="pod-count" data-v="${x.v}">${x.v}</span> صوت</span></div></div></div>`).join("")}</div>
      <ol class="res-list">${list.map((x) => `
        <li class="res-row${x.m.n === S.myVote && box.id === "pane-results" ? " is-mine" : ""}">
          <span class="res-rank">${x.rank}</span><img src="${esc(x.m.poster)}" alt="" loading="lazy">
          <span class="res-main"><span class="res-title">الفيلم ${x.m.n}: ${esc(x.m.title)}${x.m.n === S.myVote && box.id === "pane-results" ? ' <em>صوتك</em>' : ""}</span>
            <span class="res-bar"><span style="width:${x.v ? Math.max(2, Math.round((x.v / max) * 100)) : 0}%"></span></span></span>
          <span class="res-num"><b>${x.v}</b><small>${((x.v / total) * 100).toFixed(1)}%</small></span>
        </li>`).join("")}</ol>`;
    A.glass((LG) => {
      if (!LG.card) return;
      $$(".pod", box).forEach((pod) => {
        const c = $(".pod-count", pod);
        const target = Number(c.dataset.v);
        const h = island("counter", c, { value: 0 });
        island("card", $(".pod-card", pod), { className: "w-full rounded-[26px] p-0" });
        const io = new IntersectionObserver((es) => { if (es.some((e) => e.isIntersecting)) { io.disconnect(); setTimeout(() => h.update({ value: target }), 250); } });
        io.observe(pod);
      });
    });
  }
  let resultsKey = "";
  function renderPanes() {
    const p = phase();
    if (S.tab === "results") {
      const key = p + "|" + (S.status && S.status.total) + "|" + S.myVote;
      if (key !== resultsKey) {
        resultsKey = key;
        const box = $("#pane-results");
        wipe(box);
        if (p === "results") {
          renderResults(box, S.status.results, { title: `نتائج ${V.title} ${V.edition}`, note: `مجموع الأصوات: <b>${S.status.total}</b> — شكراً لكل من شارك 💙` });
        } else {
          box.innerHTML = `<div class="locked"><div class="locked-card"><div class="locked-in">
            <span class="locked-ico">🔒</span><h2>النتائج مخفية حتى الإعلان</h2>
            <p>لا يمكن لأحد الاطلاع على النتائج قبل موعدها — ولا حتى الفريق نفسه 😄<br>تُعلن ${esc(fmtWhen(S.endAt))}.</p>
            <p class="locked-total">عدد المصوّتين حتى الآن: <b>${(S.status && S.status.total) || 0}</b></p></div></div></div>`;
          A.glass(() => island("card", $(".locked-card", box), { className: "w-full rounded-[30px] p-0" }));
        }
      }
    }
    if (S.tab === "prev" && !$("#pane-prev").dataset.done) {
      $("#pane-prev").dataset.done = "1";
      renderResults($("#pane-prev"), V.previous.votes, { title: V.previous.title, note: "النتائج النهائية للتصويت السابق قبل صدور فيلم «ملاك الطريق السريع الساقط»." });
    }
  }

  /* ---------------- الرسم الكامل ---------------- */
  function render() {
    renderHero();
    renderTabs();
    renderMine();
    paintGrid();
    renderPanes();
    renderDock();
    if (S.status && S.status.mode === "google" && !S.myVote) loadGIS().then(initTokenClient).catch(() => {});
  }

  $("#vh-short").textContent = shortWhen(S.endAt);
  render();
  filterGrid();
  A.reveal(document);
  setInterval(tick, 1000);
  tick();
  await refresh();
  render();
  // تحديث العدد كل دقيقة (والنتائج عند وقتها)
  setInterval(async () => {
    if (document.hidden) return;
    const before = phase();
    await refresh();
    if (phase() !== before) { lastTabsKey = ""; S.tab = null; }
    render();
  }, 60000);
  document.addEventListener("visibilitychange", async () => { if (!document.hidden) { await refresh(); render(); } });
})();
