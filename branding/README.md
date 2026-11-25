# هوية لمّة · Lamma branding

الأيقونات والبانرات هنا وُلّدت بالذكاء الاصطناعي عبر Higgsfield (نموذج GPT Image 2.6) يوم 2026-11-25، بنصوص كتبناها نحن (في الأسفل). راجع شروط Higgsfield وOpenAI قبل أي استخدام تجاري.

| الملف | ما هو | أين يُستخدم |
|---|---|---|
| `icon.jpg` | شعار لمّة: نجمة ثمانية ذهبية بداخلها هلال | أيقونة التطبيق (`res/drawable-xhdpi/lamma_icon.webp`) |
| `banner.jpg` | النجمة مع كلمة «لمّة» فوق أفق ليلي | بانر التطبيق على Android TV (`lamma_banner.webp`)، ورأس صفحة GitHub |
| `game-domino.jpg` | حجرا دومينو على لباد بترولي | مربع «دومينو» في الشاشة الرئيسية (`lamma_game_domino.webp`) |
| `game-mheibes.jpg` | قبضتان وفوقهما محبس ذهبي في ليلة رمضان | مربع «محيبس» (`lamma_game_mheibes.webp`) |
| `game-wheel.jpg` | دولاب ملوّن يدور | مربع «دولاب القرار» (`lamma_game_wheel.webp`) |
| `game-charades.jpg` | شخصية تمثّل بيديها وفمها مغلق بسحّاب | مربع «بدون كلام» (`lamma_game_charades.webp`) |
| `game-proverbs.jpg` | كتاب مفتوح آخر سطره ثلاث نقاط، واستكان چاي وريشة | مربع «كمّل المثل» (`lamma_game_proverbs.webp`) |

الصور هنا بدقة 1920×1080 (والأيقونة 1024×1024). نسخ التطبيق 640×360 بصيغة WebP، وهي مقاس بانر Android TV (320×180dp). الأصول الكاملة (PNG بدقة 2688×1520) في `branding/source/` على جهاز يوسف وغير مرفوعة إلى Git لحجمها.

## الألوان

| اللون | القيمة | الاستخدام |
|---|---|---|
| ذهبي | `#E9B949` | النجمة، التمييز، الفريق الذهبي |
| بترولي | `#0F3B3A` | اللباد، خلفية الألعاب |
| كحلي ليلي | `#101A44` | سماء الليل، خلفية الشعار |
| عاجي | `#F6EFDC` | الأحجار، النصوص على الداكن |
| فيروزي | `#48C6D9` | الفريق الأزرق، الطرف الثاني |
| طيني | `#C8694A` | الدولاب، صخر البتراء |

الخط: IBM Plex Sans Arabic.

## ملاحظات على هذه النسخة

- النجمة واحدة في كل الصور: مربّعان ذهبيان متراكبان بداخلهما هلال. البانرات الأربعة وُلّدت أولًا بنجوم مختلفة الشكل، ثم عُدّلت مرة ثانية بإعطاء النموذج البانر نفسه مع الشعار كصورتين مرجعيتين وطلب تبديل النجمة فقط. النسخ الأولى محفوظة في `branding/source/` والمعدّلة في `branding/source/v2/`.
- بانرات الألعاب بلا كتابة عمدًا: اسم اللعبة يظهره اللانشر عند التركيز، فتصلح للعربية والإنجليزية معًا.
- بانرا «بدون كلام» و«كمّل المثل» وُلّدا لاحقًا والشعار مرجع من البداية، فطلعت النجمة موحّدة بلا تعديل ثانٍ. أصلاهما في `branding/source/v3/`.
- الكلفة الكلية: 22 رصيدًا (5 صور ثم 4 تعديلات ثم بانران، 2 لكل واحدة).

## النصوص المستخدمة للتوليد

كلها بالنموذج `gpt_image_2_6`، الجودة `high`، الدقة `2k`.

**الشعار (1:1)**
> Professional app icon, full-bleed square, flat modern vector style like a premium streaming-app logo. Background: deep night indigo (#101A44) blending to petrol teal (#0F3B3A) with a very soft radial glow in the centre. Emblem, centred and large: a bold eight-pointed star made of two overlapping rounded squares rotated 45 degrees, in warm gold (#E9B949) with a slightly lighter gold highlight on the upper facets. In the middle of the star, a small simple crescent moon cut out as negative space showing the dark background. Crisp geometric edges, generous padding, subtle soft drop shadow under the star. No text, no letters, no numbers, no border, no mockup, no watermark.

**بانر لمّة (16:9)**
> Android TV app banner, 16:9, full-bleed, flat modern vector style like a premium streaming-app tile. Background: deep night indigo (#101A44) blending to petrol teal (#0F3B3A), with a faint stylised silhouette of a low Middle Eastern skyline (domes, a minaret, palm trees) along the bottom edge in a slightly lighter tone, and a few tiny stars. Centre-left: a bold eight-pointed star made of two overlapping rounded squares rotated 45 degrees, warm gold (#E9B949), with a small crescent moon cut out of its centre as negative space. To the right of the star, the Arabic word "لمّة" written large in a clean modern bold Arabic sans-serif typeface, ivory white (#F6EFDC), correctly shaped right-to-left with the shadda mark above the meem. Nothing else written. Crisp edges, balanced composition, no border, no mockup, no watermark.

**دومينو (16:9)**
> Android TV game banner, 16:9, full-bleed, flat modern vector illustration in the style of a premium app-store game tile. Background: rich petrol teal felt (#0F3B3A) with a soft lighter radial glow in the centre and a thin dark walnut wood rim at the very bottom. Centre: two large ivory (#F6EFDC) domino tiles with rounded corners and bold black pips, one lying horizontally showing six and five, the other standing behind it at a slight angle showing double three, with soft shadows beneath. A thin warm gold (#E9B949) line accent under the tiles, and a small gold eight-pointed star in the top right corner as a brand mark. Clean geometric shapes, strong contrast, readable from far away. No text, no letters, no numbers apart from the pips, no border, no mockup, no watermark.

**محيبس (16:9)**
> Android TV game banner, 16:9, full-bleed, flat modern vector illustration in the style of a premium app-store game tile. Background: deep night indigo (#141C40) with a soft plum glow in the centre, a thin crescent moon and a few tiny stars in the upper left, suggesting a Ramadan night. Centre: two stylised closed fists side by side, drawn as simple bold geometric shapes in warm ivory (#F6EFDC) with minimal line details, knuckles facing the viewer. Floating between and slightly above them, a gleaming gold ring (#E9B949) with a small turquoise gem, with a soft golden glow, as if it could be hidden in either hand. A small gold eight-pointed star in the top right corner as a brand mark. Clean shapes, strong contrast, readable from far away. No text, no letters, no numbers, no border, no mockup, no watermark.

**دولاب القرار (16:9)**
> Android TV game banner, 16:9, full-bleed, flat modern vector illustration in the style of a premium app-store game tile. Background: deep warm plum (#3A2130) blending to terracotta at the lower edge, with a soft radial glow in the centre. Centre: a large prize wheel seen straight on, divided into eight equal segments coloured alternately warm gold (#E9B949), petrol teal (#1F6F6B), ivory (#F6EFDC) and terracotta (#C8694A), with a dark walnut rim, small gold studs round the rim, a gold hub in the middle, and a white triangular pointer at the top. The segments are plain with no writing. Slight motion arcs at the sides suggest it is spinning. A small gold eight-pointed star in the top right corner as a brand mark. Clean geometric shapes, strong contrast, readable from far away. No text, no letters, no numbers, no border, no mockup, no watermark.

**توحيد النجمة (تعديل، بصورتين مرجعيتين: البانر ثم الشعار)**
> Edit the first image (the wide banner …). Keep everything exactly as it is: … Change only the small gold star in the top right corner: replace it with a small copy of the emblem from the second image, the gold eight-pointed star made of two overlapping rounded squares (one upright, one rotated 45 degrees) with a crescent moon cut out of its centre. Same place and about the same size as the star it replaces, without the dark square background of the second image. No other changes, no text, no border, no watermark.

**بدون كلام (16:9، والشعار صورة مرجعية)**
> Android TV game banner, 16:9, full-bleed, flat modern vector illustration in the style of a premium app-store game tile. Background: deep aubergine purple (#2B1B3D) blending to night indigo (#101A44) at the edges, with a soft warm spotlight glow in the centre like a small stage. Centre: a simple friendly character drawn as bold geometric shapes in warm ivory (#F6EFDC), seen from the waist up, miming with both hands raised and fingers spread in an expressive charades gesture; the mouth is covered by a small gold (#E9B949) zipper, showing that speaking is not allowed. Beside the head, an empty speech bubble in petrol teal (#1F6F6B) crossed by a single diagonal gold line. In the top right corner, as a small brand mark, a small copy of the emblem from the reference image: the gold eight-pointed star made of two overlapping rounded squares with a crescent moon cut out of its centre, without the dark square background of the reference. Clean shapes, strong contrast, readable from far away. No text, no letters, no numbers, no border, no mockup, no watermark.

**كمّل المثل (16:9، والشعار صورة مرجعية)**
> Android TV game banner, 16:9, full-bleed, flat modern vector illustration in the style of a premium app-store game tile. Background: deep olive green (#22382B) blending to petrol teal (#0F3B3A), with a soft lighter radial glow in the centre. Centre: an open old book with ivory (#F6EFDC) pages drawn as bold simple shapes, its lines of writing shown only as plain thin horizontal strokes; the last line on the right page ends in three large gold (#E9B949) dots, an ellipsis waiting to be completed. Next to the book stands a small traditional Iraqi tea glass (istikan) on a saucer, with amber tea and a thin curl of steam. A gold feather quill rests diagonally across the corner of the book. In the top right corner, as a small brand mark, a small copy of the emblem from the reference image: the gold eight-pointed star made of two overlapping rounded squares with a crescent moon cut out of its centre, without the dark square background of the reference. Clean shapes, strong contrast, readable from far away. No text, no letters, no numbers, no border, no mockup, no watermark.
