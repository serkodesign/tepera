#!/usr/bin/env python3
"""Викладає app/build/screens у гілку screenshots: галерея в README.md, а не вийшло — причини в errors.md. Лише для GitHub Actions."""
import glob, os, re, shutil, subprocess, sys, tempfile
import xml.etree.ElementTree as ET

env = os.environ
sha, ref, repo = env["GITHUB_SHA"][:7], env["GITHUB_REF_NAME"], env["GITHUB_REPOSITORY"]
out = tempfile.mkdtemp()
names = {}
for f in sorted(glob.glob("app/build/screens/*.png")):
    base = os.path.basename(f)
    shutil.copy(f, os.path.join(out, base))
    name, theme = base[:-4].rsplit("-", 1)
    names.setdefault(name, set()).add(theme)

errors = []
for f in glob.glob("app/build/test-results/testBetaDebugUnitTest/*screens*.xml"):
    for case in ET.parse(f).getroot().iter("testcase"):
        for bad in case.findall("failure") + case.findall("error"):
            text = bad.text or ""
            causes = [l for l in text.split("\n") if l.startswith("Caused by")]
            errors.append(f"### {case.get('name')}\n```\n" + "\n".join(text.split("\n")[:14] + causes[-3:])[:2500] + "\n```")
if not names and not errors and os.path.exists("build.log"):
    log = open("build.log", encoding="utf-8", errors="replace").read()
    errors.append("```\n" + "\n".join(re.findall(r"(?m)^(?:e: .*|\\* What went wrong.*|> .*|.*FAILED.*|.*error:.*|   +> .*)$", log)[-60:])[:6000] + "\n```")

def cell(name, theme):
    return f'<img src="{name}-{theme}.png" width="300">' if theme in names[name] else "—"

lines = [f"# Екрани Tepera\n\nГілка `{ref}`, коміт `{sha}`. Дані вигадані або порожні, це лише верстка.\n"]
if errors:
    lines.append(f"Не намальовано: {len(errors)}, причини в [errors.md](errors.md).\n")
    open(os.path.join(out, "errors.md"), "w", encoding="utf-8").write("\n\n".join(errors))
lines += ["| | Світла | Темна |", "|---|---|---|"] + [f"| {n} | {cell(n, 'light')} | {cell(n, 'dark')} |" for n in names]
open(os.path.join(out, "README.md"), "w", encoding="utf-8").write("\n".join(lines) + "\n")

def git(*a):
    r = subprocess.run(["git", *a], cwd=out, capture_output=True, text=True)
    if r.returncode:
        sys.exit(f"git {a[0]} не вдалося: " + r.stderr.replace(env["TOKEN"], "***"))
git("init", "-q", "-b", "screenshots")
git("config", "user.name", "github-actions[bot]")
git("config", "user.email", "41898282+github-actions[bot]@users.noreply.github.com")
git("add", "-A")
git("commit", "-qm", f"Екрани {ref} {sha}")
# --force лише для цієї службової гілки: у ній завжди один коміт.
git("push", "-q", "--force", f"https://x-access-token:{env['TOKEN']}@github.com/{repo}.git", "screenshots")
print(f"::notice::Екранів: {sum(map(len, names.values()))}, помилок: {len(errors)}")
