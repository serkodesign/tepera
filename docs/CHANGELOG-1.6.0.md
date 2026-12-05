# Tepera 1.6.0-beta (versionCode 65) — flavor `beta`, гілка `tepera-1.x-restructured`

Збірка: `:app:bundleBetaRelease` (копія: `release/tepera-1.6.0-beta-65.aab`). Нотатки — відносно 1.5.2.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- New layout with four tabs: Feeds and hours, Delays, Statistics, Settings
- The activity diary, categories, timer and activity widgets are removed; old entries stay in your backup
- Scrolling-hours heat map has a new look
- Pauses widget shows how many pauses and the longest one
- Knowledge base rewritten

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Нова структура з чотирьох вкладок: Стрічки й години, Затримки, Статистика, Налаштування
- Щоденник активностей, категорії, таймер і віджети активностей прибрано; старі записи лишаються в копії даних
- Нова теплова карта годин скролінгу
- Віджет пауз показує кількість і найдовшу
- Оновлена база знань

## Технічно
- Перебудова структури: `docs/RESTRUCTURE.md`. Flavor `standard` видалено.
- Пропозиція оновитись і запит оцінки — на першій вкладці (оцінка з 3-го дня).
- Видалені віджети, плитка швидких налаштувань і ярлик «Щоденник» зникнуть у тестувальників після оновлення.
- Тест: юніт-тести beta проходять, підпис бандла перевірено; debug-збірка на Huawei P9 (Android 8, темна тема).
  **Release-AAB (R8) на пристрої не запускався.** Світла тема, англійська, віджети й лист поверх стрічки не перевірені.
- Відео Спеціальних можливостей, опис і скриншоти в Play не оновлені.
