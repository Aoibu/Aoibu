/**
 * خادم أويبو (الإصدار 2) — فريق اويبو
 * ------------------------------------------------------------
 * "الخادم" المجاني للموقع (Google Apps Script + Google Sheets). يشغّل:
 *   1) مسابقة تصويت الأفلام            (ورقتا: الأصوات + النتائج)
 *   2) مزامنة «مكتبتي» بين الأجهزة       (ورقتا: المزامنة + أجهزة المزامنة)
 *   3) إشعارات الحلقات الجديدة          (ورقة: الإشعارات)
 *   4) تقييم الحلقات بالنجوم            (ورقة: التقييمات)
 *   5) إحصائيات الزوار والمشاهدات       (ورقتا: الزيارات + المشاهدات) — تظهر فقط بلوحة النشر
 *
 * طريقة التركيب/التحديث خطوة بخطوة: server/vote/README.md
 * عند التحديث: الصق هذا الملف كاملاً مكان القديم ← حفظ ← Deploy ← Manage deployments ← ✏️ ← New version.
 *
 * - صوت واحد فقط لكل حساب Google ولكل جهاز.
 * - النتائج لا تُرسل لأي أحد قبل وقت الإعلان (END_AT).
 * - لا نحفظ أي بريد أو اسم: الحسابات والأجهزة تُحفظ كبصمة مشفّرة فقط.
 */

const CONFIG = {
  // معرّف عميل Google (OAuth Client ID) — مو سري
  CLIENT_ID: '272931748425-abapodt4tkfb9n2mohem4ragpnhuud63.apps.googleusercontent.com',
  // بداية التصويت ونهايته (ونهايته = وقت إعلان النتائج). التوقيت +03:00 = بغداد / مكة.
  START_AT: '2026-12-15T00:00:00+03:00',
  END_AT: '2026-12-20T20:00:00+03:00',
  // عدد الأفلام في المسابقة (1 → 29)
  MOVIES: 29,
  // رابط الموقع ومستودع GitHub (للإشعارات ولوحة الإحصائيات)
  SITE: 'https://aoibu.github.io/Aoibu/',
  REPO: 'Aoibu/Aoibu',
  TZ: 'Asia/Baghdad',
};

const API = 2;
const VOTES = 'الأصوات';
const RESULTS = 'النتائج';
const SYNC = 'المزامنة';
const SYNC_KEYS = 'أجهزة المزامنة';
const PUSH = 'الإشعارات';
const RATES = 'التقييمات';
const DAYS = 'الزيارات';
const VIEWS = 'المشاهدات';
const HEAD = {};
HEAD[SYNC] = ['الحساب (مشفّر)', 'آخر تحديث', 'البيانات'];
HEAD[SYNC_KEYS] = ['المفتاح (مشفّر)', 'الحساب (مشفّر)', 'أُنشئ', 'آخر استخدام'];
HEAD[PUSH] = ['الاشتراك', 'المفاتيح', 'أُنشئ', 'آخر إرسال ناجح'];
HEAD[RATES] = ['المادة', 'الجهاز (مشفّر)', 'التقييم', 'الوقت'];
HEAD[DAYS] = ['اليوم', 'الزوار', 'المشاهدات', 'زوار جدد'];
HEAD[VIEWS] = ['المادة', 'المشاهدات', 'آخر مشاهدة'];

/* ---------------------------------------------------------------- الطلبات */

function doGet(e) {
  const p = (e && e.parameter) || {};
  try {
    if (p.a === 'ratings') return json(ratings_());
    return json(status_(p.d || ''));
  } catch (err) {
    return json({ ok: false, error: 'server', message: String(err) });
  }
}

const ACTIONS = {
  vote: function (b) { return vote_(b); },
  link: function (b) { return link_(b); },
  sync: function (b) { return sync_(b); },
  unlink: function (b) { return unlink_(b); },
  rate: function (b) { return rate_(b); },
  hit: function (b) { return hit_(b); },
  view: function (b) { return view_(b); },
  stats: function (b) { return stats_(b); },
  'push-sub': function (b) { return pushSub_(b); },
  'push-unsub': function (b) { return pushUnsub_(b); },
  'push-check': function (b) { return pushCheck_(b); },
  'push-test': function (b) { return pushTest_(b); },
};

function doPost(e) {
  let body = {};
  try {
    body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
  } catch (err) {
    return json({ ok: false, error: 'bad' });
  }
  try {
    const fn = body && typeof body.a === 'string' && Object.prototype.hasOwnProperty.call(ACTIONS, body.a) ? ACTIONS[body.a] : null;
    if (fn) {
      const out = fn(body) || {};
      out.api = API;
      return json(out);
    }
    return json(status_(body.d || ''));
  } catch (err) {
    return json({ ok: false, api: API, error: 'server', message: String(err) });
  }
}

/* ---------------------------------------------------------------- الحالة */

function status_(device) {
  const now = Date.now();
  const start = Date.parse(CONFIG.START_AT);
  const end = Date.parse(CONFIG.END_AT);
  const revealed = now >= end;
  const out = {
    ok: true,
    api: API,
    now: now,
    startAt: CONFIG.START_AT,
    endAt: CONFIG.END_AT,
    open: now >= start && now < end,
    revealed: revealed,
    mode: CONFIG.CLIENT_ID ? 'google' : 'device',
    clientId: CONFIG.CLIENT_ID || null,
    movies: CONFIG.MOVIES,
    total: counts_().total,
    myVote: null,
    vapid: vapidPublic_(),
  };
  if (validDevice_(device)) {
    const row = find_(4, device);
    if (row) out.myVote = Number(sheet_().getRange(row, 2).getValue());
  }
  if (revealed) out.results = counts_().byMovie; // فقط بعد وقت الإعلان
  return out;
}

/* ---------------------------------------------------------------- التصويت */

function vote_(b) {
  const now = Date.now();
  if (now < Date.parse(CONFIG.START_AT)) return { ok: false, error: 'notyet' };
  if (now >= Date.parse(CONFIG.END_AT)) return { ok: false, error: 'closed' };
  const movie = Number(b.movie);
  if (!(movie >= 1 && movie <= CONFIG.MOVIES && Math.floor(movie) === movie)) return { ok: false, error: 'bad' };
  const device = String(b.d || '');
  if (!validDevice_(device)) return { ok: false, error: 'bad' };

  let account;
  if (CONFIG.CLIENT_ID) {
    const who = verifyGoogle_(String(b.token || ''));
    if (!who) return { ok: false, error: 'auth' };
    account = hash_('g:' + who);
  } else {
    account = hash_('d:' + device);
  }

  const lock = LockService.getScriptLock();
  lock.waitLock(25000);
  try {
    const sh = sheet_();
    let row = find_(3, account);
    if (row) return { ok: false, error: 'already', movie: Number(sh.getRange(row, 2).getValue()) };
    row = find_(4, device);
    if (row) return { ok: false, error: 'device', movie: Number(sh.getRange(row, 2).getValue()) };
    sh.appendRow([new Date(now), movie, account, device]);
    SpreadsheetApp.flush();
    CacheService.getScriptCache().remove('counts');
  } finally {
    lock.releaseLock();
  }
  return { ok: true, movie: movie, total: counts_().total };
}

/** يتأكد من رمز Google عند Google نفسها، ويرجّع رقم الحساب الثابت (sub) أو null. */
function verifyGoogle_(token) {
  if (!token || token.length > 4096) return null;
  const r = UrlFetchApp.fetch('https://oauth2.googleapis.com/tokeninfo?access_token=' + encodeURIComponent(token), { muteHttpExceptions: true });
  if (r.getResponseCode() !== 200) return null;
  const info = JSON.parse(r.getContentText());
  if (info.aud !== CONFIG.CLIENT_ID && info.azp !== CONFIG.CLIENT_ID) return null; // رمز صادر لموقع آخر
  if (!info.sub) return null;
  if (info.email_verified === 'false' || info.email_verified === false) return null;
  return String(info.sub);
}

/* ---------------------------------------------------------------- جدول التصويت */

function sheet_() {
  const ss = SpreadsheetApp.getActive();
  let sh = ss.getSheetByName(VOTES);
  if (!sh) {
    sh = ss.insertSheet(VOTES);
    sh.appendRow(['الوقت', 'الفيلم', 'الحساب (مشفّر)', 'الجهاز']);
    sh.setFrozenRows(1);
  }
  if (!ss.getSheetByName(RESULTS)) {
    const r = ss.insertSheet(RESULTS);
    const rows = [['الفيلم', 'الأصوات']];
    for (let n = 1; n <= CONFIG.MOVIES; n++) rows.push([n, "=COUNTIF('" + VOTES + "'!B:B," + n + ')']);
    r.getRange(1, 1, rows.length, 2).setValues(rows);
    r.setFrozenRows(1);
  }
  return sh;
}

/** رقم الصف اللي قيمته في العمود col تساوي value، أو 0. */
function find_(col, value) {
  return findIn_(sheet_(), col, value);
}

function counts_() {
  const cache = CacheService.getScriptCache();
  const hit = cache.get('counts');
  if (hit) return JSON.parse(hit);
  const sh = sheet_();
  const last = sh.getLastRow();
  const byMovie = {};
  for (let n = 1; n <= CONFIG.MOVIES; n++) byMovie[n] = 0;
  let total = 0;
  if (last >= 2) {
    sh.getRange(2, 2, last - 1, 1).getValues().forEach(function (r) {
      const n = Number(r[0]);
      if (byMovie[n] != null) {
        byMovie[n] += 1;
        total += 1;
      }
    });
  }
  const res = { total: total, byMovie: byMovie };
  cache.put('counts', JSON.stringify(res), 30);
  return res;
}

/* ---------------------------------------------------------------- مزامنة «مكتبتي» */
// المتصفح يسجّل دخول Google مرة وحدة (link) فياخذ «مفتاح مزامنة» خاص بجهازه،
// وبعدها يزامن بالمفتاح بدون نوافذ دخول. البيانات: المفضلة، لاحقاً، المشاهَد، مكان التوقف، الإحصائيات.

function link_(b) {
  if (!CONFIG.CLIENT_ID) return { ok: false, error: 'off' };
  const who = verifyGoogle_(String(b.token || ''));
  if (!who) return { ok: false, error: 'auth' };
  const account = 'a' + hash_('s:' + who);
  const key = (Utilities.getUuid() + Utilities.getUuid()).replace(/-/g, '').toLowerCase();
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    tab_(SYNC_KEYS).appendRow(['k' + hash_('k:' + key), account, new Date(), new Date()]);
    const data = syncMerge_(account, b.data);
    return { ok: true, key: key, data: data, devices: devicesOf_(account) };
  } finally {
    lock.releaseLock();
  }
}

function sync_(b) {
  const a = accountOfKey_(String(b.key || ''));
  if (!a) return { ok: false, error: 'nokey' };
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    return { ok: true, data: syncMerge_(a.account, b.data), devices: devicesOf_(a.account) };
  } finally {
    lock.releaseLock();
  }
}

function unlink_(b) {
  const a = accountOfKey_(String(b.key || ''));
  if (!a) return { ok: true };
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    const row = findIn_(tab_(SYNC_KEYS), 1, a.keyHash);
    if (row) tab_(SYNC_KEYS).deleteRow(row);
  } finally {
    lock.releaseLock();
  }
  return { ok: true };
}

function accountOfKey_(key) {
  if (!/^[a-f0-9]{64}$/.test(key)) return null;
  const sh = tab_(SYNC_KEYS);
  const keyHash = 'k' + hash_('k:' + key);
  const row = findIn_(sh, 1, keyHash);
  if (!row) return null;
  sh.getRange(row, 4).setValue(new Date());
  return { account: String(sh.getRange(row, 2).getValue()), keyHash: keyHash };
}

function devicesOf_(account) {
  const sh = tab_(SYNC_KEYS);
  const last = sh.getLastRow();
  if (last < 2) return 0;
  return sh.getRange(2, 2, last - 1, 1).getValues().filter(function (r) { return String(r[0]) === account; }).length;
}

function syncMerge_(account, incoming) {
  const sh = tab_(SYNC);
  const row = findIn_(sh, 1, account);
  let stored = {};
  if (row) {
    try { stored = JSON.parse(String(sh.getRange(row, 3).getValue() || '{}')); } catch (err) { stored = {}; }
  }
  const merged = trimState_(mergeState_(cleanState_(stored), cleanState_(incoming)));
  const text = JSON.stringify(merged);
  if (row) sh.getRange(row, 2, 1, 2).setValues([[new Date(), text]]);
  else sh.appendRow([account, new Date(), text]);
  return merged;
}

/* نفس منطق الدمج في assets/js/app.js (mergeState) — أي تعديل هنا لازم ينعكس هناك */
const LWW = ['fav', 'later', 'watched'];
const MAXN = ['wt', 'days', 'rated'];

function mergeState_(a, b) {
  a = a || {};
  b = b || {};
  const out = { v: 1 };
  LWW.forEach(function (n) {
    const o = Object.assign({}, a[n] || {});
    const y = b[n] || {};
    Object.keys(y).forEach(function (k) {
      if (!(k in o) || Math.abs(y[k]) > Math.abs(o[k])) o[k] = y[k];
    });
    out[n] = o;
  });
  MAXN.forEach(function (n) {
    const o = Object.assign({}, a[n] || {});
    const y = b[n] || {};
    Object.keys(y).forEach(function (k) {
      if (!(k in o) || y[k] > o[k]) o[k] = y[k];
    });
    out[n] = o;
  });
  // مكان التوقف: الأحدث يفوز (posAt = وقت آخر تحديث، وإذا ماكو pos يعني انتهت/انحذفت)
  out.pos = {};
  out.posAt = {};
  const ka = a.posAt || {}, kb = b.posAt || {};
  Object.keys(ka).concat(Object.keys(kb)).forEach(function (k) {
    const useB = (kb[k] || 0) > (ka[k] || 0) || !(k in ka);
    const src = useB ? b : a;
    out.posAt[k] = useB ? kb[k] : ka[k];
    if (src.pos && src.pos[k] != null) out.pos[k] = src.pos[k];
  });
  // آخر ما شوهد
  const seen = {};
  out.hist = (a.hist || []).concat(b.hist || [])
    .sort(function (x, y) { return y.t - x.t; })
    .filter(function (h) { const k = h.kind + ':' + h.id; if (seen[k]) return false; seen[k] = 1; return true; })
    .slice(0, 30);
  return out;
}

function cleanState_(s) {
  const out = {};
  if (!s || typeof s !== 'object') return out;
  const okKey = function (k) { return typeof k === 'string' && k.length <= 48; };
  const map = function (m, check) {
    const o = {};
    if (!m || typeof m !== 'object' || Array.isArray(m)) return o;
    Object.keys(m).slice(0, 3000).forEach(function (k) {
      const v = Number(m[k]);
      if (okKey(k) && isFinite(v) && check(v)) o[k] = v;
    });
    return o;
  };
  const any = function () { return true; };
  const pos = function (v) { return v >= 0; };
  LWW.forEach(function (n) { out[n] = map(s[n], any); });
  out.wt = map(s.wt, pos);
  out.days = map(s.days, pos);
  out.rated = map(s.rated, function (v) { return v >= 1 && v <= 5; });
  out.pos = map(s.pos, pos);
  out.posAt = map(s.posAt, pos);
  out.hist = (Array.isArray(s.hist) ? s.hist : []).slice(0, 60).filter(function (h) {
    return h && typeof h.kind === 'string' && h.kind.length <= 10 && typeof h.id === 'string' && h.id.length <= 24 && isFinite(Number(h.t));
  }).map(function (h) { return { kind: h.kind, id: h.id, t: Number(h.t) }; });
  return out;
}

/** يمنع البيانات تكبر للأبد (خلية Google Sheets حدها 50 ألف حرف). */
function trimState_(s) {
  const newest = function (m, n) {
    const ks = Object.keys(m || {}).sort(function (x, y) { return Math.abs(m[y]) - Math.abs(m[x]); }).slice(0, n);
    const o = {};
    ks.forEach(function (k) { o[k] = m[k]; });
    return o;
  };
  const old = Date.now() - 200 * 864e5;
  LWW.forEach(function (n) {
    Object.keys(s[n]).forEach(function (k) { if (s[n][k] < 0 && -s[n][k] < old) delete s[n][k]; }); // حذف قديم جداً
    s[n] = newest(s[n], 1500);
  });
  s.posAt = newest(s.posAt, 150);
  Object.keys(s.pos).forEach(function (k) { if (!(k in s.posAt)) delete s.pos[k]; });
  const days = Object.keys(s.days).sort().slice(-400);
  const d2 = {};
  days.forEach(function (k) { d2[k] = s.days[k]; });
  s.days = d2;
  s.wt = newest(s.wt, 1500);
  while (JSON.stringify(s).length > 45000 && Object.keys(s.wt).length > 50) s.wt = newest(s.wt, Math.floor(Object.keys(s.wt).length * 0.8));
  return s;
}

/* ---------------------------------------------------------------- التقييم بالنجوم */

function rate_(b) {
  const k = String(b.k || '');
  const n = Number(b.n);
  const d = String(b.d || '');
  if (!validItem_(k) || !(n >= 1 && n <= 5 && Math.floor(n) === n) || !validDevice_(d)) return { ok: false, error: 'bad' };
  const who = 'r' + hash_('r:' + d + '|' + k);
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    const sh = tab_(RATES);
    const row = findIn_(sh, 2, who);
    if (row) sh.getRange(row, 3, 1, 2).setValues([[n, new Date()]]);
    else sh.appendRow([k, who, n, new Date()]);
    CacheService.getScriptCache().remove('ratings');
  } finally {
    lock.releaseLock();
  }
  const r = ratingsMap_()[k] || [0, 0];
  return { ok: true, k: k, sum: r[0], count: r[1] };
}

function ratingsMap_() {
  const cache = CacheService.getScriptCache();
  const hit = cache.get('ratings');
  if (hit) return JSON.parse(hit);
  const sh = tab_(RATES);
  const last = sh.getLastRow();
  const out = {};
  if (last >= 2) {
    sh.getRange(2, 1, last - 1, 3).getValues().forEach(function (r) {
      const k = String(r[0]), n = Number(r[2]);
      if (!validItem_(k) || !(n >= 1 && n <= 5)) return;
      out[k] = out[k] || [0, 0];
      out[k][0] += n;
      out[k][1] += 1;
    });
  }
  cache.put('ratings', JSON.stringify(out), 300);
  return out;
}

function ratings_() {
  return { ok: true, api: API, ratings: ratingsMap_() };
}

/* ---------------------------------------------------------------- الزيارات والمشاهدات */
// المتصفح يرسل «زيارة» مرة وحدة باليوم لكل جهاز، و«مشاهدة» مرة باليوم لكل حلقة.

function hit_(b) {
  if (!validDevice_(String(b.d || ''))) return { ok: false, error: 'bad' };
  return bumpDay_(1, 0, Number(b.fresh) ? 1 : 0);
}

function view_(b) {
  const k = String(b.k || '');
  if (!validItem_(k)) return { ok: false, error: 'bad' };
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(5000)) return { ok: true, skipped: true };
  try {
    const sh = tab_(VIEWS);
    const row = findIn_(sh, 1, k);
    if (row) sh.getRange(row, 2, 1, 2).setValues([[Number(sh.getRange(row, 2).getValue() || 0) + 1, new Date()]]);
    else sh.appendRow([k, 1, new Date()]);
    bumpDayLocked_(0, 1, 0);
  } finally {
    lock.releaseLock();
  }
  return { ok: true };
}

function bumpDay_(visitors, views, fresh) {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(5000)) return { ok: true, skipped: true };
  try {
    bumpDayLocked_(visitors, views, fresh);
  } finally {
    lock.releaseLock();
  }
  return { ok: true };
}

function bumpDayLocked_(visitors, views, fresh) {
  const sh = tab_(DAYS);
  const today = Utilities.formatDate(new Date(), CONFIG.TZ, 'yyyy-MM-dd');
  const last = sh.getLastRow();
  if (last >= 2 && dayStr_(sh.getRange(last, 1).getValue()) === today) {
    const v = sh.getRange(last, 2, 1, 3).getValues()[0];
    sh.getRange(last, 2, 1, 3).setValues([[Number(v[0] || 0) + visitors, Number(v[1] || 0) + views, Number(v[2] || 0) + fresh]]);
  } else {
    sh.appendRow(["'" + today, visitors, views, fresh]);
  }
}

function dayStr_(v) {
  if (v && typeof v.getTime === 'function') return Utilities.formatDate(v, CONFIG.TZ, 'yyyy-MM-dd');
  return String(v).replace(/^'/, '');
}

/** لوحة الإحصائيات: فقط لمن عنده صلاحية الكتابة على مستودع الموقع بـ GitHub (نفس توكن لوحة النشر). */
function stats_(b) {
  if (!ghAllowed_(String(b.gh || ''))) return { ok: false, error: 'auth' };
  const days = tab_(DAYS);
  const dl = days.getLastRow();
  const dayRows = dl >= 2 ? days.getRange(Math.max(2, dl - 59), 1, Math.min(60, dl - 1), 4).getValues().map(function (r) {
    return [dayStr_(r[0]), Number(r[1] || 0), Number(r[2] || 0), Number(r[3] || 0)];
  }) : [];
  const views = tab_(VIEWS);
  const vl = views.getLastRow();
  const items = vl >= 2 ? views.getRange(2, 1, vl - 1, 2).getValues().map(function (r) { return [String(r[0]), Number(r[1] || 0)]; }) : [];
  items.sort(function (x, y) { return y[1] - x[1]; });
  const totals = { views: 0, visitors: 0, fresh: 0 };
  if (dl >= 2) days.getRange(2, 2, dl - 1, 3).getValues().forEach(function (r) {
    totals.visitors += Number(r[0] || 0);
    totals.views += Number(r[1] || 0);
    totals.fresh += Number(r[2] || 0);
  });
  const rm = ratingsMap_();
  const rated = Object.keys(rm).map(function (k) { return [k, rm[k][0] / rm[k][1], rm[k][1]]; }).sort(function (x, y) { return y[1] - x[1] || y[2] - x[2]; });
  totals.ratings = rated.reduce(function (s, r) { return s + r[2]; }, 0);
  totals.subs = Math.max(0, tab_(PUSH).getLastRow() - 1);
  totals.syncUsers = Math.max(0, tab_(SYNC).getLastRow() - 1);
  totals.votes = counts_().total;
  return { ok: true, days: dayRows, top: items.slice(0, 25), rated: rated.slice(0, 15), totals: totals, now: Date.now() };
}

function ghAllowed_(tok) {
  if (!tok || tok.length > 300 || /\s/.test(tok)) return false;
  const cache = CacheService.getScriptCache();
  const ck = 'gh' + hash_('gh:' + tok);
  if (cache.get(ck)) return true;
  const r = UrlFetchApp.fetch('https://api.github.com/repos/' + CONFIG.REPO, {
    headers: { Authorization: 'Bearer ' + tok, Accept: 'application/vnd.github+json', 'User-Agent': 'aoibu-server' },
    muteHttpExceptions: true,
  });
  if (r.getResponseCode() !== 200) return false;
  const j = JSON.parse(r.getContentText());
  const ok = !!(j.permissions && (j.permissions.push || j.permissions.admin));
  if (ok) cache.put(ck, '1', 600);
  return ok;
}

/* ---------------------------------------------------------------- الإشعارات (Web Push) */
// المتصفح يشترك ويرسل اشتراكه هنا. عند نشر حلقة جديدة، GitHub يطلب push-check،
// فالخادم يقرأ data/latest.json من الموقع، وإذا لگى إضافة جديدة يرسل إشعار (بدون محتوى)
// لكل المشتركين، والمتصفح نفسه يجيب تفاصيل الحلقة من الموقع ويعرضها.

const PUSH_HOSTS = /^https:\/\/([a-z0-9-]+\.)*(googleapis\.com|mozilla\.com|mozaws\.net|push\.apple\.com|notify\.windows\.com)(:\d+)?\//i;

function pushSub_(b) {
  const s = b.sub || {};
  const ep = String(s.endpoint || '');
  if (!PUSH_HOSTS.test(ep) || ep.length > 1200) return { ok: false, error: 'bad' };
  const keys = JSON.stringify(s.keys || {}).slice(0, 500);
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    const sh = tab_(PUSH);
    const row = findIn_(sh, 1, ep);
    if (!row) sh.appendRow([ep, keys, new Date(), '']);
  } finally {
    lock.releaseLock();
  }
  return { ok: true, vapid: vapidPublic_() };
}

function pushUnsub_(b) {
  const ep = String((b.sub && b.sub.endpoint) || b.endpoint || '');
  if (!ep) return { ok: false, error: 'bad' };
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    const sh = tab_(PUSH);
    const row = findIn_(sh, 1, ep);
    if (row) sh.deleteRow(row);
  } finally {
    lock.releaseLock();
  }
  return { ok: true };
}

/** يرسل إشعار تجريبي لجهاز واحد (زر «جرّب» بصفحة مكتبتي). */
function pushTest_(b) {
  const ep = String((b.sub && b.sub.endpoint) || b.endpoint || '');
  const sh = tab_(PUSH);
  const row = findIn_(sh, 1, ep);
  if (!row) return { ok: false, error: 'nosub' };
  const cache = CacheService.getScriptCache();
  const ck = 'pt' + hash_('pt:' + ep);
  if (cache.get(ck)) return { ok: false, error: 'wait' };
  cache.put(ck, '1', 60);
  const res = sendPush_([[row, ep]]);
  return { ok: res.sent > 0, sent: res.sent, removed: res.removed, codes: res.codes };
}

/** يُستدعى بعد كل نشر (من GitHub Actions): يرسل إشعار إذا ظهرت إضافة جديدة بالموقع. */
function pushCheck_() {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(15000)) return { ok: true, busy: true };
  try {
    const r = UrlFetchApp.fetch(CONFIG.SITE + 'data/latest.json?t=' + Date.now(), { muteHttpExceptions: true });
    if (r.getResponseCode() !== 200) return { ok: false, error: 'site', code: r.getResponseCode() };
    const items = (JSON.parse(r.getContentText()).items || []).filter(function (x) { return x && validItem_(String(x.k || '')); });
    const props = PropertiesService.getScriptProperties();
    const seenText = props.getProperty('push_seen');
    const keys = items.map(function (x) { return String(x.k); });
    if (!seenText) {
      props.setProperty('push_seen', JSON.stringify(keys)); // أول مرة: نحفظ الموجود بدون إرسال
      return { ok: true, init: true, known: keys.length };
    }
    let seen = JSON.parse(seenText);
    const fresh = keys.filter(function (k) { return seen.indexOf(k) < 0; });
    if (!fresh.length) return { ok: true, fresh: [], sent: 0 };
    seen = fresh.concat(seen).slice(0, 400);
    props.setProperty('push_seen', JSON.stringify(seen));
    const res = sendPush_(null);
    return { ok: true, fresh: fresh, sent: res.sent, removed: res.removed };
  } finally {
    lock.releaseLock();
  }
}

/** rows = [[رقم الصف, الاشتراك]] أو null = الكل. يحذف الاشتراكات المنتهية (404/410). */
function sendPush_(rows) {
  const sh = tab_(PUSH);
  if (!rows) {
    const last = sh.getLastRow();
    rows = last >= 2 ? sh.getRange(2, 1, last - 1, 1).getValues().map(function (r, i) { return [i + 2, String(r[0])]; }) : [];
  }
  const v = vapid_();
  const jwts = {};
  let sent = 0;
  const gone = [];
  const codes = [];
  for (let i = 0; i < rows.length; i += 50) {
    const chunk = rows.slice(i, i + 50).filter(function (r) { return PUSH_HOSTS.test(r[1]); });
    const reqs = chunk.map(function (r) {
      const aud = r[1].match(/^https:\/\/[^/]+/)[0];
      if (!jwts[aud]) jwts[aud] = vapidJwt_(aud, v);
      return {
        url: r[1],
        method: 'post',
        payload: '',
        contentType: 'application/octet-stream',
        headers: { TTL: '86400', Urgency: 'high', Authorization: 'vapid t=' + jwts[aud] + ', k=' + v.pub },
        muteHttpExceptions: true,
      };
    });
    if (!reqs.length) continue;
    UrlFetchApp.fetchAll(reqs).forEach(function (res, j) {
      const code = res.getResponseCode();
      codes.push(code);
      if (code >= 200 && code < 300) sent += 1;
      else if (code === 404 || code === 410) gone.push(chunk[j][0]);
    });
  }
  if (gone.length) gone.sort(function (x, y) { return y - x; }).forEach(function (row) { sh.deleteRow(row); });
  return { sent: sent, removed: gone.length, codes: codes.slice(0, 20) };
}

/* ---- مفاتيح VAPID + توقيع ES256 (منحنى P-256) — Apps Script ما بيه هالتوقيع جاهز، فكتبناه هنا ---- */

function vapid_() {
  const props = PropertiesService.getScriptProperties();
  let d = props.getProperty('vapid_d');
  let pub = props.getProperty('vapid_pub');
  if (!d || !pub) {
    const k = EC_.randomScalar();
    d = k.toString(16);
    pub = b64u_(EC_.publicKey(k));
    props.setProperty('vapid_d', d);
    props.setProperty('vapid_pub', pub);
  }
  return { d: BigInt('0x' + d), pub: pub };
}

/** المفتاح العام (يُعطى للمتصفحات). يُولَّد مرة وحدة (عادةً من setup) وتحت قفل حتى ما يتولد مفتاحين. */
function vapidPublic_() {
  const pub = PropertiesService.getScriptProperties().getProperty('vapid_pub');
  if (pub) return pub;
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(10000)) return null;
  try {
    return vapid_().pub;
  } catch (err) {
    return null;
  } finally {
    lock.releaseLock();
  }
}

function vapidJwt_(aud, v) {
  const cache = CacheService.getScriptCache();
  const ck = 'jwt' + hash_('jwt:' + aud + v.pub);
  const hit = cache.get(ck);
  if (hit) return hit;
  const head = b64u_(Utilities.newBlob(JSON.stringify({ typ: 'JWT', alg: 'ES256' })).getBytes());
  const body = b64u_(Utilities.newBlob(JSON.stringify({ aud: aud, exp: Math.floor(Date.now() / 1000) + 12 * 3600, sub: CONFIG.SITE })).getBytes());
  const input = head + '.' + body;
  const jwt = input + '.' + b64u_(EC_.sign(input, v.d));
  cache.put(ck, jwt, 6 * 3600);
  return jwt;
}

function b64u_(bytes) {
  return Utilities.base64EncodeWebSafe(bytes).replace(/=+$/, '');
}

const EC_ = (function () {
  const B = function (x) { return BigInt(x); };
  const Z = B(0), ONE = B(1), TWO = B(2), THREE = B(3), EIGHT = B(8), MASK = B(255);
  const P = B('0xffffffff00000001000000000000000000000000ffffffffffffffffffffffff');
  const N = B('0xffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551');
  const A = P - THREE;
  const G = [B('0x6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296'), B('0x4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5')];
  const mod = function (a, m) { const r = a % m; return r < Z ? r + m : r; };
  function inv(a, m) {
    let r0 = mod(a, m), r1 = m, s0 = ONE, s1 = Z;
    while (r1 !== Z) {
      const q = r0 / r1;
      const r2 = r0 - q * r1; r0 = r1; r1 = r2;
      const s2 = s0 - q * s1; s0 = s1; s1 = s2;
    }
    return mod(s0, m);
  }
  function dbl(p) {
    if (!p || p[1] === Z) return null;
    const l = mod((THREE * p[0] * p[0] + A) * inv(TWO * p[1], P), P);
    const x = mod(l * l - TWO * p[0], P);
    return [x, mod(l * (p[0] - x) - p[1], P)];
  }
  function add(p, q) {
    if (!p) return q;
    if (!q) return p;
    if (p[0] === q[0]) return mod(p[1] + q[1], P) === Z ? null : dbl(p);
    const l = mod((q[1] - p[1]) * inv(q[0] - p[0], P), P);
    const x = mod(l * l - p[0] - q[0], P);
    return [x, mod(l * (p[0] - x) - p[1], P)];
  }
  function mul(k, p) {
    let r = null, q = p;
    while (k > Z) {
      if (k & ONE) r = add(r, q);
      q = dbl(q);
      k = k >> ONE;
    }
    return r;
  }
  function toBytes(x) {
    const out = [];
    for (let i = 0; i < 32; i++) { out.unshift(Number(x & MASK)); x = x >> EIGHT; }
    return out;
  }
  function fromBytes(bytes) {
    let x = Z;
    for (let i = 0; i < bytes.length; i++) x = (x << EIGHT) + B(bytes[i] & 255);
    return x;
  }
  const sha = function (s) { return Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, s); };
  function randomScalar() {
    const h = sha(Utilities.getUuid() + '|' + Utilities.getUuid() + '|' + Utilities.getUuid() + '|' + Date.now());
    return mod(fromBytes(h), N - ONE) + ONE;
  }
  return {
    randomScalar: randomScalar,
    publicKey: function (d) {
      const q = mul(d, G);
      return [4].concat(toBytes(q[0]), toBytes(q[1]));
    },
    sign: function (msg, d) {
      const e = fromBytes(sha(msg));
      for (;;) {
        const k = randomScalar();
        const r = mod(mul(k, G)[0], N);
        if (r === Z) continue;
        const s = mod(inv(k, N) * (e + r * d), N);
        if (s === Z) continue;
        return toBytes(r).concat(toBytes(s));
      }
    },
  };
})();

/* ---------------------------------------------------------------- أدوات */

function tab_(name) {
  const ss = SpreadsheetApp.getActive();
  let sh = ss.getSheetByName(name);
  if (!sh) {
    sh = ss.insertSheet(name);
    sh.appendRow(HEAD[name] || ['']);
    sh.setFrozenRows(1);
  }
  return sh;
}

/** رقم الصف اللي قيمته في العمود col تساوي value، أو 0. */
function findIn_(sh, col, value) {
  const last = sh.getLastRow();
  if (last < 2) return 0;
  const hit = sh.getRange(2, col, last - 1, 1).createTextFinder(String(value)).matchEntireCell(true).findNext();
  return hit ? hit.getRow() : 0;
}

function validDevice_(d) {
  return /^[a-z0-9-]{16,64}$/.test(String(d || ''));
}

function validItem_(k) {
  return /^(episode|movie|manga):[A-Za-z0-9.-]{1,20}$/.test(String(k || ''));
}

function hash_(s) {
  const props = PropertiesService.getScriptProperties();
  let salt = props.getProperty('salt');
  if (!salt) {
    salt = Utilities.getUuid();
    props.setProperty('salt', salt);
  }
  return Utilities.base64EncodeWebSafe(Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + '|' + s)).slice(0, 32);
}

function json(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}

/** شغّل هذه الدالة مرة وحدة من المحرر (زر ▶ تشغيل) حتى تجهز الأوراق وتعطي الصلاحيات. */
function setup() {
  sheet_();
  hash_('test');
  tab_(SYNC);
  tab_(SYNC_KEYS);
  tab_(PUSH);
  tab_(RATES);
  tab_(DAYS);
  tab_(VIEWS);
  vapid_();
  UrlFetchApp.fetch('https://oauth2.googleapis.com/tokeninfo?access_token=x', { muteHttpExceptions: true });
  try { pushCheck_(); } catch (err) { /* أول نشر جاي يكمّلها */ } // يحفظ آخر الإضافات الحالية حتى أول إشعار يكون للحلقة الجاية
  Logger.log('جاهز ✅ — هسه سوّي Deploy ← Manage deployments ← ✏️ ← New version');
}
