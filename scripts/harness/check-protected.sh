#!/usr/bin/env bash
# Показує коміти, що змінюють захищені файли. У хмарі запобіжник Claude Code спрацьовує не завжди, тож це друга лінія.
# Коміт зі згодою власника має рядок «Погоджено: що саме і коли». Без нього — помилка.
#   check-protected.sh --staged      перед комітом: лише показує
#   check-protected.sh [від..до]     типово origin/<гілка>..HEAD, тобто ще не запушене
export LC_ALL=C
. "$(dirname "$0")/protected.sh"
cd "$(git rev-parse --show-toplevel)" || exit 1

# Чому шлях $1 захищений; решта аргументів — параметри git для перегляду рядків.
group() {
  local path=$1; shift
  printf '%s\n' "$path" | grep -qiE -- "$SECRETS" && { echo 'Ключі, паролі або підпис.'; return; }
  while IFS='	' read -r re msg; do
    [ -n "$re" ] && printf '%s\n' "$path" | grep -qiE -- "$re" && { echo "$msg"; return; }
  done <<EOF
$PROTECTED
EOF
  while IFS='	' read -r file re msg; do
    [ -n "$file" ] && printf '%s\n' "$path" | grep -qiE -- "$file" || continue
    git "$@" --unified=0 -- "$path" </dev/null | grep -E '^[+-]' | grep -vE '^(\+\+\+|---)' | grep -qE -- "$re" && { echo "$msg"; return; }
  done <<EOF
$LINES
EOF
}

if [ "$1" = --staged ]; then
  git -c core.quotepath=off diff --cached --name-only | while IFS= read -r f; do
    g=$(group "$f" diff --cached); [ -n "$g" ] && echo "потрібна згода: $f — $g"
  done
  exit 0
fi

range=${1:-origin/$(git branch --show-current)..HEAD}
commits=$(git rev-list --no-merges --reverse "$range") || { echo "Не вдалося прочитати коміти: $range"; exit 1; }
bad=0
for c in $commits; do
  ok=$(git log -1 --format=%B "$c" | grep -m1 'Погоджено:')
  while IFS= read -r f; do
    [ -n "$f" ] || continue
    g=$(group "$f" show --format= "$c"); [ -n "$g" ] || continue
    line="$(git log -1 --format=%h "$c"): $f — $g"
    if [ -n "$ok" ]; then [ -n "$GITHUB_ACTIONS" ] && echo "::notice file=$f::$line $ok" || echo "погоджено  $line"
    else bad=1; [ -n "$GITHUB_ACTIONS" ] && echo "::error file=$f::Без згоди: $line" || echo "БЕЗ ЗГОДИ  $line"; fi
  done <<EOF
$(git -c core.quotepath=off diff-tree --no-commit-id --name-only -r --root "$c")
EOF
done
[ $bad -eq 0 ] && echo "Захищені файли: гаразд"
exit $bad
