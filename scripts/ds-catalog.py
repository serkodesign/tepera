#!/usr/bin/env python3
"""Каталог дизайн-системи Tepera просто з коду: компоненти, токени, скільки разів вжито. Лише читає.
  python3 scripts/ds-catalog.py            стислий список
  python3 scripts/ds-catalog.py кнопка     компоненти, де слово є в назві чи описі, з повними параметрами
"""
import pathlib, re, signal, sys, textwrap

if hasattr(signal, "SIGPIPE"):  # щоб `| head` не лякав помилкою; на Windows сигналу нема
    signal.signal(signal.SIGPIPE, signal.SIG_DFL)
for stream in (sys.stdout, sys.stderr):
    stream.reconfigure(encoding="utf-8")
root = pathlib.Path(__file__).resolve().parent.parent
src = root / "app/src/main/java/com/serkodesign/tepera"
theme = src / "ui/theme"
word = " ".join(sys.argv[1:]).lower()
everything = {p: p.read_text(encoding="utf-8") for base in (src, root / "app/src/full/java") for p in base.rglob("*.kt")}


def closing(text, start):
    """Кінець дужок, що відкриваються в start."""
    depth = 0
    for i in range(start, len(text)):
        depth += {"(": 1, ")": -1}.get(text[i], 0)
        if depth == 0:
            return i + 1
    return len(text)


def describe(text, pos):
    """Перше речення KDoc безпосередньо перед оголошенням."""
    m = re.search(r"/\*\*((?:(?!\*/).)*)\*/\s*(?:@[^\n]*\n\s*)*$", text[:pos], re.S)
    if not m:
        return ""
    doc = re.sub(r"\s*\n\s*\*?\s*", " ", m[1]).strip(" *")
    return re.split(r"(?<=[.!?])\s", doc)[0]


FUN = re.compile(r"^(?:@[^\n]*\n)*@Composable\n(?:@[^\n]*\n)*(?:internal )?fun (?:<[^>]+> )?((?:\w+\.)?\w+)\(", re.M)
print("# Компоненти (ui/theme)")
found = 0
for path in sorted(theme.glob("*.kt")):
    text = everything[path]
    for m in FUN.finditer(text):
        name = m[1].split(".")[-1]
        doc = describe(text, m.start())
        if word and word not in (name + " " + doc).lower():
            continue
        found += 1
        used = sum(len(re.findall(rf"(?<!fun )(?<![\[`])\b{name}(?:<[^>\n]*>)?\s*[({{]", t)) for p, t in everything.items() if p != path)
        line = text.count("\n", 0, m.end()) + 1
        print(f"- {name} · {path.name}:{line} · вжито {used}" + (f" · {textwrap.shorten(doc, 110, placeholder="…")}" if doc else ""))
        if word:
            body = re.sub(r"(?m)//.*$|^\s*/\*\*.*$", "", text[m.end() - 1:closing(text, m.end() - 1)])
            print("    " + re.sub(r"\s+", " ", body))
if word:
    print("" if found else "нічого не знайдено: пошукай іншим словом або дивись skill ui-kits")
    sys.exit()

print("\n# Токени")
for file, obj in (("TeperaShapesSpacing.kt", "TeperaSpacing"), ("TeperaShapesSpacing.kt", "TeperaRadius")):
    block = re.search(rf"object {obj} \{{(.*?)\n\}}", everything[theme / file], re.S)[1]
    print(f"- {obj}: " + ", ".join(f"{k} {v}" for k, v in re.findall(r"val (\w+)[^=\n]*= ([\d.]+)\.dp", block)))
extra = re.search(r"data class TeperaExtraColors\((.*?)\n\)", everything[theme / "TeperaExtraColors.kt"], re.S)[1]
print("- M3Extra.colors: " + ", ".join(re.findall(r"val (\w+)", extra)))
print("- Решта кольорів: MaterialTheme.colorScheme; текст: MaterialTheme.typography; рух: TeperaMotion, TeperaSpecs")
