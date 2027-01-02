#!/usr/bin/env python3
"""Контраст за WCAG 2.2 AA: текст від 4.5:1, великий текст і графіка від 3:1. Лише читає.
  contrast.py '#805600' '#FAF9F9'      одна пара (колір, тло); прозорий колір — #AARRGGBB
  contrast.py design/contrast.txt      список: «колір тло норма назва» у рядку, # на початку — коментар. Код 1, якщо є замалий
"""
import pathlib, sys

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

if len(sys.argv) != 2:
    sys.exit(__doc__)
bad = 0
for line in pathlib.Path(sys.argv[1]).read_text(encoding="utf-8").splitlines():
    if not line.strip() or line.startswith("# "):
        continue
    fg, bg, need, name = line.split(maxsplit=3)
    r = ratio(fg, bg)
    bad += r < float(need)
    print(f"{'ok ' if r >= float(need) else 'НІ '} {r:5.2f} (від {need}) · {name}")
print(f"Замало контрасту: {bad}")
sys.exit(bad > 0)
