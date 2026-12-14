# سيرفر أويبو — سيرفر فيديو خاص ومجاني

سيرفر لكم وحدكم: بدون إعلانات، ولا تكدر أي جهة تحذف منه ملف أو تحط عليه إعلان. يشتغل مع **المشغّل الخاص** بالموقع.

| | المجاني من Oracle Cloud (Always Free) |
|---|---|
| المساحة | **200 جيجا** (تقريباً 150 جيجا للحلقات ≈ 500 حلقة بحجم 300 ميغا) |
| المشاهدة | **10 تيرا بالشهر** (≈ 33 ألف مشاهدة حلقة كاملة) |
| السعر | مجاني دائماً — يحتاج بطاقة Visa/Mastercard للتحقق فقط بدون خصم |

> الإعداد كله من الموبايل وياخذ تقريباً 20 دقيقة مرة وحدة.

---

## 1) نطاق مجاني من dynv6
1. افتح **dynv6.com** ← **Sign Up** ← إيميل + كلمة سر ← فعّل الحساب من رسالة الإيميل.
2. **Create new Zone** ← اكتب اسم مثل `aoibu-video` واختر **dynv6.net** ← **Create Zone**.
3. النطاق يصير `aoibu-video.dynv6.net` — نرجعله بالخطوة 5 نحط عنوان السيرفر.

> بديل إذا dynv6 ما اشتغل: **desec.io** (مجاني، نطاق ينتهي بـ `dedyn.io`).

## 2) حساب Oracle Cloud
1. افتح **oracle.com/cloud/free** ← **Start for free**.
2. املأ المعلومات، وبالبطاقة يحجزون مبلغ بسيط للتحقق ويرجعونه.
3. **Home Region**: اختر الأقرب لكم (مثل **Saudi Arabia West (Jeddah)** أو **UAE East (Dubai)** أو **Germany Central (Frankfurt)**). ⚠️ ما يتغير بعدين.
4. (يُنصح) بعد ما يتفعّل الحساب: **Upgrade to Pay As You Go**. ما يخصم شي طالما تبقى على الموارد المجانية، ويمنع أوراكل من إيقاف السيرفر إذا شافته «خامل».

## 3) إنشاء السيرفر
**Menu ← Compute ← Instances ← Create instance**
1. **Name**: `aoibu-video`
2. **Image and shape ← Edit**:
   - Image: **Canonical Ubuntu 24.04**
   - Shape: **Ampere ← VM.Standard.A1.Flex** ← **4 OCPU و 24 GB** (مجاني).
     إذا طلع *Out of capacity*: جرّب 2 OCPU أو أعد المحاولة بوقت ثاني.
3. **Networking**: خلّيها افتراضية (Create new VCN + public subnet + **Assign a public IPv4 address**).
4. **Add SSH keys**: اضغط **Save private key** واحتفظ بالملف (للطوارئ فقط).
5. **Boot volume**: فعّل **Specify a custom boot volume size** واكتب **200**.
6. **Show advanced options ← Management ← Initialization script ← Paste cloud-init script**:
   - افتح ملف [`setup.sh`](setup.sh) من جيتهاب ← زر النسخ (Copy raw file).
   - الصقه بالخانة، وعدّل **أول 3 سطور فقط**:
     - `DOMAIN` = النطاق من الخطوة 1 (مثل `aoibu-video.dynv6.net`)
     - `PASSWORD` = كلمة سر صفحة الرفع (12 حرف على الأقل، إنجليزي وأرقام)
     - `SITE` = خليه `aoibu.github.io`
7. اضغط **Create**.

## 4) فتح المنفذين 80 و443
1. افتح السيرفر ← تحت **Primary VNIC** اضغط على الـ **Subnet** ← **Security Lists** ← **Default Security List**.
2. **Add Ingress Rules**:
   - Source CIDR: `0.0.0.0/0`
   - IP Protocol: **TCP**
   - Destination Port Range: `80,443`
3. **Add Ingress Rules**.

## 5) ربط النطاق بالسيرفر
1. انسخ **Public IP address** من صفحة السيرفر.
2. ارجع لـ dynv6.com ← افتح النطاق ← الصقه بخانة **IPv4 Address** ← احفظ.
3. انتظر 5–10 دقائق (السيرفر يثبّت كلشي وحده ويطلّع شهادة HTTPS).

## 6) رفع الحلقات (من الموبايل)
1. افتح: `https://aoibu-video.dynv6.net/files`
2. ادخل: المستخدم `admin` + كلمة السر اللي كتبتها.
3. سوّي مجلد مثل `episodes` وارفع الحلقة (زر ⬆️ بالأعلى). اسم الملف بالإنجليزي بدون مسافات، مثل `1224.mp4`.
4. رابط الحلقة يصير:
   `https://aoibu-video.dynv6.net/episodes/1224.mp4`
5. بلوحة النشر حطه بخانة **«رابط مباشر — سيرفر أويبو»** ← نشر. ✅

السيرفر يطلع أول سيرفر بصفحة الحلقة باسم **«سيرفر أويبو — بدون إعلانات»**، و Drive و Mega يبقون كاحتياط.

---

## نصائح
- **صيغة الملف**: MP4 بترميز **H.264** + صوت AAC. (H.265/HEVC ما يشتغل على كل المتصفحات.)
- **الحجم**: 720p تقريباً 150–250 ميغا للحلقة، و1080p تقريباً 300–500 ميغا.
- **الحماية**: السيرفر ما يسمح لمواقع ثانية تشغّل فيديوهاتكم داخلها (يسمح فقط لـ `aoibu.github.io`)، وما يعرض قائمة الملفات لأحد.
- **احتياط**: خلّوا رابط Drive أو Mega مع كل حلقة — إذا صار شي بالسيرفر، المشغّل يحوّل المشاهد للسيرفر الثاني تلقائياً.

## إذا ما اشتغل
- `https://…/files` ما يفتح بعد 15 دقيقة: تأكد من الخطوة 4 (المنفذين) والخطوة 5 (العنوان بموقع النطاق).
- سجل التثبيت داخل السيرفر: `/var/log/aoibu-setup.log`
- الملفات داخل السيرفر بالمسار `/srv/videos`.
