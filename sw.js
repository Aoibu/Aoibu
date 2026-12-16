/* Aoibu — Service Worker
   1) يجعل الموقع يفتح بسرعة حتى دون اتصال بالإنترنت (يحفظ الصفحات والبيانات والصور التي فُتحت).
   2) يستقبل إشعارات «حلقة جديدة» ويعرضها.
   الصفحات والبيانات: من الإنترنت أولاً (لتبقى محدّثة)، وعند انقطاع الاتصال → النسخة المحفوظة.
   ملفات التصميم والصور: من المحفوظ أولاً (أسرع)، وتتحدث بالخلفية. */
const VERSION = "aoibu-v1";
const SHELL = `${VERSION}-shell`;
const PAGES = `${VERSION}-pages`;
const IMAGES = `${VERSION}-img`;
const PAGE_LIST = ["./", "index.html", "watch.html", "read.html", "me.html", "Vote.html", "404.html"];
const NET_TIMEOUT = 4000;

self.addEventListener("install", (e) => {
  e.waitUntil((async () => {
    const pages = await caches.open(PAGES);
    const shell = await caches.open(SHELL);
    // نحفظ الصفحات الأساسية + ملفات CSS/JS اللي تستخدمها (نقرأها من الصفحات نفسها حتى تبقى الإصدارات صحيحة)
    const assets = new Set(["assets/img/wordmark-light.png", "assets/img/wordmark.png", "assets/img/favicon.png", "assets/img/icon-192.png", "manifest.json"]);
    await Promise.all(PAGE_LIST.map(async (u) => {
      try {
        const res = await fetch(u, { cache: "no-cache" });
        if (!res.ok) return;
        const html = await res.clone().text();
        await pages.put(u, res);
        for (const m of html.matchAll(/(?:src|href)="(assets\/(?:css|js)\/[^"]+)"/g)) assets.add(m[1]);
      } catch (err) { /* بدون نت أثناء التثبيت */ }
    }));
    await Promise.all([...assets].map((u) => shell.add(u).catch(() => {})));
    await self.skipWaiting();
  })());
});

self.addEventListener("activate", (e) => {
  e.waitUntil((async () => {
    const keep = [SHELL, PAGES, IMAGES];
    for (const k of await caches.keys()) if (!keep.includes(k)) await caches.delete(k);
    if (self.registration.navigationPreload) await self.registration.navigationPreload.enable().catch(() => {});
    await self.clients.claim();
  })());
});

const timeout = (ms) => new Promise((_, bad) => setTimeout(() => bad(new Error("timeout")), ms));

/* من الإنترنت أولاً، وإذا تأخر/فشل → المحفوظ */
async function networkFirst(req, cacheName, preload) {
  const cache = await caches.open(cacheName);
  const net = (preload || fetch(req)).then((res) => {
    if (res && res.ok) cache.put(req, res.clone()).catch(() => {});
    return res;
  });
  try {
    return await Promise.race([net, timeout(NET_TIMEOUT)]);
  } catch (err) {
    const hit = (await cache.match(req)) || (await cache.match(req, { ignoreSearch: true }));
    if (hit) { net.catch(() => {}); return hit; }
    try {
      return await net; // لا توجد نسخة محفوظة: ننتظر الشبكة ولو كانت بطيئة
    } catch (err2) {
      if (req.mode === "navigate") {
        const home = (await cache.match("index.html")) || (await cache.match("./"));
        if (home) return home;
      }
      throw err2;
    }
  }
}

/* من المحفوظ أولاً، ونحدّث بالخلفية */
async function cacheFirst(req, cacheName, limit) {
  const cache = await caches.open(cacheName);
  const hit = await cache.match(req);
  const update = fetch(req).then(async (res) => {
    if (res && (res.ok || res.type === "opaque")) {
      await cache.put(req, res.clone());
      if (limit) trim(cache, limit);
    }
    return res;
  });
  if (hit) { update.catch(() => {}); return hit; }
  return update;
}
async function trim(cache, max) {
  const keys = await cache.keys();
  for (let i = 0; i < keys.length - max; i++) await cache.delete(keys[i]);
}

self.addEventListener("fetch", (e) => {
  const req = e.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);
  const scope = new URL(self.registration.scope);

  // خطوط Google
  if (url.hostname === "fonts.googleapis.com" || url.hostname === "fonts.gstatic.com") {
    e.respondWith(cacheFirst(req, SHELL));
    return;
  }
  if (url.origin !== scope.origin || !url.pathname.startsWith(scope.pathname)) return;
  const path = url.pathname.slice(scope.pathname.length);
  if (/^admin\.html/.test(path) || req.headers.has("range") || /\.(mp4|webm|m3u8|ts|m4s)$/i.test(path)) return;

  if (req.mode === "navigate") {
    e.respondWith(networkFirst(req, PAGES, e.preloadResponse && e.preloadResponse.then((r) => r || fetch(req))));
    return;
  }
  if (/^data\/.+\.json$/.test(path)) { e.respondWith(networkFirst(req, PAGES)); return; }
  if (/^assets\/(css|js|lg)\//.test(path) || path === "manifest.json") { e.respondWith(cacheFirst(req, SHELL)); return; }
  if (/^assets\/.+\.(webp|png|jpe?g|gif|svg|avif)$/i.test(path)) { e.respondWith(cacheFirst(req, IMAGES, 400)); return; }
});

/* ---------------- الإشعارات ----------------
   الخادم يرسل «تنبيه» فارغ (بدون محتوى)، ونحن نجلب آخر الإضافات من الموقع ونعرضها. */
self.addEventListener("push", (e) => {
  e.waitUntil((async () => {
    let item = null, more = 0;
    try {
      const res = await fetch(`data/latest.json?t=${Date.now()}`, { cache: "no-store" });
      const j = await res.json();
      const items = j.items || [];
      item = items[0];
      if (item) more = items.filter((x) => x !== item && x.date && x.date === item.date).length;
    } catch (err) { /* بدون نت */ }
    const title = item ? `${item.label} — جديد على أويبو 🔔` : "إضافة جديدة على أويبو 🔔";
    const body = item ? `${item.title}${more ? `\n+ ${more} ${more === 1 ? "إضافة أخرى" : "إضافات أخرى"} اليوم` : ""}` : "اضغط لعرض آخر الإضافات";
    await self.registration.showNotification(title, {
      body,
      icon: "assets/img/icon-192.png",
      badge: "assets/img/icon-192.png",
      image: item && item.image ? item.image : undefined,
      tag: item ? item.k : "aoibu-new",
      lang: "ar",
      dir: "rtl",
      data: { url: item ? item.url : "./" },
    });
  })());
});

self.addEventListener("notificationclick", (e) => {
  e.notification.close();
  const target = new URL((e.notification.data && e.notification.data.url) || "./", self.registration.scope).href;
  e.waitUntil((async () => {
    const wins = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
    for (const w of wins) {
      if (w.url === target && "focus" in w) return w.focus();
    }
    if (wins[0] && "navigate" in wins[0]) { await wins[0].navigate(target).catch(() => {}); return wins[0].focus(); }
    return self.clients.openWindow(target);
  })());
});
