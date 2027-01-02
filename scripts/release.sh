#!/usr/bin/env bash
# Релізна збірка для Google Play без запитань. Згоду на це власник дав 27.12.2026: зібраний AAB ще нікуди не йде, у Play його
# завантажує людина. Скрипт або доходить до кінця, або зупиняється з причиною; повторний запуск продовжує з того ж місця.
#   bash scripts/release.sh next [minor|X.Y.Z]   версія, номер, що змінилось від останнього тегу (нічого не змінює)
#   bash scripts/release.sh build X.Y.Z          номер → коміт → тести → AAB → перевірка підпису → push → тег
# Працює на Mac (bash 3.2) і в Git Bash на Windows. Вміст ключів ніколи не друкує.
set -euo pipefail
cd "$(dirname "$0")/.."

BRANCH=tepera-1.x-restructured
GRADLE_FILE=app/build.gradle.kts
AAB=app/build/outputs/bundle/productionRelease/app-production-release.aab

die() { echo "СТОП: $1" >&2; exit 1; }
# versionName і versionCode flavor'а production, з файлу на вході.
production() { awk '/create\("production"\)/{on=1} on&&/versionName/{gsub(/[^0-9A-Za-z.-]/,"",$3);n=$3} on&&/versionCode/{gsub(/[^0-9]/,"",$3);print n, $3; exit}'; }
last_tag() { git tag --merged HEAD --sort=-v:refname 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | head -1; }
# Найбільший versionCode серед production і beta в усіх гілках.
max_code() {
  { cat "$GRADLE_FILE"
    git for-each-ref --format='%(refname)' refs/remotes/origin | while read -r r; do git show "$r:$GRADLE_FILE" 2>/dev/null || true; done
  } | grep -oE 'versionCode = [0-9]+' | grep -oE '[0-9]+' | sort -n | tail -1
}
code_for() { # номер для версії $1: уже підняту не піднімаємо вдруге
  set -- "$1" $(production < "$GRADLE_FILE")
  if [ "$2" = "$1" ]; then echo "$3"; else echo $(( $(max_code) + 1 )); fi
}

git fetch --quiet --all --tags || die "нема зв'язку з GitHub"
TAG=$(last_tag); [ -n "$TAG" ] || die "не знайдено жодного тегу v*"
OLD=${TAG#v}

case "${1:-}" in
next)
  IFS=. read -r a b c <<EOF
$OLD
EOF
  case "${2:-}" in
    '') NEW="$a.$b.$((c+1))" ;;
    minor) NEW="$a.$((b+1)).0" ;;
    *) NEW=$2 ;;
  esac
  echo "Версія: $NEW, номер: $(code_for "$NEW"), остання: $OLD"
  echo "Нотатки: docs/CHANGELOG-$NEW.md"
  echo; echo "Коміти від $TAG:"; git log --no-merges --format='- %h %s' "$TAG..HEAD"
  echo; git diff --stat "$TAG" HEAD -- app gradle '*.kts' | tail -40
  echo; bash scripts/harness/check-protected.sh "$TAG..HEAD" || true
  exit 0 ;;
build) NEW=${2:-} ;;
*) sed -n '4,5p' "$0"; exit 2 ;;
esac

# --- Перевірки: усе, через що збірка була б негодящою ---
printf '%s' "$NEW" | grep -qE '^[0-9]+\.[0-9]+\.[0-9]+$' || die "вкажи версію X.Y.Z"
[ "$(git branch --show-current)" = "$BRANCH" ] || die "реліз збираємо лише з гілки $BRANCH"
git rev-parse -q --verify "refs/tags/v$NEW" >/dev/null && die "тег v$NEW уже є"
[ "$(printf '%s\n%s\n' "$OLD" "$NEW" | sort -t. -k1,1n -k2,2n -k3,3n | tail -1)" = "$NEW" ] || die "$NEW старіша за $OLD"
[ "$(git rev-list --count "HEAD..origin/$BRANCH")" = 0 ] || die "гілка позаду GitHub, спершу git pull"
NOTES=docs/CHANGELOG-$NEW.md
[ -s "$NOTES" ] || die "нема нотаток $NOTES"
# Сторонні невідстежувані файли поза app/ і gradle/ збірці не заважають.
dirty=$({ git diff --name-only HEAD; git ls-files --others --exclude-standard app gradle; } | grep -vxF "$NOTES" || true)
[ -z "$dirty" ] || die "є незбережені зміни:
$dirty"
bash scripts/harness/check-protected.sh "$TAG..HEAD" || die "захищені файли змінено без згоди власника (список вище)"
# На Windows python3 буває порожньою заглушкою з Microsoft Store, тож перевіряємо запуском.
python=; for p in python3 python py; do "$p" --version >/dev/null 2>&1 && python=$p && break; done; [ -n "$python" ] || die "нема Python для перевірки текстів"
"$python" scripts/check-texts.py || die "помилки в текстах"
[ -f key.properties ] || die "нема key.properties: реліз збираємо на комп'ютері власника"
[ -f app/google-services.json ] || die "нема app/google-services.json"
grep -q 'tepera-ci' app/google-services.json && die "app/google-services.json — заглушка для GitHub, а не справжній файл"
# Без ключа аналітики збірка придатна, тож не зупиняємось, а кажемо про це в кінці (рішення власника 02.01.2027).
analytics=1
grep -qE '^posthog\.apiKey[[:space:]]*=[[:space:]]*[^[:space:]]' local.properties 2>/dev/null || analytics=0

if [ -z "${JAVA_HOME:-}" ]; then
  for j in "/Applications/Android Studio.app/Contents/jbr/Contents/Home" "/c/Program Files/Android/Android Studio/jbr"; do
    [ -d "$j" ] && export JAVA_HOME=$j && break
  done
fi
tool() { if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/$1" ]; then "$JAVA_HOME/bin/$@"; else "$@"; fi; }

# --- Номер і коміт ---
CODE=$(code_for "$NEW")
if [ "$(production < "$GRADLE_FILE")" != "$NEW $CODE" ]; then
  awk -v n="$NEW" -v c="$CODE" '
    /create\("production"\)/{on=1}
    on&&/versionName = /{sub(/versionName = "[^"]*"/,"versionName = \"" n "\"")}
    on&&/versionCode = /{sub(/versionCode = [0-9]+/,"versionCode = " c); on=0}
    {print}' "$GRADLE_FILE" > "$GRADLE_FILE.tmp"
  cat "$GRADLE_FILE.tmp" > "$GRADLE_FILE"; rm -f "$GRADLE_FILE.tmp"
fi
[ "$(production < "$GRADLE_FILE")" = "$NEW $CODE" ] || die "не вдалось підняти версію в $GRADLE_FILE"
git add "$GRADLE_FILE" "$NOTES"
git diff --cached --quiet || git commit -q -m "Версія $NEW ($CODE): production"

# --- Збірка ---
# Той самий код уже пройшов тести на GitHub — удруге їх не женемо. Не вдалось дізнатись — женемо тут.
tested_on_github() {
  local code c
  code=$(git log -1 --format=%H --invert-grep --grep='^Версія ' -- app gradle '*.kts')
  [ -n "$code" ] && git diff --quiet "$code" HEAD -- app gradle '*.kts' ":!$GRADLE_FILE" || return 1
  for c in $(git rev-list --max-count=10 "$code^..HEAD"); do
    curl -fsS -m 15 "https://api.github.com/repos/serkodesign/tepera/commits/$c/check-runs" 2>/dev/null | "$python" -c '
import json, sys
runs = json.load(sys.stdin)["check_runs"]
sys.exit(0 if any(r["name"] == "Збірка й тести" and r["conclusion"] == "success" for r in runs) else 1)' 2>/dev/null && return 0
  done
  return 1
}
tests=testProductionDebugUnitTest; tested="тут, перед збіркою"
if tested_on_github; then tests=; tested="на GitHub, на тому самому коді"; fi
rm -f "$AAB"
sh gradlew $tests bundleProductionRelease || die "тести або збірка не пройшли. Виправ, закоміть і запусти цю ж команду: номер лишиться $CODE"
[ -f "$AAB" ] || die "збірка пройшла, але AAB нема"

# --- Підпис: є і той самий, що в попереднього AAB ---
cert() { tool keytool -printcert -jarfile "$1" 2>/dev/null | grep -m1 'SHA256:' | tr -d '[:space:]' || true; }
sig=$(cert "$AAB"); [ -n "$sig" ] || die "AAB не підписано"
prev=$(ls -t release/tepera-*.aab 2>/dev/null | grep -vF "tepera-$NEW-" | head -1 || true)
if [ -z "$prev" ]; then signed="підписано; порівняти нема з чим"
elif [ "$(cert "$prev")" = "$sig" ]; then signed="той самий, що в $(basename "$prev")"
else die "підпис не такий, як у $(basename "$prev"): Play цю збірку не прийме"; fi

mkdir -p release; OUT=release/tepera-$NEW-$CODE.aab; cp "$AAB" "$OUT"
git tag -a "v$NEW" -m "Tepera $NEW ($CODE)"
git push --quiet origin "$BRANCH" "refs/tags/v$NEW" || { git tag -d "v$NEW" >/dev/null; die "AAB готовий ($OUT), але push не пройшов. Запусти ще раз"; }

echo
echo "ГОТОВО: $OUT ($(($(wc -c < "$OUT") / 1048576)) МБ)"
echo "Версія $NEW, номер $CODE, тег v$NEW на $(git rev-parse --short HEAD). Підпис: $signed. Тести: $tested"
[ "$analytics" = 1 ] || echo "УВАГА: зібрано без posthog.apiKey у local.properties, аналітика вимкнена."
git diff --quiet "$TAG" HEAD -- app/src/main/java/com/serkodesign/tepera/data/local/AppDatabase.kt app/schemas \
  || echo "УВАГА: від $TAG змінилась база. До завантаження в Play прожени MigrationTest на пристрої."
