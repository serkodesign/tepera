#!/usr/bin/env python3
"""Контраст за WCAG 2.2 AA: текст від 4.5:1, великий текст і графіка від 3:1. Лише читає.
  python3 scripts/contrast.py '#805600' '#FAF9F9'   одна пара (колір, тло); прозорий колір — #AARRGGBB
  python3 scripts/contrast.py                       основні пари палітри застосунку, обидві теми
"""
import pathlib, re, sys

sys.stdout.reconfigure(encoding="utf-8")


def rgba(h):
    h = h.lstrip("#")
    if len(h) == 3:
        h = "".join(c * 2 for c in h)
    a, h = (int(h[:2], 16) / 255, h[2:]) if len(h) == 8 else (1.0, h)
    return [int(h[i:i + 2], 16) for i in (0, 2, 4)], a


def ratio(fg, bg):
    (f, a), (b, _) = rgba(fg), rgba(bg)
    f = [x * a + y * (1 - a) for x, y in zip(f, b)]

    def lum(c):
        c = [v / 255 for v in c]
        c = [v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4 for v in c]
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]

    hi, lo = sorted((lum(f), lum(b)), reverse=True)
    return (hi + 0.05) / (lo + 0.05)


if len(sys.argv) == 3:
    r = ratio(*sys.argv[1:])
    print(f"{r:.2f}:1 · текст {'так' if r >= 4.5 else 'НІ'} · великий текст і графіка {'так' if r >= 3 else 'НІ'}")
    sys.exit()

src = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/java/com/serkodesign/tepera/ui/theme/M3Palette.kt"
text = src.read_text(encoding="utf-8")
blocks = {m[1]: dict(re.findall(r"val (\w+) = Color\(0x([0-9A-Fa-f]{8})\)", m[2]))
          for m in re.finditer(r"object (\w+) \{((?:(?!object ).)*)", text, re.S)}
themes = {"світла": {**blocks["Light"], **blocks["ExtraLight"]}, "темна": {**blocks["Dark"], **blocks["ExtraDark"]}}
TEXT = [("onPrimary", "primary"), ("primary", "surface"), ("onSurface", "surface"), ("onSurfaceVariant", "surface"),
        ("onSurfaceVariant", "surfaceContainerHighest"), ("onPrimaryContainer", "primaryContainer"), ("error", "surface"),
        ("onSignalContainer", "signalContainer"), ("signal", "surface"), ("signal", "card"), ("onSurfaceVariant", "card")]
GRAPHIC = [("outline", "surface"), ("signalVivid", "surface"), ("signalVivid", "card"), ("signalVivid", "bgGradientTop"),
           ("dataNature", "card"), ("dataReading", "card"), ("dataHobby", "card"), ("dataMovement", "card"),
           ("dataSocial", "card"), ("dataErrands", "card"), ("dataOnline", "card")]
bad = 0
for name, c in themes.items():
    for pairs, need, kind in ((TEXT, 4.5, "текст"), (GRAPHIC, 3, "графіка")):
        for fg, bg in pairs:
            r = ratio(c[fg], c[bg])
            bad += r < need
            print(f"{'ok ' if r >= need else 'НІ '} {r:5.2f} (від {need}) · {name} · {kind} · {fg} на {bg}")
print(f"\nЗамало контрасту: {bad}")
