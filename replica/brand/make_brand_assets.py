#!/usr/bin/env python3
"""Generate Vcode Pro brand assets from the original mark geometry.

Source geometry is app/src/main/res/drawable/ic_launcher_foreground.xml (108x108).
Run from the project root:  python3 replica/brand/make_brand_assets.py
Requires Pillow and the bundled Manrope / JetBrains Mono fonts.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
FONT_MANROPE = ROOT / "app/src/main/res/font/manrope.ttf"
FONT_MONO = ROOT / "app/src/main/res/font/jetbrains_mono.ttf"

BG = "#07110F"
PANEL = "#113A33"
ACCENT = "#62E6C8"
ACCENT_SOFT = "#113A33"
TEXT = "#F1FAF6"
MUTED = "#A3B8B0"
BORDER = "#223832"
RAISED = "#152622"


def rgba(hex_color):
    h = hex_color.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def font(path, size, variation):
    f = ImageFont.truetype(str(path), size)
    f.set_variation_by_name(variation)
    return f


def draw_mark_in_rect(draw, left, top, size, zoom=1.0):
    """Draw the 108-viewport mark scaled into a size x size box."""
    u = size / 108.0 * zoom
    ox = left + (size - 108.0 * u) / 2.0
    oy = top + (size - 108.0 * u) / 2.0
    tile = [ox + 24 * u, oy + 30 * u, ox + 84 * u, oy + 78 * u]
    draw.rounded_rectangle(tile, radius=10 * u, fill=rgba(PANEL))
    pts = [(38, 39), (51, 39), (58, 58), (65, 39), (78, 39), (64, 74), (52, 74)]
    draw.polygon([(ox + x * u, oy + y * u) for x, y in pts], fill=rgba(ACCENT))
    draw.rounded_rectangle(
        [ox + 74 * u, oy + 69 * u, ox + 82 * u, oy + 77 * u], radius=1 * u, fill=rgba(BG)
    )
    draw.rectangle([ox + 74 * u, oy + 72 * u, ox + 82 * u, oy + 74 * u], fill=rgba(ACCENT))
    draw.rectangle([ox + 77 * u, oy + 69 * u, ox + 79 * u, oy + 77 * u], fill=rgba(ACCENT))


def make_icon(px, opaque=False, zoom=1.0):
    ss = 4 if px <= 600 else 2
    w = px * ss
    img = Image.new("RGBA", (w, w), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if opaque:
        d.rectangle([0, 0, w, w], fill=rgba(BG))
    else:
        d.rounded_rectangle([0, 0, w - 1, w - 1], radius=w * 112 / 512, fill=rgba(BG))
    draw_mark_in_rect(d, 0, 0, w, zoom=zoom)
    if opaque:
        return img.resize((px, px), Image.LANCZOS).convert("RGB")
    return img.resize((px, px), Image.LANCZOS)


def save_icon(px, name, opaque=False, zoom=1.0):
    img = make_icon(px, opaque=opaque, zoom=zoom)
    img.save(OUT / name, optimize=True)
    return img


def draw_badge(d, x, baseline, text, size, pad_x, pad_y):
    """Draw the mono 'Pro' tag; returns right edge."""
    f = font(FONT_MONO, size, "Medium")
    box = d.textbbox((0, 0), text, font=f, anchor="ls")
    tw = box[2] - box[0]
    asc, desc = f.getmetrics()
    top = baseline - asc - pad_y
    bottom = baseline + desc + pad_y * 0.45
    right = x + tw + pad_x * 2
    d.rounded_rectangle([x, top, right, bottom], radius=(bottom - top) * 0.32, fill=rgba(ACCENT_SOFT), outline=rgba(BORDER), width=max(2, size // 16))
    d.text((x + pad_x, baseline), text, font=f, fill=rgba(ACCENT), anchor="ls")
    return right


def make_lockup():
    ss = 2
    W, H = 1360, 480
    img = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    s = ss
    mark = make_icon(320, opaque=False)
    img.alpha_composite(mark.resize((320 * s, 320 * s), Image.LANCZOS), (40 * s, 80 * s))
    big = font(FONT_MANROPE, 200 * s, "ExtraBold")
    base_y = 300 * s
    d.text((410 * s, base_y), "Vcode", font=big, fill=rgba(TEXT), anchor="ls")
    w = d.textlength("Vcode", font=big)
    right = draw_badge(d, 410 * s + w + 40 * s, base_y, "Pro", 56 * s, 24 * s, 14 * s)
    out = img.crop((0, 0, int(right + 48 * s), H * ss)).resize(
        (int((right + 48 * s) / ss), H), Image.LANCZOS
    )
    out.save(OUT / "lockup.png", optimize=True)


def make_social_card():
    W, H = 1200, 630
    ss = 2
    img = Image.new("RGB", (W * ss, H * ss), rgba(BG)[:3])
    d = ImageDraw.Draw(img, "RGBA")
    s = ss

    # Subtle dot grid, lower right, fading into the background.
    for gy in range(300, 548, 28):
        for gx in range(700, 1160, 28):
            fade = (gx - 660) / 500.0
            alpha = int(10 + 34 * max(0.0, min(1.0, fade)))
            d.ellipse(
                [(gx - 2.4) * s, (gy - 2.4) * s, (gx + 2.4) * s, (gy + 2.4) * s],
                fill=rgba(ACCENT)[:3] + (alpha,),
            )

    # Top meta row.
    mono = font(FONT_MONO, 23 * s, "Medium")
    d.text((96 * s, 92 * s), "LOCAL-FIRST AI CODING AGENT", font=mono, fill=rgba(ACCENT), anchor="ls")
    d.text((1104 * s, 92 * s), "ANDROID  ·  v1.0", font=mono, fill=rgba(MUTED), anchor="rs")

    # Mark.
    mark = make_icon(272, opaque=False)
    img.paste(mark.resize((272 * s, 272 * s), Image.LANCZOS), (96 * s, 148 * s), mark.resize((272 * s, 272 * s), Image.LANCZOS))

    # Wordmark + badge.
    big = font(FONT_MANROPE, 148 * s, "ExtraBold")
    word_y = 330 * s
    word_x = 412 * s
    d.text((word_x, word_y), "Vcode", font=big, fill=rgba(TEXT), anchor="ls")
    w = d.textlength("Vcode", font=big)
    draw_badge(d, word_x + w + 22 * s, word_y, "Pro", 44 * s, 20 * s, 12 * s)

    # Tagline and supporting copy.
    tag = font(FONT_MANROPE, 50 * s, "SemiBold")
    d.text((414 * s, 412 * s), "Build from your pocket.", font=tag, fill=rgba(TEXT), anchor="ls")
    body = font(FONT_MANROPE, 27 * s, "Medium")
    d.text((414 * s, 468 * s), "Plan, edit real files, and run commands", font=body, fill=rgba(MUTED), anchor="ls")
    d.text((414 * s, 506 * s), "with the model key you already own.", font=body, fill=rgba(MUTED), anchor="ls")

    # Footer rule and line.
    d.rectangle([96 * s, 552 * s, 1104 * s, 553.5 * s], fill=rgba(BORDER))
    foot = font(FONT_MANROPE, 24 * s, "Medium")
    d.text((96 * s, 590 * s), "Offline demo included  ·  No account  ·  Your keys stay on your device", font=foot, fill=rgba(MUTED), anchor="ls")
    d.rounded_rectangle([1056 * s, 572 * s, 1104 * s, 594 * s], radius=5 * s, fill=rgba(PANEL))
    d.rectangle([1074 * s, 581 * s, 1086 * s, 583 * s], fill=rgba(ACCENT))
    d.rectangle([1079 * s, 576 * s, 1081 * s, 590 * s], fill=rgba(ACCENT))

    img.resize((W, H), Image.LANCZOS).save(OUT / "social-card-1200x630.png", optimize=True)


MARK_PATHS = """  <rect width="512" height="512" rx="112" fill="{bg}"/>
  <g transform="scale(4.740741)">
    <rect x="24" y="30" width="60" height="48" rx="10" fill="{panel}"/>
    <path d="M38 39H51L58 58L65 39H78L64 74H52Z" fill="{accent}"/>
    <rect x="74" y="69" width="8" height="8" rx="1" fill="{bg}"/>
    <rect x="74" y="72" width="8" height="2" fill="{accent}"/>
    <rect x="77" y="69" width="2" height="8" fill="{accent}"/>
  </g>"""


def write_svgs():
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512" role="img" aria-label="Vcode Pro mark">\n'
        + MARK_PATHS.format(bg=BG, panel=PANEL, accent=ACCENT)
        + "\n</svg>\n"
    )
    (OUT / "logo-mark.svg").write_text(svg)

    fav = f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32" width="32" height="32" role="img" aria-label="Vcode Pro">
  <rect width="32" height="32" rx="7" fill="{BG}"/>
  <g transform="scale(0.2962963)">
    <rect x="24" y="30" width="60" height="48" rx="10" fill="{PANEL}"/>
    <path d="M38 39H51L58 58L65 39H78L64 74H52Z" fill="{ACCENT}"/>
    <rect x="74" y="69" width="8" height="8" rx="1" fill="{BG}"/>
    <rect x="74" y="72" width="8" height="2" fill="{ACCENT}"/>
    <rect x="77" y="69" width="2" height="8" fill="{ACCENT}"/>
  </g>
</svg>
"""
    (OUT / "favicon.svg").write_text(fav)

    lockup = f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1280 480" width="1280" height="480" role="img" aria-label="Vcode Pro">
  <!-- Text uses the bundled fonts (Manrope ExtraBold, JetBrains Mono Medium). lockup.png is the canonical render. -->
  <defs>
    <g id="mark">
      <rect width="512" height="512" rx="112" fill="{BG}"/>
      <g transform="scale(4.740741)">
        <rect x="24" y="30" width="60" height="48" rx="10" fill="{PANEL}"/>
        <path d="M38 39H51L58 58L65 39H78L64 74H52Z" fill="{ACCENT}"/>
        <rect x="74" y="69" width="8" height="8" rx="1" fill="{BG}"/>
        <rect x="74" y="72" width="8" height="2" fill="{ACCENT}"/>
        <rect x="77" y="69" width="2" height="8" fill="{ACCENT}"/>
      </g>
    </g>
  </defs>
  <use href="#mark" transform="translate(40 80) scale(0.625)"/>
  <text x="410" y="300" font-family="Manrope, sans-serif" font-weight="800" font-size="200" fill="{TEXT}">Vcode</text>
  <rect x="1070" y="228.5" width="149" height="95" rx="30" fill="{ACCENT_SOFT}" stroke="{BORDER}" stroke-width="3"/>
  <text x="1144.5" y="300" text-anchor="middle" font-family="'JetBrains Mono', monospace" font-weight="500" font-size="56" fill="{ACCENT}">Pro</text>
</svg>
"""
    (OUT / "lockup.svg").write_text(lockup)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    save_icon(48, "icon-48.png")
    save_icon(192, "icon-192.png")
    save_icon(512, "icon-512.png")
    save_icon(1024, "store-icon-1024.png", opaque=True, zoom=1.18)
    save_icon(32, "favicon-32.png")
    make_lockup()
    make_social_card()
    write_svgs()
    for p in sorted(OUT.iterdir()):
        if p.name != Path(__file__).name:
            print(f"{p.name:28s} {p.stat().st_size:7d} bytes")


if __name__ == "__main__":
    main()
