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
L=/x/app/src/main/java/com/serkodesign/tepera
e ask  'нова бібліотека'          '/x/app/build.gradle.kts' 'a' '    implementation(\"x:y:1\")'
e ask  'testImplementation'       '/x/app/build.gradle.kts' 'a' 'testImplementation(\"x:y:1\")'
e ask  'версія плагіна'           '/x/build.gradle.kts' 'version \"9.2.1\" apply' 'version \"9.3.0\" apply'
e ask  'Gradle wrapper'           '/x/gradle/wrapper/gradle-wrapper.properties' a b
e ask  'gradle.properties'        'D:\\t\\gradle.properties' a b
e ask  'версія бази'              "$L/data/local/AppDatabase.kt" 24 25
e ask  'міграції'                 "$L/data/local/Migrations.kt" a b
e ask  'entity'                   "$L/data/local/entity/RiskWindowEntity.kt" a b
e pass 'DAO'                      "$L/data/local/dao/RiskDao.kt" a b
e ask  'події аналітики'          "$L/analytics/AnalyticsEvent.kt" a b
e ask  'політика'                 '/x/docs/privacy-policy.md' a b
e ask  'CNAME'                    '/x/docs/CNAME' a b
e ask  'декларація для Play'      '/x/docs/play-accessibility-declaration.md' a b
e ask  'рішення'                  '/x/docs/DECISIONS-Tepera.md' a b
e pass 'RESTRUCTURE'              '/x/docs/RESTRUCTURE.md' a b
e pass 'нотатки версії'           '/x/docs/CHANGELOG-1.6.8.md' a b
e ask  'текст розкриття'          '/x/app/src/main/res/values-uk/strings.xml' '<string name=\"a11y_disclosure_not\">a' b
e pass 'звичайний рядок'          '/x/app/src/main/res/values-uk/strings.xml' '<string name=\"home_title\">a' b
e ask  'агент рев’юер'            '/x/.claude/agents/reviewer.md' a b
e ask  'автозбірка'               '/x/.github/workflows/android.yml' a b
b ask  'злиття через gh'          'gh pr merge 5 --merge'
b ask  'gh api із записом'        'gh api -X PATCH repos/a/b -f private=true'
b pass 'gh api читання'           'gh api repos/a/b/commits/x/check-runs --jq .total_count'
b ask  'перехід у main і злиття'  'git switch main && git merge ds/x && git push'
b pass 'перехід у main без змін'  'git switch main'
b pass 'злиття main у гілку'      'git merge origin/main'
b ask  'reset --hard'             'git reset --hard origin/main'
b pass 'reset --soft'             'git reset --soft HEAD~1'
b ask  'git clean'                'git clean -fd'
b ask  'скинути всі зміни'        'git checkout -- .'
b ask  'git restore .'            'git restore .'
b ask  'stash drop'               'git stash drop'
b ask  'видалення гілки'          'git branch -D feature/x'
b ask  'видалення гілки origin'   'git push origin --delete release/1.0.5'
b ask  'видалення через двокрапку' 'git push origin :release/1.0.5'
b ask  'adb uninstall'            'adb uninstall com.serkodesign.tepera'
b ask  'adb, повний шлях'         '~/Library/Android/sdk/platform-tools/adb -s X shell pm clear com.serkodesign.tepera'
b ask  'gradle uninstall'         'sh gradlew uninstallBetaDebug'
b pass 'adb install'              'adb install -r app.apk'
b ask  'sed по політиці'          "sed -i 's/a/b/' docs/privacy-policy.md"
b ask  'sed по міграціях'         "sed -i 's/a/b/' app/src/main/java/com/serkodesign/tepera/data/local/Migrations.kt"
b pass 'пошук у політиці'         'grep -n x docs/privacy-policy.md 2>/dev/null'
b pass 'git log'                  'git log --oneline -5 && git branch -a && git branch --show-current'
b pass 'новий тег'                'git tag v1.6.9 && git push origin v1.6.9'
if [ "$(git branch --show-current 2>/dev/null)" != main ]; then
  b pass 'push робочої гілки'     'git commit -m \"main fix\" && git push -u origin tepera-1.x-restructured'
  b pass 'звичайний push'         'git push 2>&1 | tail -2'
fi
[ $fail -eq 0 ] && echo "OK: $n перевірок"
exit $fail
