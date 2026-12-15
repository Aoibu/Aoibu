# سيرفر AOIBU — ماينكرافت جافا + بيدروك

سيرفر كامل في مكان واحد. ينصَّب بأمر واحد ومجاناً.

| الطور | الوصف |
|---|---|
| **Lobby** | لوبي بجزيرة، NPC لكل طور مع عدد اللاعبين، قائمة ألعاب، قفزة مزدوجة |
| **SkyWars** | حتى 8 لاعبين في أقفاص. صناديق تتعبّأ من جديد، وآخر واحد حي يفوز |
| **BedWars** | 4 فرق، سرير، Forge، دايموند وإيميرالد، متجر، ترقيات للفريق (Sharpness / Protection / Haste / Forge) |
| **EggWars** | 4 فرق، بيضة على أوبسيديان، مولّدات تترقى (كلك يمين على البلوك تحت المولّد)، متجر |
| **Duels / PvP** | 1v1 في ساحة، أو تحدّي لاعب معيّن بـ `/duel <اسم>` |
| **SkyPvP** | جزيرة PvP دائمة، 3 كِتات (Warrior / Archer / Tank)، سلسلة قتلات (streaks) |
| **BoxPvP** | مناجم خامات تتجدد، كوينز، متجر Villager، والحقيبة تنحفظ |
| **SMP** | عالم سيرفايفل حقيقي: homes، `tpa`، `rtp`، حماية أراضي (claims)، والحقيبة منفصلة عن الألعاب |

- **جافا:** كل الإصدارات من **1.8 إلى أحدث إصدار** (ViaVersion + ViaBackwards + ViaRewind).
- **بيدروك** (جوال، ويندوز، إكسبوكس، بلايستيشن، سويتش): عن طريق Geyser + Floodgate، وما يحتاج حساب جافا.
- كوينز وإحصائيات (قتلات، فوز، موت…) محفوظة لكل لاعب، و`/stats` يفتح قائمة.

---

## 0) ما عندك كمبيوتر؟ كل شي من الجوال (FalixNodes مجاني)

تحتاج متصفح الجوال بس. السيرفر المجاني في Falix فيه إعلانات، ويطفى إذا انتهى وقت الجلسة أو ما فيه أحد. تشغّله مرة ثانية بزر **Start**.

**1. نزّل ملف السيرفر على جوالك** (ملف واحد فيه كل الإضافات، تقريباً 70MB):
<https://github.com/Aoibu/Aoibu/releases/download/mc-pack/AOIBU-pack.zip>
لا تفك الضغط، خلّه زي ما هو.

**2. سوّ حساب** في <https://falixnodes.net>. تقدر تسجل بحساب Google أو Discord.

**3. سوّ سيرفر جديد** (Create Server) واختار **Minecraft Java**.

**4. اختار الإصدار:** من **Version Changer** (أو Software)، اختار **Paper** وبعدها الإصدار **26.1.2** بالضبط.
- لا تختار إصدار أعلى، لأن البيدروك ما يشتغل عليه.
- لا تختار "Geyser" من القائمة، لأن الملف فيه Geyser جاهز.

**5. افتح بورت للبيدروك:** روح **Network → Ports → Add Port**. سجّل رقم البورت اللي يعطيك، مثلاً `25601`.

**6. ارفع الملف:**
1. روح **Files**، وتأكد إنك في المجلد الرئيسي (اللي فيه `server.properties`).
2. اضغط **Upload** واختار `AOIBU-pack.zip`.
3. بعد ما يخلص الرفع، اضغط على الملف واختار **Unarchive** (أو Extract / Decompress).
4. لازم يطلع مجلد `plugins` فيه 6 ملفات `.jar` ومجلد `Geyser-Spigot`.

**7. حط رقم البورت:**
1. افتح الملف `plugins/Geyser-Spigot/config.yml`.
2. غيّر السطر `port: 19132` إلى رقمك، مثلاً `port: 25601`.
3. اضغط **Save**.

**8. شغّل السيرفر:** اضغط **Start**. أول تشغيل يأخذ دقيقة أو دقيقتين، وهو يبني اللوبي والعوالم.

**9. خلّ نفسك أدمن:** في **Console** اكتب:
```
op اسمك
```
لاعب بيدروك؟ حط نقطة قبل الاسم، مثل `op .Ahmad`.

**10. الدخول:**
- **جافا:** عنوان السيرفر اللي يظهر في Falix، مثل `xxxx.falixsrv.me`.
- **بيدروك:** نفس العنوان (أو الـ IP)، والبورت هو الرقم من الخطوة 5.

> إذا ما قدرت تدخل من بيدروك، تأكد من رقم البورت في الخطوة 7، وأعد تشغيل السيرفر.

---

## 1) سيرفر 24/7 مجاني: Oracle Cloud (يحتاج كمبيوتر أو Cloud Shell)

Oracle يعطي سيرفر ARM مجاني دائماً (Always Free): حتى 4 أنوية و24GB رام. هذا أقوى من أغلب الاستضافات المدفوعة.

1. سوّ حساب في <https://www.oracle.com/cloud/free/>. يطلب بطاقة للتحقق فقط، وما يسحب فلوس.
2. **Compute → Instances → Create instance**:
   - **Image:** Ubuntu 22.04 أو 24.04
   - **Shape:** `VM.Standard.A1.Flex` (Ampere)، وخلّه 4 OCPU و24GB (أو 2 و12GB)
   - نزّل مفتاح الـ SSH (Save private key)
   - إذا طلع خطأ *Out of capacity*، جرّب مرة ثانية بعد ساعات أو غيّر الـ Availability Domain.
3. **افتح البورتات في موقع Oracle:**
   - ادخل على **Networking → Virtual Cloud Networks →** الـ VCN حقك **→ Security Lists → Default → Add Ingress Rules**.
   - المصدر `0.0.0.0/0`، والبورتات:
     - `TCP 25565` (جافا)
     - `UDP 19132` (بيدروك)
     - `TCP 19132` (بيدروك الجديد)
     - `UDP 19133` (بيدروك الجديد)
4. ادخل على السيرفر من كمبيوترك:
   ```bash
   ssh -i المفتاح.key ubuntu@IP_السيرفر
   ```
   أو من زر **Cloud Shell** في موقع Oracle.
5. شغّل أمر التنصيب الوحيد:
   ```bash
   curl -fsSL https://raw.githubusercontent.com/Aoibu/Aoibu/claude/brave-clarke-mt7gna/minecraft/install.sh | BRANCH=claude/brave-clarke-mt7gna bash
   ```
   > بعد دمج الفرع في `main` يصير الأمر: `curl -fsSL https://raw.githubusercontent.com/Aoibu/Aoibu/main/minecraft/install.sh | bash`

   السكربت يسوي كل شي:
   - ينصّب Docker
   - يفتح البورتات داخل السيرفر
   - يحسب الرام المناسبة
   - يبني السيرفر ويشغّله

   أول تشغيل يأخذ تقريباً 5 دقايق.
6. خلّ نفسك أدمن (اكتب اسمك في جافا):
   ```bash
   sudo docker exec aoibu-mc rcon-cli op اسمك
   ```

### الدخول للسيرفر

- **جافا:** Multiplayer → Add Server → `IP_السيرفر`
- **بيدروك:** Servers → Add Server → العنوان `IP_السيرفر`، والبورت `19132`
  - أسماء لاعبين البيدروك تبدأ بنقطة، مثل `.Ahmad`. فأمر الأدمن لهم: `rcon-cli op .Ahmad`
  - **بلايستيشن / إكسبوكس / سويتش** ما تسمح بإضافة سيرفر. الحل المجاني: تطبيق **BedrockTogether** على الجوال، أو تغيير الـ DNS إلى **BedrockConnect**.

### دومين مجاني (اختياري)

بدل الـ IP، خذ اسم مجاني من <https://www.duckdns.org>، ووجّهه للـ IP.
بعدها حط الاسم في ملف `~/aoibu-mc/src/minecraft/.env` في سطر `SERVER_ADDRESS=` عشان يطلع في السكوربورد.

---

## 2) بديل: من جهازك في البيت + playit.gg (بدون فتح بورتات)

يحتاج جهاز Linux أو Windows مع WSL، ويشتغل بس والجهاز شغّال.

1. شغّل نفس أمر التنصيب فوق.
2. سوّ حساب مجاني في <https://playit.gg>، واختار **Docker**، وانسخ الـ Secret Key.
3. حطه في `~/aoibu-mc/src/minecraft/.env`:
   ```
   PLAYIT_SECRET=المفتاح
   ```
4. شغّل:
   ```bash
   cd ~/aoibu-mc/src/minecraft && sudo docker compose --profile playit up -d
   ```
5. في موقع playit سوّ نفقين (tunnels):
   - **Minecraft Java** على `127.0.0.1:25565`
   - **Minecraft Bedrock** (UDP) على `127.0.0.1:19132`

   playit يعطيك عناوين جاهزة للاعبين.
   > بيدروك عن طريق playit يشتغل بطريقة RakNet العادية، وهذي مدعومة.

---

## الأوامر

### للاعبين

| الأمر | الوظيفة |
|---|---|
| `/play <طور>` أو `/games` | الدخول لطور (أو كلك يمين على البوصلة في اللوبي) |
| `/skywars` `/bedwars` `/eggwars` `/duels` | دخول سريع |
| `/skypvp` `/boxpvp` `/smp` | الأطوار الدائمة |
| `/lobby` (`/hub`, `/l`) | الرجوع للوبي |
| `/duel <لاعب>` و `/duel accept` | تحدّي 1v1 |
| `/stats [لاعب]` و `/coins` | الإحصائيات والفلوس |
| `/kit` | كِتات SkyPvP (في منطقة السبون) |
| `/shop` | متجر BoxPvP |
| `/spawn` | سبون الطور اللي أنت فيه |
| `/sethome` `/home` `/delhome` | البيوت في SMP (3 كحد أقصى) |
| `/tpa <لاعب>` `/tpaccept` `/tpdeny` | الانتقال للاعب في SMP |
| `/rtp` | مكان عشوائي في SMP |
| `/claim` `/unclaim` `/trust <لاعب>` `/untrust <لاعب>` | حماية الأرض (الـ chunk اللي واقف فيه، 16 كحد أقصى) |
| `/register <باسورد> <باسورد>` (`/reg`) | تسجيل حساب أول مرة (يشتغل لما `online-mode=false`) |
| `/login <باسورد>` (`/log`) | تسجيل الدخول (نفس الـ IP خلال 30 دقيقة يدخل تلقائياً) |
| `/changepassword <القديم> <الجديد>` | تغيير الباسورد |
| `/parkour` | باركور اللوبي (حول البرج في النافورة) |
| `/fly` | الطيران في اللوبي (للرانكات اللي عندها fly) |

### للأدمن

| الأمر | الوظيفة |
|---|---|
| `/aoibu forcestart` | يبدأ اللعبة اللي أنت فيها فوراً |
| `/aoibu games` | الألعاب الشغالة الحين |
| `/aoibu givecoins <لاعب> <عدد>` | يعطي كوينز |
| `/aoibu setsmpspawn` | يحفظ مكانك كسبون للـ SMP |
| `/aoibu reload` | يعيد تحميل `config.yml` (والرانكات) |
| `/rank list` | قائمة الرانكات |
| `/rank set <لاعب> <رانك> [أيام]` | يعطي رانك (للأبد، أو لعدد أيام) |
| `/rank remove <لاعب>` | يشيل الرانك |
| `/rank info <لاعب>` | رانك اللاعب ومدته |
| `/aoibu unregister <لاعب>` | يحذف حساب لاعب (لو نسي الباسورد) |

**الرانكات:** owner, admin, mod, helper, builder, media, titan, legend, elite, hero, vip.
كل رانك له لون وحركة (wave, shine, pulse, flash, rainbow, static) تظهر في الشات والتاب وفوق الراس.
تقدر تعدّلها أو تضيف رانكات جديدة من قسم `ranks:` في `config.yml` ثم `/aoibu reload`.
أول مرة: من الكونسول اكتب `rank set <اسمك> owner`.

**الخرائط:** كل لعبة تختار ستايل عشوائي: Meadow, Sakura, Desert, Frost, Inferno, Starfall.

الإعدادات (كوينز القتل والفوز، العدّاد، أقل عدد لاعبين، إعدادات SMP…) موجودة في:
`~/aoibu-mc/src/minecraft/data/plugins/AoibuCore/config.yml`

---

## الإدارة

```bash
cd ~/aoibu-mc/src/minecraft
sudo docker compose logs -f              # السجل (Ctrl+C للخروج)
sudo docker exec aoibu-mc rcon-cli       # كونسول السيرفر
sudo docker compose restart              # إعادة تشغيل
sudo docker compose down                 # إيقاف
```

- **تحديث:** شغّل أمر التنصيب نفسه مرة ثانية. العوالم والإحصائيات تبقى، لأنها كلها في مجلد `data/`.
- **نسخة احتياطية:**
  ```bash
  sudo tar czf ~/backup-$(date +%F).tgz -C ~/aoibu-mc/src/minecraft data
  ```
- **الرام:** `MC_MEMORY` في ملف `.env`، وبعدها `sudo docker compose up -d`.

### لانشرات الكراك (TLauncher وغيره)

الافتراضي `MC_ONLINE_MODE=TRUE`، يعني بس اللي عندهم حساب جافا أصلي يدخلون من جافا. وهذا أأمن، لأن ما أحد يقدر يدخل باسمك.
إذا تبي تسمح للكراك، حط `MC_ONLINE_MODE=FALSE` في `.env`، وبعدها شغّل `sudo docker compose up -d`.
> لاعبين البيدروك يدخلون في الحالتين.

### إصدار السيرفر

- السيرفر على **Paper 26.1.2**، لأنه أحدث إصدار يشتغل عليه Geyser (البيدروك) حالياً.
- لاعبين جافا من الإصدارات الأحدث يدخلون عادي عن طريق ViaVersion.
- إذا دعم Geyser إصداراً أحدث، غيّر `VERSION` في `docker-compose.yml`، وبعدها شغّل `sudo docker compose up -d --build`.

---

## للمطورين

- الإضافة (plugin) موجودة في `plugin/` (Java 21، Gradle).
- تُبنى تلقائياً داخل Docker، فما تحتاج تنصّب شي.
- البناء يدوياً:
  ```bash
  cd plugin && ./gradlew jar
  ```
  والناتج في `plugin/build/libs/AoibuCore.jar`.
- ملفات المشروع:
  - `pack/`: يبني `AOIBU-pack.zip` للاستضافات. GitHub Actions ينشره تلقائياً في Release باسم `mc-pack`.
  - `Dockerfile`: يبني الإضافة، وبعدها يحطها مع إعدادات Geyser فوق صورة `itzg/minecraft-server`.
  - `docker-compose.yml`: يحدد الإصدار والإضافات (ViaVersion و Geyser و Floodgate) والبورتات.
