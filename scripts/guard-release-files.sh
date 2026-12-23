#!/usr/bin/env bash
# PreToolUse hook: питає згоду власника перед діями зі списку «Спершу спитай власника» в CLAUDE.md: маніфест і служба
# Спеціальних можливостей, підпис, база, залежності, аналітика, політика й сайт, main, незворотні команди, самі запобіжники. Нічого не змінює; без jq, працює в bash на Mac і в Git Bash на Windows.
# Перевірка: bash scripts/guard-release-files.test.sh
export LC_ALL=C
input=$(cat)

# Значення рядкового поля JSON (ще з екрануванням).
field() {
  printf '%s' "$input" | tr '\n' ' ' \
    | grep -oE "\"$1\"[[:space:]]*:[[:space:]]*\"(\\\\.|[^\"\\\\])*\"" \
    | sed -E "s/^\"$1\"[[:space:]]*:[[:space:]]*\"//; s/\"\$//"
}

ask() {
  printf '{"hookSpecificOutput":{"hookEventName":"PreToolUse","permissionDecision":"ask","permissionDecisionReason":"%s"}}\n' "$1"
  exit 0
}

MANIFEST='AndroidManifest\.xml|gate_accessibility_service\.xml'
SECRETS='key\.properties|\.jks|\.keystore|\.p12|keystore/|google-services\.json'
GUARDS='\.claude/settings(\.local)?\.json|\.claude/agents/|guard-release-files|session-sync\.sh|\.github/workflows/'
BUILD='\.gradle\.kts'
GRADLE='gradle-wrapper\.(properties|jar)|gradle\.properties|gradle-daemon-jvm\.properties|libs\.versions\.toml'
DB='data/local/(AppDatabase|Migrations|Converters)\.kt|data/local/entity/|app/schemas/'
DOCS='docs/(CNAME|index\.html|app\.html|privacy-policy\.md|play-[a-z-]+\.md|play-store/|store-listing-[a-z]+\.md|SRS-[^/]*|DECISIONS-[^/]*|VERIFICATION-[^/]*)'
ANALYTICS='tepera/analytics/'
STRINGS='values[a-z-]*/strings\.xml'
DISCLOSURE='a11y_(disclosure|service)_'
# Що в build.gradle.kts потребує згоди. Зміна versionCode/versionName проходить без запитання.
BUILD_RISK='signingConfig|storeFile|storePassword|keyAlias|keyPassword|keystoreProperties|applicationId|targetSdk|minSdk|compileSdk|GATE_ACCESSIBILITY|manifest\.srcFile|POSTHOG|([iI]mplementation|[aA]pi|ksp|compileOnly|platform|id)\(|version[[:space:]]+\\"'

M_MANIFEST='Tepera: зміна маніфесту або служби Спеціальних можливостей. Це може вплинути на перевірку в Google Play.'
M_SECRETS='Tepera: ключі або підпис застосунку.'
M_BUILD='Tepera: зміна підпису, applicationId, SDK, залежностей або версій у Gradle.'
M_GUARDS='Tepera: зміна самих запобіжників Claude Code.'
M_DB='Tepera: схема бази або міграції. У людей реальні дані.'
M_DOCS='Tepera: політика, сайт, тексти для Play або документи рішень.'
M_ANALYTICS='Tepera: події аналітики або дані, що йдуть у мережу.'
M_DISCLOSURE='Tepera: текст розкриття Спеціальних можливостей. Його звіряє Google Play.'
M_MERGE='Tepera: злиття в main або зміна налаштувань репозиторію.'
M_LOSS='Tepera: команда може безповоротно видалити роботу або гілку.'
M_WIPE='Tepera: видалення застосунку або його даних із телефона.'
M_PUSH='Tepera: push у main або з force. main публікує сайт і політику.'

has() { printf '%s' "$1" | grep -qiE "$2"; }

tool=$(field tool_name | head -1)
case "$tool" in
  Edit|Write)
    path=$(field file_path | head -1 | sed 's/\\\\/\//g')
    has "$path" "($MANIFEST)\$" && ask "$M_MANIFEST"
    has "$path" "$SECRETS" && ask "$M_SECRETS"
    has "$path" "$GUARDS" && ask "$M_GUARDS"
    has "$path" "$GRADLE" && ask "$M_BUILD"
    has "$path" "$DB" && ask "$M_DB"
    has "$path" "$DOCS" && ask "$M_DOCS"
    has "$path" "$ANALYTICS" && ask "$M_ANALYTICS"
    if has "$path" "$STRINGS\$"; then
      [ "$tool" = Write ] && ask "$M_DISCLOSURE"
      has "$(field old_string; field new_string)" "$DISCLOSURE" && ask "$M_DISCLOSURE"
    fi
    if has "$path" "$BUILD\$"; then
      [ "$tool" = Write ] && ask "$M_BUILD"
      has "$(field old_string; field new_string)" "$BUILD_RISK" && ask "$M_BUILD"
    fi
    ;;
  Bash|PowerShell)
    cmd=$(field command | head -1 | sed 's/\\\\/\//g')
    # Ключі: навіть читання через термінал.
    has "$cmd" "$SECRETS|keytool|jarsigner|apksigner" && ask "$M_SECRETS"
    GIT='(^|[^[:alnum:]_./-])git([[:space:]]+-[^[:space:]]+([[:space:]]+[^-[:space:]][^[:space:]]*)?)*[[:space:]]+'
    # Телефон.
    has "$cmd" 'adb[^;&|]*[[:space:]](uninstall|pm[[:space:]]+(clear|uninstall))([[:space:]]|$)|gradlew?(\.bat)?[^;&|]*[[:space:]][:a-z]*uninstall' && ask "$M_WIPE"
    # Злиття в main і налаштування GitHub.
    has "$cmd" 'gh[[:space:]]+(pr[[:space:]]+merge|release[[:space:]]+delete|secret[[:space:]]+(set|delete|remove)|repo[[:space:]]+(delete|edit|rename|archive))' && ask "$M_MERGE"
    has "$cmd" 'gh[[:space:]]+api[^;&|]*[[:space:]](-X|--method|-f|-F|--field|--raw-field|--input)' && ask "$M_MERGE"
    if has "$cmd" "$GIT(merge|rebase|cherry-pick|revert|commit|pull|push)"; then
      has "$cmd" "$GIT(switch|checkout)([[:space:]]+-[^[:space:]]+)*[[:space:]]+main([[:space:]]|[;&|]|\$)" && ask "$M_MERGE"
    fi
    if has "$cmd" "$GIT(merge|rebase|cherry-pick|commit)"; then
      [ "$(git branch --show-current 2>/dev/null)" = main ] && ask "$M_MERGE"
    fi
    # Втрата роботи.
    has "$cmd" "$GIT(reset[^;&|]*--hard|clean[^;&|]*[[:space:]](-[a-z]*f|--force)|stash[[:space:]]+(drop|clear)|branch[^;&|]*[[:space:]](-[a-z]*d|--delete)|(tag)[^;&|]*[[:space:]](-d|--delete)|(restore|checkout)([[:space:]]+--?[^[:space:]]*)*[[:space:]]+\.([[:space:]]|\$)|filter-branch|filter-repo)" && ask "$M_LOSS"
    has "$cmd" "${GIT}push[^;&|]*[[:space:]](--delete|-d|--prune|:[^[:space:]]+)" && ask "$M_LOSS"
    # Push робочих гілок вільний; main і force — за згодою.
    if has "$cmd" 'git([[:space:]]+-[^[:space:]]+([[:space:]]+[^-[:space:]][^[:space:]]*)?)*[[:space:]]+push'; then
      push=$(printf '%s' "$cmd" | grep -oE 'push[^;&|]*' | head -1)
      has "$push" '(^|[[:space:]:/+])main([[:space:]]|$)|--force|--mirror|--all|[[:space:]]-[a-z]*f([[:space:]]|$)|[[:space:]]\+' && ask "$M_PUSH"
      [ "$(git branch --show-current 2>/dev/null)" = main ] && ask "$M_PUSH"
    fi
    # Решта: лише команди, схожі на запис. Перенаправлення на кшталт 2>&1 і >/dev/null не рахуються.
    clean=$(printf '%s' "$cmd" | sed -E 's/[0-9&]*>&[0-9]//g; s#[0-9&]*>>?[[:space:]]*(/dev/null|\$null)##g')
    WRITE='>|(sed|perl)[^|;]*[[:space:]]-[a-z]*i|(^|[^a-z])(tee|mv|cp|rm|ln|patch|truncate|python3?|node|ruby)[[:space:]]|git[[:space:]]+(checkout|restore|apply|rm|mv)|(Set|Add|Clear)-Content|Out-File|(Copy|Move|Remove|Rename|New)-Item|WriteAllText'
    if has "$clean" "$WRITE"; then
      has "$clean" "$MANIFEST" && ask "$M_MANIFEST"
      has "$clean" "$GUARDS" && ask "$M_GUARDS"
      has "$clean" "$BUILD|$GRADLE" && ask "$M_BUILD"
      has "$clean" "$DB" && ask "$M_DB"
      has "$clean" "$DOCS" && ask "$M_DOCS"
      has "$clean" "$ANALYTICS" && ask "$M_ANALYTICS"
      has "$clean" "$STRINGS" && ask "$M_DISCLOSURE"
    fi
    ;;
esac
exit 0
