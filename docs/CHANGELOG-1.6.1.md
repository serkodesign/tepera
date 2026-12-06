# Tepera 1.6.1 (versionCode 66) — flavor `production`, гілка `tepera-1.x`

Збірка: `:app:bundleProductionRelease` (копія: `release/tepera-1.6.1-66.aab`). Нотатки — відносно 1.5.2.
`versionCode` 65 зайнятий збіркою 1.6.0-beta з гілки `tepera-1.x-restructured`, тому тут 66.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- Berserk mode: "Important thing" now switches it off for 1 hour, once until the end of the day (before: "until tomorrow")
- Clearer wording of the button and its confirmation

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Берсерк-режим: «Важлива справа» тепер вимикає його на 1 годину, один раз до кінця дня (раніше — «до завтра»)
- Зрозуміліші формулювання кнопки й підтвердження

## Технічно
- `BerserkStore.skipForHour()` + окремий облік `skip_used_until` (скидається о 01:00); під час вимкнення відлік у стрічках скидається.
- Тексти (uk/en), `store-listing-*.md` і `play-accessibility-declaration.md` оновлені; політика приватності Берсерк не згадує.
- Тест: компіляція production/beta, юніт-тести beta. На пристрої й release-AAB (R8) не запускалось.
