# Tepera 1.7.0 (versionCode 75) — flavor `production`, гілка `ds/1.6.8-tokens`

Збірка: `bundleProductionRelease` (копія: `release/tepera-1.7.0-75.aab`). Нотатки — відносно 1.6.8.

## What's new (EN) — Play "Release notes", ≤ 500 characters
- Need to reply to a message? Open the feed for 2 minutes without a puzzle, with a quiet timer at the screen edge
- Instead of "Why are you opening it?" a simple question: "Need something in this app?"
- New message after you leave the feed: how long you stayed
- That message no longer counts time with the screen locked
- Refreshed look: colors, corners, buttons
- Small fixes to the reminder over feeds

## Що нового (UA) — «Примітки до випуску» в Play, ≤ 500 символів
- Треба відповісти на повідомлення? Стрічка відкриється на 2 хв без задачки, з тихим таймером на краю екрана
- Замість «Для чого ти відкриваєш?» просте «Є справа в …?»
- Нова плашка після виходу зі стрічки: скільки часу в ній минуло
- У цій плашці час із заблокованим екраном не враховується
- Оновлений вигляд: кольори, заокруглення, кнопки
- Дрібні виправлення нагадування поверх стрічок

## Технічно
- `domain/risk/ReplyPass.kt`, `SoftExitSession.kt`; вікна `EdgeTimerView`, `ExitToastView` у службі.
- Дизайн-система 1.6.8: `TeperaRadius`, одна `TeperaButton`, бурштиновий лише для години скролінгу.
- Маніфест, дозволи, схема бази й аналітика без змін. Нові залежності лише для тестів (Robolectric, Roborazzi).
- Підпис той самий: сертифікат збігається з AAB 1.6.8.

## Що не перевірено
- Release-AAB (R8) на пристрої.
- Зміни 27.12 (кнопка й відступи шторки, виїзд таймера вбік) на телефоні.
- Відоме: після блокування екрана таймер може стояти на 0:00, а нагадування — прийти пізніше.
- Декларація Спеціальних можливостей і лістинг не описують коротке відкриття на 2 хв, таймер на краю й плашку після виходу.
