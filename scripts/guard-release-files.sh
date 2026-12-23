#!/usr/bin/env bash
# PreToolUse hook: питає згоду власника перед змінами маніфесту, служби Спеціальних можливостей, підпису, push у main
# та самих запобіжників. Нічого не змінює; без jq, працює в bash на Mac і в Git Bash на Windows.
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
GUARDS='\.claude/settings(\.local)?\.json|guard-release-files|session-sync\.sh'
BUILD='\.gradle\.kts'
# Що в build.gradle.kts потребує згоди. Зміна versionCode/versionName проходить без запитання.
BUILD_RISK='signingConfig|storeFile|storePassword|keyAlias|keyPassword|keystoreProperties|applicationId|targetSdk|minSdk|GATE_ACCESSIBILITY|manifest\.srcFile'

M_MANIFEST='Tepera: зміна маніфесту або служби Спеціальних можливостей. Це може вплинути на перевірку в Google Play.'
M_SECRETS='Tepera: ключі або підпис застосунку.'
M_BUILD='Tepera: зміна підпису, applicationId, SDK або прапорця служби в Gradle.'
M_GUARDS='Tepera: зміна самих запобіжників Claude Code.'
M_PUSH='Tepera: push у main або з force. main публікує сайт і політику.'

has() { printf '%s' "$1" | grep -qiE "$2"; }

tool=$(field tool_name | head -1)
case "$tool" in
  Edit|Write)
    path=$(field file_path | head -1 | sed 's/\\\\/\//g')
    has "$path" "($MANIFEST)\$" && ask "$M_MANIFEST"
    has "$path" "$SECRETS" && ask "$M_SECRETS"
    has "$path" "$GUARDS" && ask "$M_GUARDS"
    if has "$path" "$BUILD\$"; then
      [ "$tool" = Write ] && ask "$M_BUILD"
      has "$(field old_string; field new_string)" "$BUILD_RISK" && ask "$M_BUILD"
    fi
    ;;
  Bash|PowerShell)
    cmd=$(field command | head -1 | sed 's/\\\\/\//g')
    # Ключі: навіть читання через термінал.
    has "$cmd" "$SECRETS|keytool|jarsigner|apksigner" && ask "$M_SECRETS"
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
      has "$clean" "$BUILD" && ask "$M_BUILD"
    fi
    ;;
esac
exit 0
