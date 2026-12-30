# Tepera 1.7.3 (versionCode 79) — flavor `production`, гілка `tepera-1.x-restructured`

Збірка: `bundleProductionRelease` (копія: `release/tepera-1.7.3-79.aab`). Нотатки — відносно 1.7.2.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- Tap "Online today" to see your day: a timeline, breaks and what's usual for you by this time
- "Delayed apps" now suggests apps you often open in the evening
- Feed apps have a settings button right on the first tab
- "I need to reply to a message" appears when opening the feed for 5 minutes takes a puzzle
- The timeline fills in by actual minutes, and "usual by this time" no longer counts the night
- The app icon fits round shapes better

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Торкніться «Online сьогодні», щоб побачити свій день: хронологію, паузи й скільки зазвичай до цього часу
- «Затримки» пропонують застосунки, які ви часто відкриваєте ввечері
- Налаштування застосунків-стрічок — одразу на першій вкладці
- «Треба відповісти» є тоді, коли «5 хв» коштують задачку
- Хронологія заповнюється за хвилинами, а «зазвичай» більше не враховує ніч
- Іконка краще вписується в коло

## Технічно
- Новий екран `TodayScreen`; `GateSuggestionProvider` рахує рекомендовані з системної історії за 9 днів на телефоні, нічого не зберігає.
- `EdgeTimerView`: поява таймера короткого відкриття (`EdgeTimerMotion`). Перша вкладка: однакові відступи заголовків.
- База, дозволи, маніфест і аналітика без змін.
- Зібрано без `posthog.apiKey` (рішення власника 30.12.2026): віддалена аналітика в цій збірці вимкнена.

## Що не перевірено
- Release-AAB (R8) на пристрої.
- На телефоні: рух таймера, «Рекомендовані» з даними, перекриття іконок-стрічок, нова іконка застосунку, англійська.
- «Відкрити на 5 хв» із чату, відкритого зі сповіщення: чи лишається чат.
