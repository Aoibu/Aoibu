# خادم مسابقة التصويت — خطوة بخطوة (من الموبايل)

صفحة المسابقة: `Vote.html`. أصوات الناس تُحفظ في **Google Sheet خاص بيك** عن طريق
**Google Apps Script** (مجاني، بحسابك Google العادي — نفس طريقة التعليقات والتقييم).

- **الجزء الأول** لازم (5 دقائق): بدونه التصويت ما يشتغل.
- **الجزء الثاني** حتى يكون **صوت واحد لكل شخص فعلاً** (5 دقائق): المصوّت يسجّل دخول بحساب Google.
  بدونه يصير صوت واحد لكل جهاز فقط، وأي واحد يقدر يصوّت مرة ثانية من نافذة خاصة.

> 💡 على الموبايل افتح الروابط بـ Chrome وفعّل **«إصدار سطح المكتب / Desktop site»** من قائمة ⋮،
> لأن محرر Apps Script ما يشتغل زين بالشكل العادي.

---

## الجزء الأول: تشغيل الخادم

1. افتح **sheets.new** ← ينفتح جدول جديد. سمّه مثلاً **تصويت أويبو**.
2. من فوق: **Extensions (الإضافات) ← Apps Script**.
3. امسح الكود الموجود كله، والصق محتوى الملف
   [`server/vote/Code.gs`](https://github.com/Aoibu/Aoibu/blob/main/server/vote/Code.gs) كاملاً
   (افتح الرابط ← زر النسخ 📋 فوق يمين الملف).
4. اضغط 💾 **Save**.
5. من القائمة اللي جنب زر ▶ اختر الدالة **setup** ثم ▶ **Run**:
   - يطلب صلاحيات ← **Review permissions** ← اختر حسابك
   - تطلع «Google hasn't verified this app» ← **Advanced** ← **Go to … (unsafe)** ← **Allow**
     (طبيعي — لأنك أنت صاحب السكربت).
   - لازم يطلع بالأسفل: `جاهز ✅`. وبالجدول تنضاف ورقتين: **الأصوات** و **النتائج**.
6. فوق يمين: **Deploy ← New deployment** ← ⚙️ ← **Web app**:
   - **Execute as: Me**
   - **Who has access: Anyone**
   - **Deploy** ← انسخ **Web app URL** (ينتهي بـ `/exec`).
7. افتح **لوحة النشر** (`admin.html`) ← قسم **البانر** ← خانة **رابط خادم التصويت** ← الصق الرابط ← **حفظ**.

خلال دقيقة صفحة المسابقة تشتغل. ✅

## الجزء الثاني: صوت واحد لكل شخص (تسجيل دخول Google)

1. افتح **console.cloud.google.com** بنفس الحساب ← فوق: **Select a project ← New project** ← الاسم `Aoibu Vote` ← **Create**.
2. من البحث فوق اكتب **Google Auth Platform** وافتحه ← **Get started**:
   - App name: `Aoibu` ← User support email: إيميلك ← **Next**
   - Audience: **External** ← **Next**
   - Contact email: إيميلك ← **Next** ← وافق ← **Create**
3. من القائمة: **Clients ← Create client**:
   - Application type: **Web application**
   - **Authorized JavaScript origins ← Add URI**: `https://aoibu.github.io`
   - **Create** ← انسخ **Client ID** (ينتهي بـ `.apps.googleusercontent.com`).
4. من القائمة: **Audience ← Publish app ← Confirm** (حتى يقدر أي شخص يسجّل، مو بس أنت).
   ما يحتاج مراجعة من Google لأننا نطلب أبسط صلاحية فقط.
5. ارجع لمحرر **Apps Script**، وبأول الملف حط الرقم:
   ```js
   CLIENT_ID: '1234-abcd.apps.googleusercontent.com',
   ```
   ← 💾 Save.
6. **Deploy ← Manage deployments** ← ✏️ ← **Version: New version** ← **Deploy**.
   (الرابط يبقى نفسه — ما تحتاج تغيّر شي بلوحة النشر.)

هسه كل مصوّت يسجّل دخول بحسابه Google مرة وحدة، والخادم يرفض أي صوت ثاني لنفس الحساب
**أو** لنفس الجهاز. ما نحفظ الإيميل — بس رقم مشفّر للحساب.

---

## أسئلة

**أشوف النتائج قبل الإعلان؟** بالجدول نفسه، ورقة **النتائج** (تتحدث وحدها). الموقع ما يعرضها لأي أحد قبل الوقت.

**أغيّر وقت النهاية / الإعلان؟** بأول `Code.gs`: `END_AT` (وبنفس الوقت `endAt` في `data/vote.json` للعدّاد)،
ثم **Deploy ← Manage deployments ← ✏️ ← New version ← Deploy**. التوقيت `+03:00` = بغداد.

**أحذف صوت مشبوه؟** احذف صفّه من ورقة **الأصوات** (لا تعدّل الأعمدة نفسها).

**شخص يگول «المتصفح منع نافذة Google»؟** يفتح الصفحة بـ Safari أو Chrome بدل متصفح تيليجرام/انستغرام الداخلي.

**صور النشر؟** موجودة في `promo/out/`، وتنعاد بالأمر:
`node scripts/render-promo.js http://127.0.0.1:8000/ promo/out` (بعد `python3 -m http.server 8000` من جذر الموقع).
