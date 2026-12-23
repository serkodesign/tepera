#!/usr/bin/env bash
# Перевіряє guard-release-files.sh на прикладах. Файлів проєкту не чіпає.
cd "$(dirname "$0")" || exit 1
fail=0; n=0
t() { # очікування (ask|pass), опис, JSON
  out=$(printf '%s' "$3" | bash ./guard-release-files.sh); code=$?
  case "$out" in *'"permissionDecision":"ask"'*) got=ask ;; '') got=pass ;; *) got=bad ;; esac
  [ $code -eq 0 ] || got="exit$code"
  n=$((n+1)); [ "$got" = "$1" ] || { echo "ПОМИЛКА: $2 — очікував $1, отримав $got"; fail=1; }
}
e() { t "$1" "$2" "{\"cwd\":\"/x/keystore/tepera\",\"tool_name\":\"Edit\",\"tool_input\":{\"file_path\":\"$3\",\"old_string\":\"$4\",\"new_string\":\"$5\"}}"; }
b() { t "$1" "$2" "{\"tool_name\":\"${4:-Bash}\",\"tool_input\":{\"command\":\"$3\",\"description\":\"x\"}}"; }

e ask  'маніфест main (Mac)'      '/Users/a/tepera/app/src/main/AndroidManifest.xml' a b
e ask  'маніфест full (Windows)'  'D:\\Android app\\Tepera\\app\\src\\full\\AndroidManifest.xml' a b
e ask  'конфіг служби'            '/x/app/src/full/res/xml/gate_accessibility_service.xml' a b
e ask  'key.properties'           '/x/key.properties' a b
e ask  'keystore, Windows-шлях'   'D:\\t\\keystore\\pass.txt' a b
e ask  'сам hook'                 '/x/scripts/guard-release-files.sh' a b
e ask  'settings.json, Windows'   'D:\\t\\.claude\\settings.json' a b
e ask  'підпис у Gradle'          '/x/app/build.gradle.kts' 'a' '\n    signingConfig = \"x\"'
e ask  'targetSdk'                '/x/app/build.gradle.kts' 'targetSdk = 36' 'targetSdk = 37'
e pass 'versionCode'              '/x/app/build.gradle.kts' 'versionName = \"1.6.8\"\n versionCode = 73' 'versionName = \"1.6.9\"\n versionCode = 74'
e pass 'звичайний Kotlin'         '/x/app/src/main/java/A.kt' 'AndroidManifest.xml' 'signingConfig'
t ask  'Write у build.gradle.kts' '{"tool_name":"Write","tool_input":{"file_path":"/x/build.gradle.kts","content":"a"}}'
t pass 'Write у md'               '{"tool_name":"Write","tool_input":{"file_path":"/x/docs/a.md","content":"AndroidManifest.xml > key.properties"}}'
t ask  'JSON із пробілами'        '{ "tool_name": "Write", "tool_input": { "file_path": "/x/AndroidManifest.xml", "content": "a" } }'
b ask  'sed -i маніфест'          "sed -i '' 's/a/b/' app/src/main/AndroidManifest.xml"
b ask  'перенаправлення'          'echo x > app/src/full/AndroidManifest.xml'
b ask  'git checkout маніфесту'   'git checkout main -- app/src/main/AndroidManifest.xml'
b ask  'python у Gradle'          "python3 -c \\\"open('app/build.gradle.kts','w')\\\""
b ask  'cat ключів'               'cat key.properties'
b ask  'PowerShell Set-Content'   'Set-Content app\\src\\main\\AndroidManifest.xml x' PowerShell
b pass 'читання маніфесту'        'grep -n permission app/src/main/AndroidManifest.xml 2>/dev/null'
b pass 'git diff маніфесту'       'git diff app/src/main/AndroidManifest.xml 2>&1 | head'
b pass 'збірка'                   'sh gradlew testBetaDebugUnitTest compileProductionDebugKotlin assembleBetaDebug 2>&1 | tail -5'
b pass 'коміт'                    'git add -u && git commit -m \"x\"'
b ask  'push у main'              'git push origin main'
b ask  'push HEAD:main'           'git add -u && git push origin HEAD:main'
b ask  'push --force'             'git push --force-with-lease'
b ask  'push -f'                  'git push -f origin feature/x'
if [ "$(git branch --show-current 2>/dev/null)" != main ]; then
  b pass 'push робочої гілки'     'git commit -m \"main fix\" && git push -u origin tepera-1.x-restructured'
  b pass 'звичайний push'         'git push 2>&1 | tail -2'
fi
[ $fail -eq 0 ] && echo "OK: $n перевірок"
exit $fail
