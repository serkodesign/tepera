#!/usr/bin/env python3
"""Перевіряє тексти: пошкоджені символи, однаковий набір рядків в en/uk, однакові підстановки (%1$s).
Нічого не змінює. Код 1 — є помилки. Запуск: python3 scripts/check-texts.py (Windows: py scripts/check-texts.py)."""
import os, re, subprocess, sys
import xml.etree.ElementTree as ET

sys.stdout.reconfigure(encoding="utf-8")
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
errors, warnings = [], []
TEXT = (".kt", ".kts", ".xml", ".md", ".html", ".sh", ".py", ".json", ".yml", ".properties")
files = [f for f in subprocess.run(["git", "ls-files", "-z"], capture_output=True).stdout.decode("utf-8").split("\0")
         if f.endswith(TEXT) and os.path.exists(f)]
src = {}
for f in files:
    raw = open(f, "rb").read()
    try:
        src[f] = raw.decode("utf-8")
        at = src[f].find("\ufffd")
        line = src[f][:at].count("\n") + 1 if at >= 0 else 0
    except UnicodeDecodeError as e:
        src[f] = raw.decode("utf-8", "replace")
        line = raw[:e.start].count(b"\n") + 1
    if line:
        errors.append((f, line, "пошкоджений символ"))

def load(path):
    out = {}
    for el in ET.fromstring(src[path].encode("utf-8")):
        name = el.get("name")
        if name and el.tag in ("string", "plurals", "string-array") and el.get("translatable") != "false":
            texts = ["".join(i.itertext()) for i in el] if el.tag != "string" else ["".join(el.itertext())]
            out[name] = (el.tag, texts)
    return out

# Аргументи за номером; %s без номера нумеруються по порядку.
def args(text):
    found, n = set(), 0
    for num, kind in re.findall(r"%(?:(\d+)\$)?[-+ 0,#]*\d*(?:\.\d+)?([sdfx])", text.replace("%%", "")):
        n += not num
        found.add((int(num) if num else n, kind))
    return found

for base in [f for f in files if re.search(r"/res/values/strings\.xml$", f)]:
    uk = base.replace("/values/", "/values-uk/")
    if uk not in src:
        errors.append((base, 1, "нема українського файлу"))
        continue
    a, b = load(base), load(uk)
    line = lambda f, k: src[f][: src[f].find(f'name="{k}"')].count("\n") + 1
    errors += [(base, line(base, k), f"{k}: нема українською") for k in a if k not in b]
    errors += [(uk, line(uk, k), f"{k}: нема англійською") for k in b if k not in a]
    for k in a.keys() & b.keys():
        # Для множини порівнюємо всі варіанти разом: окрема форма може не містити числа.
        if set().union(*map(args, a[k][1])) != set().union(*map(args, b[k][1])):
            errors.append((uk, line(uk, k), f"{k}: різні підстановки в en і uk"))
    code = "\n".join(t for f, t in src.items() if f.startswith("app/src/") and f.endswith((".kt", ".xml")))
    used = set(re.findall(r"R\.(?:string|plurals|array)\.(\w+)", code)) | set(re.findall(r"@(?:string|array|plurals)/(\w+)", code))
    unused = sorted(set(a) - used)
    if unused:
        warnings.append((base, 1, "не використовуються: " + ", ".join(unused)))

ci = os.environ.get("GITHUB_ACTIONS")
for kind, items in (("error", errors), ("warning", warnings)):
    for f, n, msg in sorted(items):
        print(f"::{kind} file={f},line={n}::{msg}" if ci else f"{'ПОМИЛКА' if kind == 'error' else 'увага'}: {f}:{n} {msg}")
print(f"Помилок: {len(errors)}, попереджень: {len(warnings)}")
sys.exit(bool(errors))
