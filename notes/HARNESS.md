# Як працює harness
Спільне ядро живе в `serkodesign/app-harness`. Мапа ролей, рішень власника й обсягу кроків — `.claude/rules/harness.md`.

**Від ядра:** агенти, `/design-start`, `/feature`, `/figma-screen`, `/ui-kits`, `/save`, спільні правила, `scripts/harness/`.
**Своє в Tepera:** `CLAUDE.md`, `.claude/protected.sh`, `/release`, `/ds-audit`, решта `scripts/`, автозбірка.

**Оновити ядро:** `python3 ../app-harness/install.py . --check`, далі без `--check`, коміт із «Погоджено». Версія — у `.claude/harness.lock`.
**Tepera — полігон:** правило, що спрацювало тут для будь-якого продукту, переноси в ядро, специфічне лишай у `CLAUDE.md`.
