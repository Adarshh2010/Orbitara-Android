"""Email plates for the weekly "Your week" email: the website's star-atlas engravings (white on
transparent, made for the dark site) re-inked in the app's warm brown on paper, one per sign,
as small PNGs every mail app can show. Output: website/assets/email/sign-<name>.png

Usage: python3 scripts/build_email_art.py
"""
import pathlib
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "website/assets/sky"
OUT = ROOT / "website/assets/email"
SIGNS = ["aries", "taurus", "gemini", "cancer", "leo", "virgo",
         "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces"]
PAPER = (248, 245, 238)
INK = (92, 74, 48)
WIDTH = 880


def plate(name: str) -> Image.Image:
    art = Image.open(SRC / f"{name}.webp").convert("RGBA")
    art = art.resize((WIDTH, round(art.height * WIDTH / art.width)), Image.LANCZOS)
    alpha = art.getchannel("A").point(lambda a: int(a * 0.55))
    ink = Image.new("RGB", art.size, INK)
    page = Image.new("RGB", art.size, PAPER)
    page.paste(ink, (0, 0), alpha)
    return page.quantize(colors=24, method=Image.Quantize.MEDIANCUT).convert("P")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name in SIGNS:
        path = OUT / f"sign-{name}.png"
        plate(name).save(path, optimize=True)
        print(path.name, path.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
