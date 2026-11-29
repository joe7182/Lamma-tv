"""Writes the UAE edition of the how-to reel: 3D shots and words for the opening and the ending, around the how-to
reel's own middle. Styles come from the how-to reel, so the joins do not show."""
import re

H = 'C:/dev/lamma-tv/marketing/reel-howto/'
R = 'C:/dev/lamma-tv/marketing/reel-uae/'  # this folder
film = open(H + 'compositions/film.html', encoding='utf-8').read()
STYLE = film[film.index('<style>') + len('<style>'):film.index('</style>')]

OFF = 8.55          # root time of the how-to reel's own 0
MID_END = 51.65     # root time the middle ends (how-to 43.10)
END = 58.0
SHOTS = 9.9         # the three 3D shots run to here; then the stage
OE = 16.85          # the opening ends; cut to the middle on "امسح"
T = dict(A=0.0, B=1.0, C=3.06, D=5.02, E=6.48, F=9.9, G=11.58, H=13.99, I=15.28)

# ---------- the middle: the how-to film without its own opening and ending ----------
m = film
for i in ('h1', 'h2', 'h3', 'h4', 'h5', 'u1', 'u2', 'u3', 'h20', 'p-note'):
    m, n = re.subn(r'\n    <div id="%s" [^\n]*' % i, '', m)
    assert n == 1, i
for i in ('phones', 'p-free', 'p-uae', 'p-cta'):
    m, n = re.subn(r'\n    <div id="%s" .*?\n    </div>' % i, '', m, flags=re.S)
    assert n == 1, i
a, b = m.index('    // 1. Hook'), m.index('    // 3. ')
m = m[:a] + '    // (The opening is the UAE reel\'s own; this film starts where the phone scans the code.)\n' + m[b:]
a, b = m.index('    // 7. '), m.index('    window.__timelines["film"]')
m = m[:a] + m[b:]
assert m.count('<img id="s-home" ') == 1 and m.count('<div class="f-ads" id="s-ads">') == 1
m = m.replace('<img id="s-home" ', '<img id="s-home" style="opacity: 1" ').replace(
    '<div class="f-ads" id="s-ads">', '<div class="f-ads" id="s-ads" style="opacity: 0">')
open(R + 'compositions/film.html', 'w', encoding='utf-8', newline='\n').write(m)

EXTRA = '''
    /* Over the 3D shots this page is see-through; the stage brings its own ground. */
    #root { background: none; }
    .o-ground { position: absolute; inset: 0; background:
      radial-gradient(900px 700px at 80% 12%, rgba(22, 79, 76, 0.85) 0%, rgba(22, 79, 76, 0) 70%),
      radial-gradient(700px 600px at 10% 78%, rgba(233, 185, 73, 0.1) 0%, rgba(233, 185, 73, 0) 70%),
      linear-gradient(to bottom, #101a44 0%, #0b1233 100%); }
    .o-scrim { position: absolute; left: 0; right: 0; top: 0; height: 900px;
      background: linear-gradient(to bottom, rgba(6, 12, 34, 0.88) 0%, rgba(6, 12, 34, 0.7) 60%, rgba(6, 12, 34, 0) 100%); }
    .f-head { text-shadow: 0 6px 30px rgba(0, 0, 0, 0.6); }
    .o-under { position: absolute; left: 80px; right: 80px; top: 592px; height: 190px; display: flex;
      align-items: flex-start; justify-content: center; }
    .o-cal { width: 150px; border-radius: 22px; overflow: hidden; background: #f6efdc;
      box-shadow: 0 22px 50px rgba(0, 0, 0, 0.55), 0 0 0 3px rgba(233, 185, 73, 0.7); text-align: center; }
    .o-cal b { display: block; background: #ef3340; color: #fff; font-size: 30px; font-weight: 700; padding: 2px 0 10px; }
    .o-cal span { display: block; color: #1c1404; font-size: 84px; font-weight: 700; line-height: 1.15; padding-bottom: 6px; }
    .o-row { display: flex; align-items: center; justify-content: center; gap: 34px; direction: rtl; }
    .o-dl { display: flex; align-items: center; gap: 18px; padding: 14px 50px 24px; border-radius: 999px;
      background: #e9b949; color: #1c1404; font-size: 58px; font-weight: 700; white-space: nowrap;
      box-shadow: 0 18px 50px rgba(233, 185, 73, 0.45); }
    .o-dl svg { width: 56px; height: 56px; flex: none; }
    .o-say { font-size: 50px; font-weight: 700; line-height: 1.4; color: #f6efdc; text-align: center;
      text-shadow: 0 4px 20px rgba(0, 0, 0, 0.7); }
    .o-say .gold { color: #e9b949; }
    .o-end { position: absolute; left: 80px; right: 80px; top: 896px; text-align: center; font-size: 86px;
      font-weight: 700; line-height: 1.24; text-shadow: 0 6px 30px rgba(0, 0, 0, 0.65); }
    .o-endcta { position: absolute; left: 80px; right: 80px; top: 1140px; text-align: center; }
    .o-endcta .f-cta { font-size: 60px; padding: 14px 56px 26px; }
    .o-endnote { position: absolute; left: 80px; right: 80px; top: 1380px; text-align: center; font-size: 42px;
      font-weight: 500; color: #f6efdc; text-shadow: 0 4px 18px rgba(0, 0, 0, 0.7); }
'''
FLAG = '<div class="f-flag in" id="oflag"><i class="r"></i><i class="g"></i><i class="w"></i><i class="k"></i></div>'
ARROW = '<svg viewBox="0 0 24 24" fill="none" stroke="#1c1404" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11" /><path d="M7 10.5l5 5 5-5" /><path d="M5 19.5h14" /></svg>'
CAL = '<div class="o-cal" id="{i}"><b>ديسمبر</b><span>٢</span></div>'


def head(id_, start, end, html):
    return '    <div id="%s" class="clip f-head" data-start="%s" data-duration="%s" data-track-index="1"><span class="in" id="%si">%s</span></div>' % (
        id_, start, round(end - start, 3), id_, html)


def page(cid, body, script):
    return '''<template>
  <style>{style}{extra}  </style>
  <div id="root" data-composition-id="{cid}" data-width="1080" data-height="1920">
{body}
  </div>
  <script>
    const tl = gsap.timeline({{ paused: true }});
    const OUT = 0.14;
    function head(id, start, end, first) {{
      if (first) tl.set(id, {{ opacity: 1, y: 0, scale: 1 }}, 0);
      else tl.fromTo(id, {{ opacity: 0, y: 50, scale: 0.92 }}, {{ opacity: 1, y: 0, scale: 1, duration: 0.3, ease: "back.out(1.6)" }}, start);
      if (end !== null) tl.to(id, {{ opacity: 0, y: -18, duration: 0.1, ease: "power2.in" }}, end - OUT);
    }}
    function pop(id, start, end) {{
      tl.fromTo(id, {{ opacity: 0, y: 36, scale: 0.86 }}, {{ opacity: 1, y: 0, scale: 1, duration: 0.34, ease: "back.out(1.8)" }}, start);
      if (end !== null) tl.to(id, {{ opacity: 0, y: 16, duration: 0.1, ease: "power2.in" }}, end - OUT);
    }}
{script}
    window.__timelines["{cid}"] = tl;
  </script>
</template>
'''.format(style=STYLE, extra=EXTRA, cid=cid, body=body, script=script)


# ---------- opening ----------
SD = round(OE - SHOTS, 3)
tiles = ''.join('<div class="f-tile" id="ot%d" style="background: %s">%s</div>' % (
    i + 1, c, '<b>إعلان</b>' if i in (0, 3, 5, 7, 10) else '') for i, c in enumerate(
    ['#e08a6a', '#e3c14f', '#6fa8d6', '#f0a35e', '#c95a5a', '#d98c7a', '#d6506e', '#e9a07d', '#c7613f', '#77b3dd', '#f2b46b', '#7fc28f']))
bubs = '\n'.join('      <div class="f-bub" id="ob%d" style="left: %dpx"><div class="f-ph"><i style="background: %s"></i></div></div>' % (
    i + 1, 6 + 195 * i, c) for i, c in enumerate(['#6fa8d6', '#d6506e', '#e3c14f', '#7fc28f', '#f0a35e']))
body = '\n'.join([
    '    <div id="oscrim" class="clip o-scrim" data-start="0" data-duration="%s" data-track-index="0" data-layout-ignore></div>' % SHOTS,
    head('oh1', T['A'], T['B'], 'أهل<br /><span class="gold">الإمارات</span>'),
    head('oh2', T['B'], T['C'], 'بمناسبة<br /><span class="gold">عيد الاتحاد</span>'),
    head('oh3', T['C'], T['D'], 'خبّيتلكم هدية<br /><span class="gold">داخل لمّة</span>'),
    head('oh4', T['D'], T['E'], 'حمّلوها<br /><span class="gold">اليوم</span>'),
    head('oh5', T['E'], T['F'], 'والهدية تنفتح<br /><span class="gold">يوم ٢ ديسمبر</span>'),
    '    <div id="ouf" class="clip o-under" data-start="0" data-duration="%s" data-track-index="2">%s</div>' % (T['C'], FLAG),
    '    <div id="oud" class="clip o-under" data-start="%s" data-duration="%s" data-track-index="2"><span class="o-dl in" id="odl">%sحمّلوها اليوم</span></div>' % (
        T['D'], round(T['E'] - T['D'], 3), ARROW),
    '    <div id="ouc" class="clip o-under" data-start="%s" data-duration="%s" data-track-index="2"><div class="o-row in" id="ocalrow">%s</div></div>' % (
        T['E'], round(T['F'] - T['E'], 3), CAL.format(i='ocal')),
    '',
    '    <!-- From here the stage: the TV on its shelf, as in the rest of the reel -->',
    '    <div id="oground" class="clip o-ground" data-start="%s" data-duration="%s" data-track-index="0" data-layout-ignore></div>' % (SHOTS, SD),
    '    <div id="ostars" class="clip f-stars" data-start="%s" data-duration="%s" data-track-index="0" data-layout-ignore></div>' % (SHOTS, SD),
    head('oh6', T['F'], T['G'], 'أداة بنيتها<br />بـ <span class="gold" dir="ltr">Claude</span>'),
    head('oh7', T['G'], T['H'], 'مجانية<br /><span class="gold">ومفتوحة المصدر</span>'),
    head('oh8', T['H'], T['I'], 'تهكّر بيها<br /><span class="gold">تلفزيونك</span>'),
    head('oh9', T['I'], OE, 'وتلعب<br /><span class="gold">من موبايلك</span>'),
    '''    <div id="otv" class="clip f-tv" data-start="{s}" data-duration="{d}" data-track-index="3" data-layout-allow-overflow>
      <div class="f-tvbody" id="otvbody">
        <div class="f-screen">
          <img id="ohome" src="assets/screens/home-iq.jpg" alt="" />
          <div class="f-logo" id="ologo"><img id="oicon" src="assets/screens/icon.jpg" alt="" /><span>لمّة <span class="gold" dir="ltr">TV</span></span></div>
          <div class="f-code" id="ocode" style="opacity: 1">
            <span class="f-cname">Claude Code</span>
            <div class="f-bar" id="ocb1" style="width: 62%; background: #e9b949"></div>
            <div class="f-bar" id="ocb2" style="width: 84%; background: #7fb6ff"></div>
            <div class="f-bar" id="ocb3" style="width: 46%; background: #6fd39a"></div>
            <div class="f-bar" id="ocb4" style="width: 73%; background: #7fb6ff"></div>
            <div class="f-bar" id="ocb5" style="width: 55%; background: #d97757"></div>
          </div>
          <div class="f-ads" id="oads" style="opacity: 0">
            <div class="f-adbar" id="oadbar">إعلان</div>
            <div class="f-tiles">{tiles}</div>
          </div>
          <div class="f-flash" id="oflash"></div>
        </div>
      </div>
    </div>
    <div id="oleg" class="clip f-leg" data-start="{s}" data-duration="{d}" data-track-index="4"></div>
    <div id="oshelf" class="clip f-shelf" data-start="{s}" data-duration="{d}" data-track-index="4"></div>
    <div id="opfree" class="clip f-prop" data-start="{G}" data-duration="{gd}" data-track-index="5">
      <div class="f-row" id="opfreei"><span class="f-chip on" id="oc1">مجانية</span><span class="f-chip" id="oc2">مفتوحة المصدر</span></div>
    </div>
    <div id="ophones" class="clip f-phones" data-start="{I}" data-duration="{idur}" data-track-index="5" data-layout-allow-overflow>
{bubs}
    </div>'''.format(s=SHOTS, d=SD, tiles=tiles, G=T['G'], gd=round(T['H'] - T['G'], 3), I=T['I'],
                     idur=round(OE - T['I'], 3), bubs=bubs)])
script = '''
    const T = {T};
    // Over the skyline: "People of the UAE ... on Eid Al Etihad", with the flag drawn true.
    head("#oh1i", T.A, T.B, true);
    head("#oh2i", T.B, T.C);
    tl.fromTo("#oflag", {{ opacity: 0, scale: 0.5, rotation: -6 }}, {{ opacity: 1, scale: 1, rotation: 0, duration: 0.5, ease: "back.out(1.9)" }}, 0.08);
    tl.to("#oflag", {{ skewY: -3, duration: 0.45, ease: "sine.inOut", yoyo: true, repeat: 3 }}, 0.9);
    tl.to("#oflag", {{ opacity: 0, y: -16, duration: 0.1 }}, T.C - OUT);
    // Over the gift going into the TV: "I hid a gift for you inside Lamma. Download it today."
    head("#oh3i", T.C, T.D);
    head("#oh4i", T.D, T.E);
    pop("#odl", T.D + 0.06, T.E);
    tl.to("#odl", {{ scale: 1.07, duration: 0.2, ease: "sine.inOut", yoyo: true, repeat: 1 }}, 5.8);
    // Over the gift waiting: "and it opens by itself on 2 December."
    head("#oh5i", T.E, T.F);
    pop("#ocalrow", T.E + 0.06, T.F);
    tl.to("#ocal", {{ scale: 1.14, rotation: -4, duration: 0.22, ease: "sine.inOut", yoyo: true, repeat: 1 }}, 8.36);

    // The stage. "A tool I built with Claude": the code writes itself.
    tl.fromTo("#otvbody", {{ scale: 0.93, opacity: 0 }}, {{ scale: 1, opacity: 1, duration: 0.4, ease: "power3.out" }}, T.F);
    head("#oh6i", T.F, T.G);
    tl.fromTo(["#ocb1", "#ocb2", "#ocb3", "#ocb4", "#ocb5"], {{ scaleX: 0 }}, {{ scaleX: 1, duration: 0.28, ease: "power2.out", stagger: 0.2 }}, T.F + 0.15);
    // "Free and open source": the mark.
    head("#oh7i", T.G, T.H);
    tl.set("#ocode", {{ opacity: 0 }}, T.G);
    tl.set("#ologo", {{ opacity: 1 }}, T.G);
    tl.fromTo("#oflash", {{ opacity: 0.7 }}, {{ opacity: 0, duration: 0.35, immediateRender: false }}, T.G);
    tl.fromTo("#oicon", {{ scale: 0.5, rotation: -20 }}, {{ scale: 1, rotation: 0, duration: 0.55, ease: "back.out(1.8)" }}, T.G);
    tl.fromTo(["#oc1", "#oc2"], {{ opacity: 0, y: 24, scale: 0.88 }}, {{ opacity: 1, y: 0, scale: 1, duration: 0.26, ease: "back.out(1.8)", stagger: 0.12 }}, T.G + 0.1);
    tl.to("#opfreei", {{ opacity: 0, duration: 0.1 }}, T.H - OUT);
    // "Hack your TV": the adverts go dark. "And play from your phone": the phones go in, and Lamma comes on.
    head("#oh8i", T.H, T.I);
    tl.set("#ologo", {{ opacity: 0 }}, T.H);
    tl.set("#oads", {{ opacity: 1 }}, T.H);
    ["#ot1", "#ot4", "#ot8", "#ot11", "#ot6", "#oadbar", "#ot2", "#ot5", "#ot9", "#ot3", "#ot7", "#ot10", "#ot12"].forEach(function (t, i) {{
      tl.to(t, {{ opacity: 0, scale: 0.9, duration: 0.12, ease: "power2.in" }}, T.H + 0.22 + i * 0.07);
    }});
    head("#oh9i", T.I, null);
    ["#ob1", "#ob2", "#ob3", "#ob4", "#ob5"].forEach(function (b, i) {{
      tl.fromTo(b, {{ opacity: 0, y: 50 }}, {{ opacity: 1, y: 0, duration: 0.26, ease: "back.out(1.6)" }}, T.I + i * 0.05);
      tl.to(b, {{ x: (2 - i) * 195, y: -560, scale: 0.12, opacity: 0, duration: 0.42, ease: "power3.in" }}, 15.85 + i * 0.06);
    }});
    tl.set("#oads", {{ opacity: 0 }}, 16.42);
    tl.set("#ohome", {{ opacity: 1 }}, 16.42);
    tl.fromTo("#oflash", {{ opacity: 0.9 }}, {{ opacity: 0, duration: 0.4, immediateRender: false }}, 16.42);
'''.format(T='{' + ', '.join('%s: %s' % kv for kv in T.items()) + '}')
open(R + 'compositions/opening.html', 'w', encoding='utf-8', newline='\n').write(page('opening', body, script))

# ---------- ending: local 0 is root 51.65 ----------
ED = round(END - MID_END, 3)
E2 = 1.82
e_body = '\n'.join([
    '    <div id="escrim" class="clip o-scrim" data-start="0" data-duration="%s" data-track-index="0" data-layout-ignore></div>' % E2,
    head('eh1', 0, E2, 'حمّلوها<br /><span class="gold">قبل ٢ ديسمبر</span>'),
    '    <div id="euc" class="clip o-under" data-start="0" data-duration="%s" data-track-index="2"><div class="o-row in" id="erow">%s<span class="o-dl">%sحمّلوها اليوم</span></div></div>' % (
        E2, CAL.format(i='ecal'), ARROW),
    '    <div id="eh2" class="clip o-end" data-start="%s" data-duration="%s" data-track-index="1"><span class="in" id="eh2i">اكتبوا <span class="gold">«لمّة»</span><br />بالتعليقات</span></div>' % (E2, round(ED - E2, 3)),
    '    <div id="ecta" class="clip o-endcta" data-start="3.45" data-duration="%s" data-track-index="2"><span class="f-cta in" id="ectai">وأدزّلكم الخطوات</span></div>' % round(ED - 3.45, 3),
])
e_script = '''
    tl.fromTo("#eh1i", { opacity: 0, y: 50, scale: 0.92 }, { opacity: 1, y: 0, scale: 1, duration: 0.3, ease: "back.out(1.6)" }, 0.06);
    tl.to("#eh1i", { opacity: 0, y: -18, duration: 0.1, ease: "power2.in" }, %(e2)s - OUT);
    pop("#erow", 0.14, %(e2)s);
    tl.fromTo("#eh2i", { opacity: 0, y: 60, scale: 0.9 }, { opacity: 1, y: 0, scale: 1, duration: 0.42, ease: "back.out(1.6)" }, %(e2)s + 0.05);
    tl.fromTo("#ectai", { opacity: 0, scale: 0.5 }, { opacity: 1, scale: 1, duration: 0.42, ease: "back.out(2)" }, 3.5);
    tl.to("#ectai", { scale: 1.06, duration: 0.26, ease: "sine.inOut", yoyo: true, repeat: 1 }, 4.5);
''' % {'e2': E2}
open(R + 'compositions/ending.html', 'w', encoding='utf-8', newline='\n').write(page('ending', e_body, e_script))

# ---------- root ----------
idx = open(H + 'index.html', encoding='utf-8').read()
idx = re.sub(r'<!-- Lamma TV "how to" reel.*?-->', '''<!-- Lamma TV reel, UAE edition, 9:16, 58 s, no music. Yousif's voice throughout.
         0 - 9.9      three 3D shots (Kling) with the words to the people of the UAE over them
         9.9 - 16.85  the stage: built with Claude, free, hack your TV and play from your phone
         16.85 - 51.65 the how-to reel's middle, shifted by %s s
         51.65 - 58   the ending: download before 2 December, write "لمّة" in the comments -->''' % OFF, idx, flags=re.S)
assert idx.count('data-duration="53.2" data-width') == 1
idx = idx.replace('data-duration="53.2" data-width', 'data-duration="%s" data-width' % END)
for src in ('film', 'over'):
    old = 'data-composition-src="compositions/%s.html"\n        data-start="0" data-duration="53.2"' % src
    assert idx.count(old) == 1, src
    idx = idx.replace(old, 'data-composition-src="compositions/%s.html"\n        data-start="%s" data-duration="%s"' % (
        src, OFF, round(MID_END - OFF, 3)))
for vid, s in (('v-dom', 14.1), ('v-cha', 16.82), ('v-tea', 21.9)):
    idx, n = re.subn(r'(id="%s"[^>]*?data-start=")%s"' % (vid, s), r'\g<1>%s"' % round(s + OFF, 3), idx, flags=re.S)
    assert n == 1, vid
idx, n = re.subn(r'<audio id="voice"[^>]*></audio>', '''<audio id="voice" class="clip" src="assets/voice-uae.mp3" data-start="0" data-duration="56.74"
        data-track-index="4" data-volume="1"></audio>''', idx, flags=re.S)
assert n == 1
new = '''
      <!-- the opening's and the ending's 3D shots -->
      <video id="v-u1" class="clip" src="assets/u1-skyline.mp4" muted playsinline
        data-start="0" data-duration="{c}" data-track-index="2" style="z-index: 25"></video>
      <video id="v-u2" class="clip" src="assets/u2-gift-tv.mp4" muted playsinline
        data-start="{c}" data-duration="{d2}" data-media-start="0.4" data-track-index="2" style="z-index: 26"></video>
      <video id="v-u3" class="clip" src="assets/u3-gift.mp4" muted playsinline
        data-start="{e}" data-duration="{d3}" data-track-index="2" style="z-index: 27"></video>
      <video id="v-e1" class="clip" src="assets/u3-gift.mp4" muted playsinline
        data-start="{me}" data-duration="1.82" data-media-start="0.2" data-track-index="2" style="z-index: 25"></video>
      <video id="v-e2" class="clip" src="assets/c9-end.mp4" muted playsinline
        data-start="{e2}" data-duration="{d5}" data-media-start="0.4" data-track-index="2" style="z-index: 26"></video>

      <!-- the words over them, and the stage of the opening -->
      <div id="opening" data-composition-id="opening" data-composition-src="compositions/opening.html"
        data-start="0" data-duration="{oe}" data-track-index="6" data-track-kind="graphics"
        data-width="1080" data-height="1920" style="z-index: 30"></div>
      <div id="ending" data-composition-id="ending" data-composition-src="compositions/ending.html"
        data-start="{me}" data-duration="{ed}" data-track-index="6" data-track-kind="graphics"
        data-width="1080" data-height="1920" style="z-index: 30"></div>
    </div>
    <script>'''.format(c=T['C'], d2=round(T['E'] - T['C'], 3), e=T['E'], d3=round(SHOTS - T['E'], 3), me=MID_END,
                       e2=round(MID_END + 1.82, 3), d5=round(END - MID_END - 1.82, 3), oe=OE, ed=ED)
assert idx.count('\n    </div>\n    <script>') == 1
idx = idx.replace('\n    </div>\n    <script>', new)
open(R + 'index.html', 'w', encoding='utf-8', newline='\n').write(idx)
print('written; videos:', re.findall(r'id="(v-[a-z0-9]+)"[^>]*?data-start="([0-9.]+)" data-duration="([0-9.]+)"', idx, flags=re.S))
