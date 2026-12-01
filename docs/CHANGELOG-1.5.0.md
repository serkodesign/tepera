# Tepera 1.5.0 (versionCode 62) — flavor `beta`, build: `:app:bundleBetaRelease` (copy: `release/tepera-1.5.0-62.aab`)

`versionName` без суфікса `-beta`. Підписано upload-ключем (CN=Serhii, SHA-256 C6:BB:72:F3…66:86).

## What's new (EN) — Play "Release notes", ≤ 500 characters
- Faster start: pick your scrolling hours first (several at once, or any custom time), then grant access
- Clearer permission steps, and you can skip any of them
- Tip cards stand out and appear one at a time
- Optional quiet reminder about your hour the next day
- Home: "usually" on its own line, more room under section titles

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Швидший старт: спершу обери години скролінгу (кілька одразу або будь-який свій час), потім надай доступ
- Зрозуміліші кроки з дозволами, будь-який можна пропустити
- Картки-підказки помітніші й з'являються по одній
- Необов'язкове тихе нагадування про твою годину наступного дня
- Головна: «зазвичай» на окремому рядку, більше місця під заголовками розділів

## Технічно
- Онбординг: Вітання → Години → Доступ до статистики → Стрічки → Спеціальні можливості → Головна (раніше години були останніми). Деталі й рішення — `CLAUDE.md`, розділ «Онбординг режиму годин… 01.12.2026».
- Нагадування на 2-й день (`Day2ReminderWorker`): одне, не шлеться, якщо службу доступності ввімкнено чи застосунок сьогодні відкривали; дозвіл на сповіщення (Android 13+) просимо з поясненням.
- Нові події аналітики (наявні ключі білого списку): `onboarding_access_skipped`, `onboarding_hours_chosen`, `a11y_disclosure_answered`, `day2_reminder_shown`; крок `HOURS`.
- Розкриття Спеціальних можливостей скорочено (Берсерк у тексті лишився); `docs/play-accessibility-declaration.md` оновлено, відео для Play НЕ перезнімали.
- Тест: юніт-тести проходять; на Huawei P9 (Android 8) debug-збірка. **На пристрої з release-AAB (R8) не запускалось; запит сповіщень на Android 13+ наживо не перевірено; TalkBack для перемикачів годин не робили.**
