"""Images for the weekly "Your week" email, in website/assets/email:

  sign-<name>.png  the website's star-atlas engravings (white on transparent, made for the dark
                   site) re-inked in a warm mid-tone on TRANSPARENT, so the same file reads on a
                   white page and in a mail app's dark mode
  wordmark.png     ORBITARA in Cormorant, gold on transparent, for the same reason; an image so
                   the face holds in Gmail, which does not load web fonts

Usage: python3 scripts/build_email_art.py
"""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "website/assets/sky"
OUT = ROOT / "website/assets/email"
FONT = pathlib.Path.home() / "Downloads/Orbitara iOS/StoreArt/assets/cormorantgaramond_regular.ttf"
SIGNS = ["aries", "taurus", "gemini", "cancer", "leo", "virgo",
         "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces"]
INK = (139, 117, 84)    # warm mid-tone: dark enough on white, light enough on near-black
GOLD = (154, 123, 56)
WIDTH = 720


def plate(name: str) -> Image.Image:
    art = Image.open(SRC / f"{name}.webp").convert("RGBA")
    art = art.resize((WIDTH, round(art.height * WIDTH / art.width)), Image.LANCZOS)
    alpha = art.getchannel("A").point(lambda a: int(a * 0.85))
    out = Image.new("RGBA", art.size, INK + (0,))
    out.putalpha(alpha)
    return out


def wordmark() -> Image.Image:
    font = ImageFont.truetype(str(FONT), 96)
    letters, tracking = "ORBITARA", 26
    widths = [font.getbbox(c)[2] - font.getbbox(c)[0] for c in letters]
    w = sum(widths) + tracking * (len(letters) - 1) + 8
    img = Image.new("RGBA", (w, 120), GOLD + (0,))
    d = ImageDraw.Draw(img)
    x = 4
    for c, cw in zip(letters, widths):
        d.text((x - font.getbbox(c)[0], 8), c, font=font, fill=GOLD + (255,))
        x += cw + tracking
    return img.crop(img.getbbox())


def moon(step: int, size: int = 120) -> Image.Image:
    """Moon at phase step 0..15 (0 new, 8 full), lit from the right while waxing, as seen from
    the north. Drawn per pixel from the Sun direction, so the terminator is a true curve."""
    import math
    theta = step / 16 * 2 * math.pi
    sx, sz = math.sin(theta), -math.cos(theta)
    scale = 4
    big = size * scale
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    px = img.load()
    r = big / 2 - scale * 3
    c = big / 2
    lit, dark = (214, 187, 128, 255), INK + (70,)
    for y in range(big):
        for x in range(big):
            nx, ny = (x - c) / r, (y - c) / r
            d2 = nx * nx + ny * ny
            if d2 > 1:
                continue
            nz = math.sqrt(1 - d2)
            px[x, y] = lit if nx * sx + nz * sz > 0 else dark
    ImageDraw.Draw(img).ellipse((c - r, c - r, c + r, c + r), outline=INK + (200,), width=scale * 2)
    return img.resize((size, size), Image.LANCZOS)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name in SIGNS:
        path = OUT / f"sign-{name}.png"
        plate(name).save(path, optimize=True)
        print(path.name, path.stat().st_size // 1024, "KB")
    wordmark().save(OUT / "wordmark.png", optimize=True)
    for step in range(16):
        moon(step).save(OUT / f"moon-{step:02d}.png", optimize=True)
    print("wordmark.png")


if __name__ == "__main__":
    main()
