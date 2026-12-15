/**
 * مسابقة تصويت أفلام المحقق كونان — فريق اويبو
 * ------------------------------------------------------------
 * هذا هو "الخادم" المجاني للتصويت (Google Apps Script + Google Sheets).
 * طريقة التركيب خطوة بخطوة في: server/vote/README.md
 *
 * - صوت واحد فقط لكل حساب Google ولكل جهاز (إذا وضعت CLIENT_ID).
 * - بدون CLIENT_ID: صوت واحد لكل جهاز فقط (أضعف — يُنصح بوضعه).
 * - النتائج لا تُرسل لأي أحد قبل وقت الإعلان (END_AT) — حتى لو حاول أحد قراءتها.
 * - الفريق يقدر يشوف النتائج المباشرة في ورقة "النتائج" داخل الملف نفسه.
 */

const CONFIG = {
  // معرّف عميل Google (OAuth Client ID) — يشبه: 1234-abcd.apps.googleusercontent.com
  CLIENT_ID: '',
  // بداية التصويت ونهايته (ونهايته = وقت إعلان النتائج). التوقيت +03:00 = بغداد / مكة.
  START_AT: '2026-12-15T00:00:00+03:00',
  END_AT: '2026-12-20T20:00:00+03:00',
  // عدد الأفلام في المسابقة (1 → 29)
  MOVIES: 29,
};

const VOTES = 'الأصوات';
const RESULTS = 'النتائج';

/* ---------------------------------------------------------------- الطلبات */

function doGet(e) {
  const p = (e && e.parameter) || {};
  try {
    return json(status_(p.d || ''));
  } catch (err) {
    return json({ ok: false, error: 'server', message: String(err) });
  }
}

function doPost(e) {
  let body = {};
  try {
    body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
  } catch (err) {
    return json({ ok: false, error: 'bad' });
  }
  try {
    if (body.a === 'vote') return json(vote_(body));
    return json(status_(body.d || ''));
  } catch (err) {
    return json({ ok: false, error: 'server', message: String(err) });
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

/* ---------------------------------------------------------------- الجدول */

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
  const sh = sheet_();
  const last = sh.getLastRow();
  if (last < 2) return 0;
  const hit = sh.getRange(2, col, last - 1, 1).createTextFinder(String(value)).matchEntireCell(true).findNext();
  return hit ? hit.getRow() : 0;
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

/* ---------------------------------------------------------------- أدوات */

function validDevice_(d) {
  return /^[a-z0-9-]{16,64}$/.test(String(d || ''));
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

/** شغّل هذه الدالة مرة وحدة من المحرر (زر ▶ تشغيل) حتى يجهز الجدول وتعطي الصلاحيات. */
function setup() {
  sheet_();
  hash_('test');
  UrlFetchApp.fetch('https://oauth2.googleapis.com/tokeninfo?access_token=x', { muteHttpExceptions: true });
  Logger.log('جاهز ✅ — هسه سوّي Deploy (نشر) كـ Web app');
}
