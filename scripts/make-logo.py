#!/usr/bin/env python3
"""Draws the Hamava logo into every place that needs a file: docs/logo/*.svg, iOS, web and Android icons.

Needs Pillow and Google Chrome (which renders the SVG). Run: python3 scripts/make-logo.py
The app itself draws the same paths in design-system/.../components/LexiconLogo.kt; change both together.
"""
import json
import pathlib
import subprocess
import tempfile

from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"

# On a 100 x 100 tile: the letter H, and the parts of it above and below the wave.
H = ("M33.75 19.5a8.25 8.25 0 0 1 8.25 8.25V35.5a5.5 5.5 0 0 0 5.5 5.5H52.5a5.5 5.5 0 0 0 5.5 -5.5V27.75"
     "a8.25 8.25 0 0 1 16.5 0V72.25a8.25 8.25 0 0 1 -16.5 0V64.5a5.5 5.5 0 0 0 -5.5 -5.5H47.5a5.5 5.5 0 0 0 -5.5 5.5V72.25"
     "a8.25 8.25 0 0 1 -16.5 0V27.75a8.25 8.25 0 0 1 8.25 -8.25Z")
ABOVE = "M8 57.75H12.48C38.37 63.95 58.37 31.95 88.48 37.75H92V0H8Z"
BELOW = "M8 62.25H11.52C41.63 68.05 61.63 36.05 87.52 42.25H92V100H8Z"
# The same with a wider wave, for very small icons
SMALL_ABOVE = "M8 56.77H12.69C37.74 63.01 57.75 31.01 88.69 36.77H92V0H8Z"
SMALL_BELOW = "M8 63.23H11.31C42.25 68.99 62.26 36.99 87.31 43.23H92V100H8Z"
TILE = ((0, "#FF9E57"), (0.2, "#E0689A"), (0.48, "#8A4BEE"), (0.74, "#5526D0"), (1, "#2C1290"))


def svg(body, view="0 0 100 100"):
    stops = "".join(f'<stop offset="{at}" stop-color="{color}"/>' for at, color in TILE)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view}"><defs>'
            f'<linearGradient id="t" x1="0" y1="1" x2="1" y2="0">{stops}</linearGradient>'
            f'<clipPath id="h"><path d="{H}"/></clipPath></defs>{body}</svg>\n')


def letter(color):
    return f'<g clip-path="url(#h)" fill="{color}"><path d="{ABOVE}"/><path d="{BELOW}"/></g>'


def backdrop(w, h, dark):
    """LoginBackdrop() from AuthExperienceScreen.kt as SVG. index.html draws it a third time in CSS; change all three."""
    base, k = ("#141020", 1.5) if dark else ("#F6F3FB", 1)
    short = min(w, h)

    def glow(name, color, alpha, x, y, r):
        return (f'<radialGradient id="{name}" gradientUnits="userSpaceOnUse" cx="{x}" cy="{y}" r="{r}"><stop stop-color="{color}" stop-opacity="{alpha}"/>'
                f'<stop offset="1" stop-color="{color}" stop-opacity="0"/></radialGradient>')

    def wave(top):
        mid, rise = h * top, h * 0.06
        return (f'<path fill="url(#w)" d="M0 {mid + rise}C{w * .37} {mid + rise * 1.6} {w * .63} {mid - rise * 1.6} {w} {mid - rise}V{h}H0Z"/>')

    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}"><defs>'
            + glow("v", "#8A4BEE", 0.26 * k, w * 0.5, h * 0.36, short * 0.75)
            + glow("o", "#FF9E57", 0.16, w * 0.5 - short * 0.13, h * 0.41, short * 0.38)
            + f'<linearGradient id="w" gradientUnits="userSpaceOnUse" x1="0" y1="{h}" x2="{w}" y2="{h / 2}"><stop stop-color="#FF9E57" stop-opacity=".12"/>'
            f'<stop offset=".45" stop-color="#8A4BEE" stop-opacity="{0.1 * k}"/><stop offset="1" stop-color="#5526D0" stop-opacity="{0.14 * k}"/></linearGradient></defs>'
            f'<rect width="{w}" height="{h}" fill="{base}"/><rect width="{w}" height="{h}" fill="url(#v)"/><rect width="{w}" height="{h}" fill="url(#o)"/>'
            f'{wave(0.6)}{wave(0.7)}</svg>')


def render(source, w=1024, h=1024):
    with tempfile.TemporaryDirectory() as tmp:
        page, png = pathlib.Path(tmp, "p.html"), pathlib.Path(tmp, "p.png")
        page.write_text(f"<style>*{{margin:0}}svg{{display:block;width:{w}px;height:{h}px}}</style>{source}")
        subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--user-data-dir={tmp}/c",
                        f"--window-size={w},{h}", f"--screenshot={png}", page.as_uri()], check=True, capture_output=True)
        return Image.open(png).convert("RGB")


def vector(paths, width=108):
    """An Android vector. The 100-unit tile fills the 72 dp a launcher shows of the 108 dp canvas."""
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by scripts/make-logo.py -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"\n'
            f'    android:width="{width}dp" android:height="{width}dp" android:viewportWidth="{width}" android:viewportHeight="{width}">\n'
            f'{paths}</vector>\n')


def vector_letter(scale, offset, above, below):
    return (f'    <group android:scaleX="{scale}" android:scaleY="{scale}" android:translateX="{offset}" android:translateY="{offset}">\n'
            f'        <clip-path android:pathData="{H}" />\n'
            f'        <path android:fillColor="#FFFFFFFF" android:pathData="{above}" />\n'
            f'        <path android:fillColor="#FFFFFFFF" android:pathData="{below}" />\n    </group>\n')


def main():
    tile = '<rect width="100" height="100" fill="url(#t)"/>'
    icon = svg(tile + letter("#fff"))
    logo = ROOT / "docs/logo"
    (logo / "hamava-icon.svg").write_text(icon)
    (logo / "hamava-mark.svg").write_text(svg(letter("#5526D0"), "18 18 64 64"))
    (logo / "hamava-one-colour.svg").write_text(svg(letter("#1D1433"), "18 18 64 64"))

    big = render(icon)
    big.save(ROOT / "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/app-icon-1024.png")
    big.save(ROOT / "docs/app-icon.png")
    for size in (192, 512):
        big.resize((size, size), Image.LANCZOS).save(ROOT / f"composeApp/src/wasmJsMain/resources/icon-{size}.png")

    launch = ROOT / "iosApp/iosApp/Assets.xcassets/LaunchBackdrop.imageset"
    launch.mkdir(exist_ok=True)
    images = []
    for idiom, w, h, scale in (("iphone", 1179, 2556, "3x"), ("ipad", 1640, 2360, "2x")):
        for dark in (False, True):
            name = f"{idiom}-{'dark' if dark else 'light'}.jpg"
            render(backdrop(w, h, dark), w, h).save(launch / name, quality=92)
            look = {"appearances": [{"appearance": "luminosity", "value": "dark"}]} if dark else {}
            images.append({**look, "filename": name, "idiom": idiom, "scale": scale})
    (launch / "Contents.json").write_text(json.dumps({"images": images, "info": {"author": "xcode", "version": 1}}, indent=2) + "\n")

    res = ROOT / "composeApp/src/androidMain/res"
    for folder, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):  # Android 7
        for name, radius in (("ic_launcher", 235), ("ic_launcher_round", 512)):
            mask = Image.new("L", (1024, 1024))
            ImageDraw.Draw(mask).rounded_rectangle((0, 0, 1023, 1023), radius, fill=255)
            shaped = big.convert("RGBA")
            shaped.putalpha(mask)
            canvas = Image.new("RGBA", (1080, 1080))
            canvas.paste(shaped, (28, 28))
            canvas.resize((size, size), Image.LANCZOS).save(res / f"mipmap-{folder}/{name}.png")

    stops = "".join(f'                <item android:offset="{at}" android:color="{color}" />\n' for at, color in TILE)
    (res / "drawable").mkdir(exist_ok=True)
    (res / "drawable/ic_launcher_background.xml").write_text(vector(
        '    <path android:pathData="M0 0H108V108H0Z">\n        <aapt:attr name="android:fillColor">\n'
        '            <gradient android:type="linear" android:startX="18" android:startY="90" android:endX="90" android:endY="18">\n'
        f'{stops}            </gradient>\n        </aapt:attr>\n    </path>\n'))
    (res / "drawable/ic_launcher_foreground.xml").write_text(vector(vector_letter(0.72, 18, ABOVE, BELOW)))
    # Status bar: the letter is 20 of 24 dp high
    (ROOT / "platforms/src/androidMain/res/drawable/ic_stat_hamava.xml").write_text(
        vector(vector_letter(0.328, -4.4, SMALL_ABOVE, SMALL_BELOW), 24))


if __name__ == "__main__":
    main()
