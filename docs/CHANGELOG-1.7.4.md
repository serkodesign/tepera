# Tepera 1.7.4 (versionCode 80) — flavor `production`, гілка `tepera-1.x-restructured`

Збірка: `bundleProductionRelease` (копія: `release/tepera-1.7.4-80.aab`). Нотатки — відносно 1.7.3.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- The feed apps card is now one button: tap anywhere on it to choose your feed apps and set them up
- "Usually by this time" is more accurate: short visits are counted in full, and apps open at the same time aren't counted twice

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Картка застосунків-стрічок тепер одна кнопка: торкніться будь-де, щоб обрати стрічки й налаштувати їх
- «Зазвичай до цього часу» рахується точніше: короткі відкриття враховуються повністю, а одночасні застосунки не рахуються двічі

## Технічно
- `FeedAppsSection`: замість шестерні «Налаштувати» / «Set» із шевроном; прямого переходу з картки до `FeedOpeningScreen` нема.
  Англійський заголовок цього екрана — «Feed settings».
- `PatternRepository.minutesByHour`: мілісекунди складаються по годинах і округлюються раз; сеанси, що накладаються, зливаються.
  Те саме число бере погодинний графік у «Статистиці», тож значення там можуть трохи змінитись.
- База, дозволи, маніфест, служба Спеціальних можливостей і події аналітики без змін.
- Зібрано без `posthog.apiKey` (рішення власника 30.12.2026): віддалена аналітика в цій збірці вимкнена.

## Що не перевірено
- Release-AAB (R8) на пристрої.
- На телефоні: англійські тексти, світла тема, TalkBack на картці; «зазвичай» у порівнянні з Online на справжніх даних.
