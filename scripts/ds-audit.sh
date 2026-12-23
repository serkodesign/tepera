#!/usr/bin/env bash
# Аудит дизайн-системи: лише читає код і друкує знахідки. Mac, Linux, Git Bash.
# bash scripts/ds-audit.sh            підсумок і список по файлах
# bash scripts/ds-audit.sh stats      те саме, лише для шляхів, що містять "stats"
export LC_ALL=C
cd "$(dirname "$0")/.." || exit 1
filter=${1:-.}
SRC="app/src/main/java app/src/full/java"
THEME=app/src/main/java/com/serkodesign/tepera/ui/theme

# Рядки коду поза темою: без коментарів та імпортів, шлях скорочено.
code() {
  grep -rnE "$1" $SRC --include='*.kt' | grep -v '/ui/theme/' \
    | grep -vE '^[^:]+:[0-9]+:[[:space:]]*(//|\*|/\*|import )' | sed 's#^app/src/[a-z]*/java/com/serkodesign/tepera/##' | grep -E "^[^:]*$filter"
}
show() { # назва, рядки
  n=$(printf '%s' "$2" | grep -c .)
  printf '\n## %s: %s\n' "$1" "$n"
  [ "$n" -gt 0 ] || return 0
  printf '%s\n' "$2" | cut -d: -f1 | sort | uniq -c | sort -rn
  if [ "$filter" != . ]; then printf '%s\n' "$2" | sed -E 's/:[[:space:]]+/: /' | cut -c1-200; fi
}

hex=$(code 'Color\(0x')
# Віджети (Glance) і оверлеї служби (View) не бачать MaterialTheme, тому окремо.
show 'Кольори поза темою, екрани' "$(printf '%s\n' "$hex" | grep -vE '^(widget|gates)/')"
show 'Кольори у віджетах і оверлеях (MaterialTheme там недоступна)' "$(printf '%s\n' "$hex" | grep -E '^(widget|gates)/')"
show 'TeperaPalette (старий місток)' "$(code 'TeperaPalette\.')"
show 'Розмір шрифту вручну' "$(code '(fontSize|lineHeight) *= *[0-9.]+\.sp')"

# Відступи поза шкалою TeperaSpacing (0 дозволено). Розміри іконок і компонентів не рахуються.
OFF='(padding|spacedBy|PaddingValues|Spacer)[^;]*[^0-9.](1|3|5|6|7|9|1[013-57-9]|2[1-35-9]|3[013-9]|4[1-9]|[5-9][0-9]|[0-9]+\.[0-9]+)\.dp'
show 'Відступи поза шкалою 2-4-8-12-16-20-24-32-40' "$(code "$OFF")"

printf '\n## Компоненти теми без використань\n'
grep -hoE '^(internal )?fun (<[^>]+> )?[A-Z][A-Za-z0-9]+\(' $THEME/*.kt | sed -E 's/.* //; s/\($//' | sort -u | while read -r c; do
  [ "$(grep -rwE "$c" $SRC --include='*.kt' | grep -vE ':[[:space:]]*(//|\*|/\*|import )|fun (<[^>]+> )?'"$c" | grep -c .)" -eq 0 ] && echo "$c"
done
exit 0
