#!/usr/bin/env bash
# PreToolUse hook: питає згоду власника перед ризикованими діями. Загальні правила (main, незворотні команди, ключі, самі запобіжники) —
# тут, файли конкретного проєкту — у .claude/protected.sh. Нічого не змінює; без jq, bash на Mac і Git Bash на Windows.
# Це страховка від випадковості, а не захист від зловмисника: скрипт, що сам пише у файл, вона не побачить.
export LC_ALL=C
input=$(cat)

# Значення рядкового поля JSON (ще з екрануванням).
field() {
  printf '%s' "$input" | tr '\n' ' ' \
    | grep -oE "\"$1\"[[:space:]]*:[[:space:]]*\"(\\\\.|[^\"\\\\])*\"" \
    | sed -E "s/^\"$1\"[[:space:]]*:[[:space:]]*\"//; s/\"\$//" | head -1
}
# Знімає екранування JSON.
decode() {
  awk '{ gsub(/\\\\/,"\001"); gsub(/\\[nr]/,"\n"); gsub(/\\t/," "); gsub(/\\"/,"\""); gsub(/\\u0026/,"\\&"); gsub(/\\u003[eE]/,">"); gsub(/\\u003[cC]/,"<"); gsub(/\001/,"\\"); print }'
}
ask() {
  printf '{"hookSpecificOutput":{"hookEventName":"PreToolUse","permissionDecision":"ask","permissionDecisionReason":"%s"}}\n' "$1"
  exit 0
}
has() { printf '%s\n' "$1" | grep -qiE -- "$2"; }
hasc() { printf '%s\n' "$1" | grep -qE -- "$2"; }

. "$(dirname "$0")/protected.sh"

M_SECRETS='Ключі, паролі або підпис.'
M_MAIN='Зміна main або налаштувань репозиторію.'
M_FORCE='Push з force переписує історію.'
M_LOSS='Команда може безповоротно видалити роботу або гілку.'
M_WIPE='Видалення застосунку або його даних із пристрою.'

# Захищені шляхи: спільні для Edit/Write і термінала.
check_path() {
  has "$1" "$SECRETS" && ask "$M_SECRETS"
  while IFS='	' read -r re msg; do
    [ -n "$re" ] && has "$1" "$re" && ask "$msg"
  done <<EOF
$PROTECTED
EOF
}
# Рядок із LINES, що стосується файлу $1: ставить risk і msg.
line_rule() {
  while IFS='	' read -r file risk msg; do
    [ -n "$file" ] && has "$1" "$file" && return 0
  done <<EOF
$LINES
EOF
  return 1
}

tool=$(field tool_name)
case "$tool" in
  Edit|Write)
    path=$(field file_path | decode | tr '\\' '/')
    check_path "$path"
    line_rule "$path" || exit 0
    [ "$tool" = Write ] && ask "$msg"
    old=$(field old_string | decode)
    hasc "$old
$(field new_string | decode)" "$risk" && ask "$msg"
    # Короткий фрагмент без ключа: дивимось, у якому рядку файлу він стоїть. Пошкоджений символ зіставити неможливо — питаємо.
    case "$old" in *$'\357\277\275'*) ask "$msg" ;; esac
    if [ -n "$old" ] && [ -f "$path" ]; then
      grep -E -- "$risk" "$path" | grep -qF -- "$old" && ask "$msg"
    fi
    ;;
  Bash|PowerShell)
    # 1) Прибираємо тексти комітів. 2) Знімаємо лапки. 3) Кожна окрема команда — у свій рядок.
    cmd=$(field command | decode | awk '
      skip != "" { t=$0; gsub(/^[ \t]+|[ \t]+$/,"",t); if (t==skip) skip=""; next }
      { if ($0 ~ /(git .*commit|git .*tag|gh .*pr (create|comment|edit)|gh .*issue)/ && match($0,/<<-?[ ]*["\047]?[A-Za-z_]+/)) {
          d=substr($0,RSTART,RLENGTH); gsub(/[^A-Za-z_]/,"",d); skip=d; sub(/<<-?[ ]*["\047]?[A-Za-z_]+["\047]?/,"") }
        all = all $0 "\n" }
      END {
        while (match(all, /[ ](-[a-z]*m|--message|--body|--title)[ =]("[^"`$]*"|\047[^\047]*\047)/)) all=substr(all,1,RSTART-1) " MSG" substr(all,RSTART+RLENGTH)
        gsub(/\\\n/," ",all); gsub(/["\047]/,"",all); gsub(/\\/,"/",all)
        gsub(/[0-9&]*>&[0-9-]/,"",all); gsub(/[0-9&]*>>?[ ]*(\/dev\/null|\$null)/,"",all); gsub(/&>/,">",all)
        gsub(/[;&|]+/,"\n",all); printf "%s", all }')

    # Перевірка, чи файл є, вмісту не показує.
    has "$(printf '%s\n' "$cmd" | grep -vE '^[[:space:]]*(ls|test|\[|stat|git[[:space:]]+check-ignore)[[:space:]][^>$`(]*$')" "$SECRETS|keytool|jarsigner|apksigner" && ask "$M_SECRETS"
    has "$cmd" 'adb(\.exe)?[[:space:]].*(uninstall|pm[[:space:]]+(clear|uninstall))([[:space:]]|$)|gradlew?(\.bat)?[[:space:]].*uninstall' && ask "$M_WIPE"
    has "$cmd" 'gh[[:space:]](.*[[:space:]])?(pr[[:space:]]+merge|release[[:space:]]+delete|secret[[:space:]]+(set|delete|remove)|repo[[:space:]]+(delete|edit|rename|archive))' && ask "$M_MAIN"
    has "$cmd" 'gh[[:space:]](.*[[:space:]])?api[[:space:]].*(-X|--method|-f|--field|--raw-field|--input)' && ask "$M_MAIN"

    # Git: лишаємо рядки з git і прибираємо глобальні параметри (git -C шлях …), щоб далі йшла сама дія.
    git=$(printf '%s\n' "$cmd" | grep -E '(^|[[:space:](/])git(\.exe)?[[:space:]]' | sed -E 's/^(.*[[:space:](\/])?git(\.exe)?[[:space:]]+//; :a
s/^(-[cC]|--git-dir|--work-tree)[[:space:]]+[^[:space:]]+[[:space:]]+//; ta
s/^-[^[:space:]]+[[:space:]]+//; ta')
    if [ -n "$git" ]; then
      push=$(printf '%s\n' "$git" | grep -E '^push')
      hasc "$push" '[[:space:]](\+?|[^[:space:]]*:)(refs/heads/)?main([[:space:])]|$)|--mirror|--all' && ask "$M_MAIN"
      hasc "$push" '--force|[[:space:]]-[a-zA-Z]*f([[:space:]]|$)|[[:space:]]\+' && ask "$M_FORCE"
      hasc "$push" '--delete|--prune|[[:space:]]-d([[:space:]]|$)|[[:space:]]:[^[:space:]]' && ask "$M_LOSS"
      hasc "$git" '^branch[[:space:]].*(-f|-M|--force)[[:space:]].*main|^fetch[[:space:]].*:(refs/heads/)?main([[:space:]]|$)|^update-ref' && ask "$M_MAIN"
      CHANGE='^(merge|rebase|cherry-pick|revert|commit|pull|push|reset|am)([[:space:]]|$)'
      if hasc "$git" "$CHANGE"; then
        hasc "$git" '^(switch|checkout)([[:space:]]+-[^[:space:]]+)*[[:space:]]+main([[:space:])]|$)' && ask "$M_MAIN"
        [ "$(git branch --show-current 2>/dev/null)" = main ] && hasc "$git" '^(merge|rebase|cherry-pick|revert|commit|push|reset|am)([[:space:]]|$)' && ask "$M_MAIN"
      fi
      hasc "$git" '^reset[[:space:]].*--(hard|merge|keep)|^clean[[:space:]].*(-[a-zA-Z]*f|--force)|^stash[[:space:]]+(drop|clear)|^branch[[:space:]].*(-[a-zA-Z]*D|--delete.*--force)|^tag[[:space:]].*(-d|--delete)|^(filter-branch|filter-repo)|^(switch|checkout)[[:space:]].*(-f|--force|--discard-changes)([[:space:]]|$)|^worktree[[:space:]]+remove' && ask "$M_LOSS"
      # git restore --staged лише знімає з індексу, файлів не чіпає.
      printf '%s\n' "$git" | grep -E '^(restore|checkout)[[:space:]]' | grep -vE '^restore[[:space:]].*(--staged|-S)' \
        | grep -qE '[[:space:]](\.|\./|:/|\*)([[:space:]]|$)' && ask "$M_LOSS"
      hasc "$git" '^apply[[:space:]]|^am([[:space:]]|$)' && ! hasc "$git" '^apply[[:space:]].*--(check|stat)' && ask 'Патч може змінити захищені файли.'
    fi

    # Куди команда пише. Рядок: дія, табуляція, шлях. Після cd додаємо й шлях із текою.
    targets=$(printf '%s\n' "$cmd" | awk '
      function out(op,p) { gsub(/[()]/,"",p); if (p=="") return; print op "\t" p; if (dir!="" && p !~ /^[\/~]/) print op "\t" dir "/" p }
      {
        n=split($0,w,/[ \t]+/); s=1; while (s<=n && (w[s]=="" || w[s] ~ /^(\(|sudo|time|env|then|do|else|xargs|[A-Z_]+=.*)$/)) s++
        c=w[s]; gsub(/^\(+/,"",c); sub(/^.*\//,"",c); lc=tolower(c)
        if (c=="cd" || c=="pushd") { d=w[s+1]; if (d ~ /^[\/~]/ || dir=="") dir=d; else dir=dir "/" d; sub(/\/$/,"",dir); next }
        line=$0; while (match(line,/>>?[ ]*[^ \t>]+/)) { t=substr(line,RSTART,RLENGTH); sub(/^>+[ ]*/,"",t); out("redir",t); line=substr(line,RSTART+RLENGTH) }
        if (c=="git") { while (s<n && w[s+1] ~ /^-/) s+= (w[s+1] ~ /^-[cC]$/ ? 2 : 1); g=w[s+1]; if (g ~ /^(checkout|restore|rm|mv)$/ && $0 !~ /restore .*(--staged|-S)/ && $0 !~ /rm .*--cached/) for(i=s+2;i<=n;i++) if (w[i] !~ /^-/) out("git",w[i]); next }
        if (c ~ /^(cp|ln|install|rsync)$/ || lc=="copy-item") { out("copy",w[n]==""?w[n-1]:w[n]); next }
        if (c ~ /^(curl|wget)$/) { for(i=s+1;i<n;i++) if (w[i] ~ /^(-[a-zA-Z]*[oO]|--output(-document)?)$/) out("copy",w[i+1]); next }
        inplace=0; if (c ~ /^(sed|gsed|perl)$/) for(i=s+1;i<=n;i++) if (w[i] ~ /^(-[a-zA-Z]*i|--in-place)/) inplace=1
        if (inplace || c ~ /^(mv|rm|rmdir|unlink|tee|truncate|patch|dd|shred)$/ || lc ~ /^(set|add|clear)-content$|^out-file$|^(move|remove|rename|new)-item$/)
          for(i=s+1;i<=n;i++) if (w[i] !~ /^-/) { sub(/^of=/,"",w[i]); out("write",w[i]) }
        if (c=="find" && $0 ~ /-delete|-exec/) for(i=s+1;i<=n && w[i] !~ /^-/;i++) out("write",w[i])
      }')
    # Код, переданий інтерпретатору рядком, розібрати неможливо: захищений шлях у ньому — привід спитати.
    if has "$cmd" '(^|[[:space:]/])(python3?|py|node|ruby|perl|pwsh)[[:space:]]+(-[a-z]*[ce]([[:space:]]|$)|-([[:space:]]|$)|<<)|WriteAllText'; then
      targets="$targets
code	$(printf '%s' "$cmd" | tr '\n' ' ')"
    fi
    if [ -n "$targets" ]; then
      check_path "$(printf '%s\n' "$targets" | cut -f2-)"
      line_rule "$(printf '%s\n' "$targets" | cut -f2- | tr '\n' ' ')" && ask "$msg"
      dirs=$(printf '%s\n' "$targets" | grep -E '^(write|git)' | cut -f2-)
      [ -n "$dirs" ] && hasc "$dirs" "$DIRS" && ask "$M_LOSS"
    fi
    ;;
esac
exit 0
