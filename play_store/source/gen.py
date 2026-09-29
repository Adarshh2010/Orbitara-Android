"""
Orbitara — Play Store launch campaign.

One design system, eight frames. Every UI pixel comes from a capture of the real app
(app/src/test/.../storeshots). This file only frames, crops and types.
"""
import math, random, os, json
from PIL import Image

ROOT = os.path.dirname(os.path.abspath(__file__))
SCR = os.path.dirname(ROOT)
SHOTS = os.path.join(SCR, "shots")
CROPS = os.path.join(ROOT, "crops"); os.makedirs(CROPS, exist_ok=True)
HTML = os.path.join(ROOT, "html"); os.makedirs(HTML, exist_ok=True)
FONTS = os.path.join(SCR, "fonts")

W, H = 1440, 2560
CAP_W = 1236            # capture width in px (412dp @ 3x)

# ── Brand tokens (from app theme/Color.kt) ─────────────────────────────────────────────
T = dict(
    parchment="#F8F5EE", ink="#1C1917", umber="#57534E", bronze="#9A7B38",
    obsidian="#09090D", candle="#F5EFE6", slate="#9E9EA8", gold="#C8A96E",
    rose="#C06868", sage="#5E8E78",
)

MARK = """<svg viewBox="0 0 108 108" xmlns="http://www.w3.org/2000/svg" fill="none" stroke="{c}" stroke-width="3.37">
<g transform="rotate(-26 54 54)"><ellipse cx="54" cy="54" rx="36.72" ry="11.41" stroke-linecap="round"/></g>
<circle cx="54" cy="54" r="25.43"/></svg>"""
WORD_PATH = open(os.path.join(ROOT, "wordmark_path.txt")).read()
WORDMARK = """<svg viewBox="18 38 244 38" xmlns="http://www.w3.org/2000/svg"><path fill="{c}" d="%s"/></svg>""" % WORD_PATH


def crop(name, box, out):
    im = Image.open(os.path.join(SHOTS, name)).convert("RGB")
    im.crop(box).save(os.path.join(CROPS, out))
    return os.path.join(CROPS, out)


def content_bottom(name, bg_tol=10, x_step=6):
    """Last row that differs from the screen background (for component-only captures)."""
    im = Image.open(os.path.join(SHOTS, name)).convert("RGB")
    px = im.load(); w, h = im.size
    bg = px[w // 2, h - 5]
    for y in range(h - 1, 0, -1):
        for x in range(0, w, x_step):
            p = px[x, y]
            if max(abs(p[i] - bg[i]) for i in range(3)) > bg_tol:
                return y
    return h


# ── Continuous orbit panorama: one line system shared by all eight frames ──────────────
def orbit_svg(k, color, opacity):
    x0 = k * W
    return f"""<svg class="orbit" viewBox="{x0} 0 {W} {H}" preserveAspectRatio="none">
      <g fill="none" stroke="{color}" stroke-opacity="{opacity}">
        <ellipse cx="5760" cy="2060" rx="6300" ry="930" transform="rotate(-2.2 5760 2060)" stroke-width="2.4"/>
        <ellipse cx="5760" cy="2420" rx="5400" ry="1480" transform="rotate(3.1 5760 2420)" stroke-width="1.4" stroke-opacity="{opacity*0.7}"/>
      </g></svg>"""


def stars(seed, n=90, avoid=None):
    rnd = random.Random(seed); out = []
    for _ in range(n):
        x, y = rnd.uniform(0, W), rnd.uniform(0, H)
        if y < 820 and 90 < x < W - 90:
            continue          # keep the type area clean
        r = rnd.choice([0.8, 1.0, 1.2, 1.4, 1.8, 2.2])
        o = rnd.uniform(0.12, 0.55)
        out.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r}" fill="#F5EFE6" fill-opacity="{o:.2f}"/>')
    return f'<svg class="stars" viewBox="0 0 {W} {H}">{"".join(out)}</svg>'


GRAIN = ("data:image/svg+xml;utf8," +
         "<svg xmlns='http://www.w3.org/2000/svg' width='400' height='400'>"
         "<filter id='n'><feTurbulence type='fractalNoise' baseFrequency='.9' numOctaves='3' stitchTiles='stitch'/>"
         "<feColorMatrix values='0 0 0 0 0.5  0 0 0 0 0.45  0 0 0 0 0.4  0 0 0 .55 0'/></filter>"
         "<rect width='100%' height='100%' filter='url(%23n)'/></svg>")

STATUS_ICONS = """<svg viewBox="0 0 120 30" class="sicons"><g fill="{c}">
 <rect x="2" y="18" width="5" height="8" rx="1.2"/><rect x="10" y="13" width="5" height="13" rx="1.2"/>
 <rect x="18" y="8" width="5" height="18" rx="1.2"/><rect x="26" y="3" width="5" height="23" rx="1.2"/>
 <path d="M52 25 l-12.5 -13.5 a18 18 0 0 1 25 0 z"/>
 <rect x="76" y="7" width="34" height="17" rx="4.5" fill="none" stroke="{c}" stroke-width="2.2"/>
 <rect x="79.5" y="10.5" width="22" height="10" rx="2"/><rect x="111.5" y="12" width="3" height="7" rx="1.2"/>
</g></svg>"""


def phone(src, crop_y=0, x=230, y=900, width=980, dark=False, time="9:30", tilt=0, cls="", z=2):
    """Android device (no brand, generic Pixel-class proportions) with a real capture inside."""
    bezel = 20
    sw = width - 2 * bezel
    scale = sw / CAP_W
    sh = int(sw * 915 / 412)
    status_h = int(34 * 3 * scale)       # 34dp status bar
    bg = T["obsidian"] if dark else T["parchment"]
    fg = T["candle"] if dark else T["ink"]
    img_top = status_h - int(crop_y * scale)
    return f"""
    <div class="phone {cls}" style="left:{x}px;top:{y}px;width:{width}px;height:{sh + 2*bezel}px;z-index:{z};transform:rotate({tilt}deg)">
      <div class="screen" style="background:{bg}">
        <img src="file://{src}" style="top:{img_top}px;width:{sw}px">
        <div class="status" style="height:{status_h}px;background:{bg};color:{fg}">
          <span class="time">{time}</span><span class="cam"></span>{STATUS_ICONS.format(c=fg)}
        </div>
      </div>
    </div>"""


def slab(src, x, y, width, radius=44, shadow="dark", z=3, border=None):
    b = f"border:1.5px solid {border};" if border else ""
    return f'<img class="slab {shadow}" src="file://{src}" style="left:{x}px;top:{y}px;width:{width}px;border-radius:{radius}px;z-index:{z};{b}">'


def text_block(eyebrow, headline, sub, theme, top=170, align="center", mark=False, width=1180, num=None, lockup=False, hsize=None):
    c = dict(
        light=(T["bronze"], T["ink"], T["umber"]),
        dark=(T["gold"], T["candle"], "#A9A6AE"),
    )[theme]
    m = f'<div class="mark">{MARK.format(c=c[0])}</div>' if mark else ""
    left = (W - width) // 2 if align == "center" else 130
    sub_html = f'<p class="sub" style="color:{c[2]}">{sub}</p>' if sub else ""
    return f"""<div class="copy" style="top:{top}px;left:{left}px;width:{width}px;text-align:{align}">
      {m}{f'<div class="lockup">{WORDMARK.format(c=c[1])}</div>' if lockup else ''}<div class="eyebrow" style="color:{c[0]};{'display:none' if lockup else ''}">{f'<span class="num">{num}</span><span class="rule"></span>' if num else ''}<span>{eyebrow}</span></div>
      <h1 class="headline" style="color:{c[1]};{f'font-size:{hsize}px' if hsize else ''}">{headline}</h1>{sub_html}</div>"""


CSS = f"""
@font-face {{ font-family: Cormorant; src: url(file://{FONTS}/Cormorant.ttf); font-weight: 300 700; }}
@font-face {{ font-family: Cormorant; src: url(file://{FONTS}/Cormorant-Italic.ttf); font-style: italic; font-weight: 300 700; }}
@font-face {{ font-family: DMSans; src: url(file://{FONTS}/DMSans.ttf); font-weight: 100 1000; }}
* {{ margin:0; padding:0; box-sizing:border-box; }}
html, body {{ width:{W}px; height:{H}px; overflow:hidden; }}
.frame {{ position:relative; width:{W}px; height:{H}px; overflow:hidden; }}
.bg, .orbit, .stars, .grain {{ position:absolute; inset:0; width:{W}px; height:{H}px; }}
.grain {{ background-image:url("{GRAIN}"); background-size:400px; mix-blend-mode:multiply; opacity:.10; }}
.grain.dark {{ mix-blend-mode:screen; opacity:.05; }}
.copy {{ position:absolute; z-index:10; }}
.mark {{ width:92px; height:92px; margin:0 auto 34px; }}
.mark svg {{ width:100%; height:100%; }}
.lockup {{ width:330px; margin:0 auto 64px; }}
.lockup svg {{ width:100%; display:block; }}
.eyebrow {{ font-family:DMSans; font-weight:500; font-size:27px; letter-spacing:.36em; text-transform:uppercase; margin-bottom:38px; display:flex; align-items:center; justify-content:center; }}
.eyebrow .num {{ font-family:Cormorant; font-style:italic; font-weight:500; font-size:44px; letter-spacing:.02em; text-transform:none; line-height:1; margin-top:-6px; }}
.eyebrow .rule {{ display:inline-block; width:64px; height:1.5px; background:currentColor; opacity:.55; margin:0 26px 0 24px; }}
.label {{ position:absolute; z-index:10; font-family:DMSans; font-weight:500; font-size:24px; letter-spacing:.32em; text-transform:uppercase; }}
.label i {{ display:block; font-family:Cormorant; font-style:italic; font-weight:500; font-size:40px; letter-spacing:0; text-transform:none; margin-top:10px; }}
.headline {{ font-family:Cormorant; font-weight:500; font-size:140px; line-height:1.0; letter-spacing:-.012em; }}
.headline em {{ font-style:italic; font-weight:400; }}
.sub {{ font-family:DMSans; font-weight:400; font-size:40px; line-height:1.42; margin:40px auto 0; max-width:1040px; letter-spacing:-.003em; }}
.phone {{ position:absolute; border-radius:132px; padding:20px;
  background:linear-gradient(150deg,#34343a 0%,#101013 18%,#060608 60%,#222228 100%);
  box-shadow: inset 0 0 0 2px rgba(255,255,255,.07), inset 0 0 0 5px rgba(0,0,0,.6); }}
.phone.onlight {{ filter: drop-shadow(0 70px 90px rgba(80,60,25,.28)) drop-shadow(0 20px 30px rgba(60,45,20,.18)); }}
.phone.ondark {{ filter: drop-shadow(0 60px 120px rgba(0,0,0,.7)); background:linear-gradient(150deg,#55555e 0%,#1a1a1f 16%,#0a0a0d 55%,#3a3a42 100%);
  box-shadow: inset 0 0 0 2px rgba(255,255,255,.16), inset 0 0 0 5px rgba(0,0,0,.6), 0 0 0 1.5px rgba(200,169,110,.18), 0 0 120px rgba(120,100,200,.10); }}
.screen {{ position:relative; width:100%; height:100%; border-radius:112px; overflow:hidden; }}
.screen img {{ position:absolute; left:0; display:block; }}
.status {{ position:absolute; top:0; left:0; right:0; z-index:3; display:flex; align-items:center; justify-content:space-between; padding:6px 64px 0 76px; }}
.status .time {{ font-family:DMSans; font-weight:500; font-size:31px; letter-spacing:.01em; }}
.status .cam {{ position:absolute; left:50%; top:24px; width:34px; height:34px; margin-left:-17px; border-radius:50%; background:#050507; box-shadow: inset 0 0 0 3px #1b1b20; }}
.sicons {{ width:106px; height:27px; }}
.slab {{ position:absolute; display:block; }}
.slab.dark {{ box-shadow: 0 50px 100px -20px rgba(0,0,0,.7), 0 0 0 1px rgba(255,255,255,.06); }}
.slab.light {{ box-shadow: 0 50px 90px -24px rgba(80,60,25,.35), 0 12px 24px -8px rgba(80,60,25,.18); }}
.glow {{ position:absolute; border-radius:50%; filter:blur(10px); }}
.caption {{ position:absolute; z-index:10; font-family:DMSans; font-size:30px; letter-spacing:.02em; }}
.chips {{ position:absolute; z-index:10; display:flex; flex-direction:column; gap:22px; }}
.chip {{ font-family:DMSans; font-size:33px; line-height:1.25; display:flex; gap:22px; align-items:baseline; }}
.chip b {{ font-family:Cormorant; font-weight:600; font-size:46px; letter-spacing:.01em; min-width:170px; }}
"""


def page(k, body, theme):
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CSS}</style></head>
<body><div class="frame {theme}">{body}</div></body></html>"""


def bg_light(tone="#F3EEE3", hi="#FCFAF5", glow=None):
    g = f'radial-gradient(1100px 900px at 50% 1650px, {glow}, transparent 70%),' if glow else ""
    return f'<div class="bg" style="background:{g} radial-gradient(1400px 1100px at 50% 420px, {hi}, transparent 72%), {tone}"></div>'


def bg_dark(tone="#07070B", glow="#1A1830", at="50% 1600px", size="1300px 1300px"):
    return f'<div class="bg" style="background: radial-gradient({size} at {at}, {glow}, transparent 70%), {tone}"></div>'


frames = {}

# ── 01 HERO ─────────────────────────────────────────────────────────────────────────────
home = os.path.join(SHOTS, "c_home_light_tall.png")
frames["01_Orbitara_PlayStore_Hero"] = ("light", bg_light(glow="rgba(200,169,110,.20)") + orbit_svg(0, T["bronze"], .30)
    + text_block("Orbitara", "Your sky,<br><em>read closely.</em>",
                 "Daily readings, your birth chart and a quiet place to breathe.", "light", top=140, mark=True, lockup=True, hsize=164)
    + phone(home, crop_y=240, x=230, y=960, cls="onlight")
    + '<div class="grain"></div>')

# ── 02 NATAL ────────────────────────────────────────────────────────────────────────────
natal = os.path.join(SHOTS, "c_natal_dark.png")
frames["02_Orbitara_Natal"] = ("dark", bg_dark(glow="#231d33", at="50% 1500px", size="1200px 1100px") + stars(2) + orbit_svg(1, T["gold"], .34)
    + '<div class="glow" style="left:220px;top:1080px;width:1000px;height:1000px;background:radial-gradient(closest-side, rgba(200,169,110,.16), transparent)"></div>'
    + text_block("Your birth chart", "The exact sky<br>you were <em>born under.</em>",
                 "Every planet, house and aspect, set for your minute and place of birth.", "dark", top=180, num="II")
    + phone(natal, crop_y=0, x=230, y=900, dark=True, cls="ondark")
    + '<div class="grain dark"></div>')

# ── 03 HOROSCOPE ────────────────────────────────────────────────────────────────────────
sheet = os.path.join(SHOTS, "c_home_sheet_dark.png")
guide = crop("c_home_sheet_light.png", (74, 4893, 1162, 5271), "guide_card.png")
frames["03_Orbitara_Horoscope"] = ("light", bg_light(tone="#F2ECDF", glow="rgba(200,169,110,.20)") + orbit_svg(2, T["bronze"], .28)
    + text_block("Today", "Read your day<br><em>before you live it.</em>",
                 "Highlights for love, work and money. Like the evening your wallet needs a pause.", "light", top=180, num="III")
    + phone(sheet, crop_y=2500, x=120, y=900, dark=True, cls="onlight", width=900)
    + slab(guide, 700, 2240, 680, radius=34, shadow="light", border="rgba(154,123,56,.35)")
    + '<div class="grain"></div>')

# ── 04 COMPATIBILITY ────────────────────────────────────────────────────────────────────
compat = crop("c_compat_dark.png", (0, 0, CAP_W, 1200), "compat_card.png")
frames["04_Orbitara_Compatibility"] = ("dark", bg_dark(tone="#0C080C", glow="#3a1d27", at="50% 1600px", size="1400px 1200px") + stars(4, n=60) + orbit_svg(3, "#D9A0A0", .26)
    + '<div class="glow" style="left:120px;top:1000px;width:1200px;height:1300px;background:radial-gradient(closest-side, rgba(192,104,104,.20), transparent)"></div>'
    + text_block("Connections", "See where<br><em>two skies meet.</em>",
                 "Their chart beside yours: where it flows, where it pulls, and why.", "dark", top=180, num="IV")
    + slab(compat, 150, 1000, 1140, radius=60, shadow="dark", border="rgba(192,104,104,.30)")
    + f'<div class="caption" style="left:0;right:0;top:2300px;text-align:center;color:#D9A0A0;letter-spacing:.32em;font-size:24px;font-weight:500;text-transform:uppercase">Elements &nbsp;·&nbsp; Modalities &nbsp;·&nbsp; Four bond facets</div>'
    + '<div class="grain dark"></div>')

# ── 05 TAROT ────────────────────────────────────────────────────────────────────────────
tarot = crop("c_tarot_daily_tall.png", (0, 200, CAP_W, 3560), "tarot.png")
frames["05_Orbitara_Tarot"] = ("dark", bg_dark(tone="#060509", glow="#241a3d", at="50% 1500px", size="1300px 1400px") + stars(5, n=120) + orbit_svg(4, T["gold"], .30)
    + '<div class="glow" style="left:170px;top:820px;width:1100px;height:1300px;background:radial-gradient(closest-side, rgba(126,96,200,.30), transparent)"></div>'
    + text_block("Tarot", "Pull a card.<br><em>Sit with it.</em>",
                 "A full 78-card deck, with a reading written for every card.", "dark", top=170, num="V")
    + slab(tarot, 290, 860, 860, radius=60, shadow="dark", border="rgba(200,169,110,.24)")
    + '<div class="grain dark"></div>')

# ── 06 WELLNESS ─────────────────────────────────────────────────────────────────────────
sound = os.path.join(SHOTS, "c_sound_528.png")
orba = os.path.join(SHOTS, "c_orba.png")
frames["06_Orbitara_Wellness"] = ("light", bg_light(tone="#ECEEE6", hi="#F8F9F4", glow="rgba(94,142,120,.22)") + orbit_svg(5, T["sage"], .32)
    + text_block("Orbitara Wellness", "Room to breathe,<br><em>built in.</em>",
                 "Sound baths for sleepless nights and crampy evenings. Orba for a racing mind.", "light", top=170, num="VI")
    + f'<div class="label" style="left:110px;top:1090px;color:{T["sage"]}">Orba<i style="color:{T["ink"]}">Set a worry down</i></div>'
    + f'<div class="label" style="left:790px;top:880px;color:{T["sage"]}">Sound Sanctuary<i style="color:{T["ink"]}">528 Hz, for heavy days</i></div>'
    + phone(orba, crop_y=0, x=50, y=1240, dark=True, cls="onlight", width=700, z=2)
    + phone(sound, crop_y=0, x=720, y=1030, dark=True, cls="onlight", width=680, z=1)
    + '<div class="grain"></div>')

# ── 07 ASK ──────────────────────────────────────────────────────────────────────────────
ask = os.path.join(SHOTS, "c_ask_dark.png")
frames["07_Orbitara_Ask"] = ("dark", bg_dark(tone="#07070B", glow="#1d2233", at="50% 1650px") + stars(7, n=70) + orbit_svg(6, T["gold"], .30)
    + text_block("Ask", "Ask what's really<br><em>on your mind.</em>",
                 "Answers read against your own chart, not just your sun sign.", "dark", top=180, num="VII")
    + phone(ask, crop_y=0, x=230, y=900, dark=True, cls="ondark")
    + '<div class="grain dark"></div>')

# ── 08 GO DEEPER ────────────────────────────────────────────────────────────────────────
studio = os.path.join(SHOTS, "c_chart_studio_light.png")
explore = os.path.join(SHOTS, "c_explore_light.png")
frames["08_Orbitara_DeepDive"] = ("light", bg_light(glow="rgba(200,169,110,.22)") + orbit_svg(7, T["bronze"], .30)
    + text_block("Go deeper", "There's always<br><em>more sky.</em>",
                 "Print your chart as a gallery poster. Open your 2027 year ahead.", "light", top=150, mark=True, num="VIII")
    + phone(explore, crop_y=1482, x=40, y=1200, cls="onlight", width=780, z=1)
    + phone(studio, crop_y=0, x=580, y=1000, cls="onlight", width=840, z=2)
    + '<div class="grain"></div>')

order = []
for k, (name, (theme, body)) in enumerate(frames.items()):
    p = os.path.join(HTML, name + ".html")
    open(p, "w").write(page(k, body, theme))
    order.append(p)
json.dump(order, open(os.path.join(ROOT, "order.json"), "w"), indent=1)
print("\n".join(order))
