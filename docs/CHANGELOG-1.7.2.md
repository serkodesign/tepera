# Tepera 1.7.2 (versionCode 78) — flavor `production`, гілка `tepera-1.x-restructured`

Збірка: `bundleProductionRelease` (копія: `release/tepera-1.7.2-78.aab`). Нотатки — відносно 1.7.1.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- "I need to reply to a message" is now on the first sheet over a feed, not only next to a puzzle
- The short opening timer stays on screen while you are in the feed, including after the Back gesture
- Leave the feed or lock the screen for up to 30 seconds and the 2-minute countdown waits for you

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- «Треба відповісти на повідомлення» тепер є на першому листі поверх стрічки, а не лише біля задачки
- Таймер короткого відкриття лишається на екрані, поки ви в стрічці, зокрема після жесту «назад»
- Вийшли чи заблокували екран не довше ніж на 30 с: відлік 2 хвилин вас чекає

## Технічно
- `SoftExitController`: системні панелі не ховають таймер; `SoftExitSession.pauseCountdown` зсуває строк короткого відкриття на перерву.
- «Перегляд вікон (тест)»: рядок із причиною, чому лист зараз не з'явиться (`SheetDiagnosis`).
- База, дозволи, маніфест і аналітика без змін.
- Зібрано без `posthog.apiKey` (рішення власника 27.12.2026): віддалена аналітика в цій збірці вимкнена.

## Що не перевірено
- Release-AAB (R8) на пристрої.
- Таймер (жест «назад», пауза, блокування) і кнопка на першому листі на телефоні.
- Причина зникнення таймера після «назад» — припущення з коду.
