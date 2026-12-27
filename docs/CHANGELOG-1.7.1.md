# Tepera 1.7.1 (versionCode 76) — flavor `production`, гілка `tepera-1.x-restructured`

Збірка: `bundleProductionRelease` (копія: `release/tepera-1.7.1-76.aab`). Нотатки — відносно 1.6.8: 1.7.0 у Play не завантажувалась.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- Need to reply to a message? Open the feed for 2 minutes without a puzzle, with a quiet timer at the screen edge
- Instead of "Why are you opening it?" a simple question: "Need something in this app?"
- New message after you tap "Leave": how long you stayed
- That message no longer counts time with the screen locked
- Refreshed look: colors, corners, buttons
- Small fixes to the reminder over feeds

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Треба відповісти на повідомлення? Стрічка відкриється на 2 хв без задачки, з тихим таймером на краю екрана
- Замість «Для чого ти відкриваєш?» просте «Є справа в …?»
- Нова плашка після «Вийти»: скільки часу минуло в стрічці
- У цій плашці час із заблокованим екраном не враховується
- Оновлений вигляд: кольори, заокруглення, кнопки
- Дрібні виправлення нагадування поверх стрічок

## Технічно
- Після блокування екрана нагадування переплановується (`SoftExitController.deadlinePending`): раніше таймер міг стояти на 0:00.
- Решта — як у `CHANGELOG-1.7.0.md`.
- Тексти для Play: політика приватності, лістинг (uk/en), декларація Спеціальних можливостей.

## Що не перевірено
- Release-AAB (R8) на пристрої; виправлення таймера й шторка на телефоні.
- Скриншоти й відео в Play показують стару структуру.
