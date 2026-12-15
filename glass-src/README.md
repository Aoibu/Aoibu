# Liquid Glass UI لموقع اويبو

هذا المجلد يبني ملفي `assets/lg/liquid-glass.js` و `assets/lg/liquid-glass.css` اللي يستخدمهم الموقع.

- المكونات في `src/components/liquid-glass/` منسوخة **حرفياً** من مكتبة
  [bilalgursen/liquid-glass](https://github.com/bilalgursen/liquid-glass) (رخصة MIT — الملف `LICENSE` معها).
  **لا تعدّل أي ملف داخلها** — شكل الزجاج كله بأرقامها الدقيقة.
- `src/main.tsx` جسر صغير يضع المكونات داخل صفحات الموقع العادية عبر `window.LG`.
- النسخ مثبتة على نفس إصدارات المكتبة: React 19.2.8، UI SDK 0.1.0-beta.13، Tailwind 4.3.3، Vite 8.2.1.

## إعادة البناء (فقط إذا حدّثت المكتبة أو الجسر)

```sh
cd glass-src
npm install
npm run build      # يكتب ../assets/lg/
```

لتحديث المكتبة: انسخ مجلد `src/components/liquid-glass/` من المستودع الأصلي كما هو، وحدّث الإصدارات في `package.json` لتطابق `package.json` الخاص بالمكتبة، ثم ابنِ.

## كيف تستخدمها الصفحات

كل صفحة ترسم عناصر عادية أولاً (تعمل حتى لو ما تحمّل الزجاج)، ثم:

```js
Aoibu.glass((LG) => {
  LG.button(host, { label: "شاهد الآن", href: "watch.html?id=1223", material: "tinted", className: "bg-[#2f6bff] text-white", size: "lg" });
  LG.tabs(host, { ariaLabel: "الأقسام", value: "episodes", options: [...], onChange: (v) => {} });
});
```

المتاح: `button`, `tabs`, `group`, `action`, `badge`, `toggle`, `checkbox`, `select`, `input`, `card` (محتوى الصفحة على بطاقة زجاج), `counter` (أرقام تدور), `slide` (اسحب للتأكيد), `toast`, `confirm`.
أي كلاس Tailwind تمرره من الصفحات لازم يكون مكتوباً في `@source inline(...)` داخل `src/styles.css` ثم تعيد البناء.
