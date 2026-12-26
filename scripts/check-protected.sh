#!/usr/bin/env bash
# Показує коміти, що змінюють захищені файли. У хмарі запобіжник Claude Code не спрацьовує, тож це друга лінія.
# Коміт зі згодою власника має рядок «Погоджено: що саме і коли». Без нього — помилка.
# Запуск: bash scripts/check-protected.sh [від..до]   (типово origin/<гілка>..HEAD, тобто ще не запушене)
#         bash scripts/check-protected.sh --staged     (перед комітом: лише показує)
export LC_ALL=C
cd "$(dirname "$0")/.." || exit 1
. scripts/protected-paths.sh

# Назва групи для шляху $1; решта аргументів — параметри git diff для перегляду рядків.
group() {
  local path=$1; shift
  m() { printf '%s\n' "$path" | grep -qiE -- "$1"; }
  changed() { git "$@" --unified=0 -- "$path" | grep -E '^[+-]' | grep -vE '^(\+\+\+|---)' ; }
  m "$MANIFEST" && { echo 'маніфест або служба Спеціальних можливостей'; return; }
  m "$SECRETS" && { echo 'ключі або підпис'; return; }
  m "$GRADLE" && { echo 'налаштування Gradle'; return; }
  m "$DB" && { echo 'схема бази або резервна копія'; return; }
  m "$DOCS" && { echo 'політика, сайт, тексти Play або рішення'; return; }
  m "$ANALYTICS" && { echo 'аналітика'; return; }
  m "$GUARDS" && { echo 'правила або запобіжники'; return; }
  m '\.gradle\.kts$' && changed "$@" | grep -qE -- "$BUILD_RISK" && { echo 'залежності, SDK або підпис у Gradle'; return; }
  m "$STRINGS\$" && changed "$@" | grep -qE -- "$DISCLOSURE" && { echo 'текст розкриття Спеціальних можливостей'; return; }
}

if [ "$1" = --staged ]; then
  git diff --cached --name-only | while IFS= read -r f; do
    g=$(group "$f" diff --cached); [ -n "$g" ] && echo "потрібна згода: $f — $g"
  done
  exit 0
fi

range=${1:-origin/$(git branch --show-current)..HEAD}
bad=0
for c in $(git rev-list --no-merges --reverse "$range"); do
  ok=$(git log -1 --format=%B "$c" | grep -m1 'Погоджено:')
  while IFS= read -r f; do
    [ -n "$f" ] || continue
    g=$(group "$f" show --format= "$c"); [ -n "$g" ] || continue
    line="$(git log -1 --format=%h "$c"): $f — $g"
    if [ -n "$ok" ]; then [ -n "$GITHUB_ACTIONS" ] && echo "::notice file=$f::$line. $ok" || echo "погоджено  $line"
    else bad=1; [ -n "$GITHUB_ACTIONS" ] && echo "::error file=$f::Без згоди: $line" || echo "БЕЗ ЗГОДИ  $line"; fi
  done <<EOF
$(git -c core.quotepath=off diff-tree --no-commit-id --name-only -r --root "$c")
EOF
done
[ $bad -eq 0 ] && echo "Захищені файли: гаразд"
exit $bad
