# Play Console: Accessibility declaration + сценарій відео (версія 1.7.1, `production`)

Заготовки для Permissions Declaration Form (AccessibilityService API) і демо-відео. Відправляє власник; текст нижче
відповідає фактичному коду (`app/src/full/`, `AccessibilityGateUi.kt`) — якщо код зміниться, звірити.

## 1. Факти про сервіс (для відповідей у формі)

| Пункт | Значення |
|---|---|
| Сервіс | `GateAccessibilityService`, flavors `production` і `beta` |
| Події | тільки `TYPE_WINDOW_STATE_CHANGED` |
| `canRetrieveWindowContent` | `false` — вміст екрана недоступний |
| `isAccessibilityTool` | не виставлено (Tepera не інструмент для людей з інвалідністю) |
| Що читається | лише `packageName` вікна, що вийшло на передній план |
| Що робиться | (1) «Застосунки з затримкою»: якщо пакет у списку, обраному користувачем, — запускається екран паузи Tepera (кнопки «Не зараз»/«Відкрити»); (2) «Години скролінгу» (v3): коли відкрито обрану стрічку у власну годину ризику — підказка Tepera поверх екрана (з 3-го повторного відкриття — коротка головоломка до 30 с, якщо ввімкнено «Puzzles on re-entry»; завжди можна вийти), а після обраного таймера на 5 хв — тимчасове затемнення (`TYPE_ACCESSIBILITY_OVERLAY`) з кнопками «5 more»/«Leave»; (3) **Режим заземлення** (необов'язковий, вимкнений за замовчуванням): після заданого користувачем часу в обраних стрічках `BerserkActivity` показує екран блоку на заданий час ; кнопка «OK» чи «Назад» веде на робочий стіл (`GLOBAL_ACTION_HOME` / інтент HOME); «Важлива справа» вимикає режим на 1 годину, один раз до кінця дня; (4) **коротке відкриття на 2 хв** («I need to reply to a message» на екрані із завданням, кілька разів на годину скролінгу): таймер на краю екрана (не перехоплює дотики) і нагадування-плашка з однією додатковою хвилиною; (5) після виходу — коротке повідомлення про час у стрічці (`TYPE_ACCESSIBILITY_OVERLAY`); (6) єдина дія в чужих застосунках — повернення на робочий стіл (`performGlobalAction(GLOBAL_ACTION_HOME)` у `SoftExitController` на «Leave» і виході із задачки; запуск HOME-інтента на «Not now» паузи затримки, при відмові на підказці поверх стрічки та в `BerserkActivity`) |
| Зберігається | локально: пакет + результат (PROCEEDED/CANCELLED) у `gate_events` |
| Передається | назви застосунків, вміст екрана й події екранів поверх стрічок — ніколи. За необов'язковою згодою на аналітику надсилаються лише відповідь на розкриття (`a11y_disclosure_answered`) і факт увімкнення служби |
| Вмикається | лише користувачем і лише після екрана розкриття. Де він з'являється: тиха картка на першій вкладці (з'являється, коли є доступ до статистики й обрані стрічки), екран «Delayed apps»; тим, хто оновився, — один раз при відкритті. «I agree» → системні налаштування доступності, служба «Tepera: pauses and ideas» |

## 2. Відповіді для форми (EN — форма англомовна)

**Core functionality that requires the AccessibilityService API**
> Tepera is a digital-wellbeing app with features that depend on the moment an app opens. "Apps with a delay" shows a
> short, calm pause screen before apps that the user has chosen themselves (for example a social network). "Scrolling hours"
> shows a short suggestion over a feed app the user chose, during their scrolling hours; after the user opens the feed for a
> few minutes it shows a timer or dims the screen, reminds them of the time and shows a short message after they leave. The
> optional "Grounding mode" covers a feed with a block screen after too long in it. To do this at the moment an app opens,
> the app needs to know the package name of the app that just came to the foreground. The AccessibilityService is used only
> for these features.

**How the API is used**
> The service listens only to TYPE_WINDOW_STATE_CHANGED and reads only the package name of the window. It has
> canRetrieveWindowContent=false, so it cannot read text, views, passwords or messages, and it does not tap, scroll, type or
> change any settings. Its only action in other apps is returning the user to the home screen, when the user chooses not to go on ("Leave", "Not now", leaving a task) or taps "OK" on the Grounding block screen. If the package is on the user's own list, Tepera opens its own pause screen with "Not now" and
> "Open <app>" buttons (the open button becomes active after a short countdown). The user can always continue to the app.
>
> In the "Scrolling hours" mode, when the user opens a feed app they selected during an hour they marked as risky, Tepera
> shows its own suggestion screen over the app (an alternative action or, from the third repeated opening, a short
> puzzle of up to 30 seconds if the user has that option on; the user can always leave instead). After a timer chosen by the user ends, Tepera draws a temporary dimming layer with two
> buttons ("5 more" / "Leave") using TYPE_ACCESSIBILITY_OVERLAY. On the task screen the user may instead open the feed for 2
> minutes to reply to a message (a few times per scrolling hour): Tepera then shows a small non-touchable timer at the edge
> of the screen and a reminder with one extra minute. After leaving, a short message shows the time spent in the feed. These elements belong to Tepera only; the service still reads
> nothing but the package name, does not read other apps' content, and does not click, scroll or type in other apps. Outside a Grounding mode block the user can
> close every element and continue to the app, and can at any time turn the feature off in Tepera or the service off in Android Settings.
>
> "Grounding mode" is an optional feature that is off by default; the user turns it on and sets two values themselves: how many
> minutes in the chosen feed apps before a block, and how long the block lasts. When that time in the chosen feeds is reached,
> Tepera shows its own full-screen block screen over the feed for the chosen time; the "OK" button (or Back) takes the user to the home screen
> (GLOBAL_ACTION_HOME or a HOME intent). While the block lasts, opening that feed shows the block screen again; when it ends the app opens normally. The block screen offers "OK" and "Important thing", which turns Grounding mode off for 1 hour (once until the end of the day).
> Grounding mode can be turned off at any time in Tepera's settings or by turning the service off in Android Settings.

**Why other APIs are not enough**
> UsageStatsManager reports usage only after the fact (with a delay) and cannot trigger a pause at the moment of opening.
> Pinned launcher shortcuts work only when the user taps the shortcut, not when the app is opened by other routes
> (notification, another app, the original icon).

**Data handling**
> Package names are processed on the device only and are never transmitted. Screen content is never accessed. The user's
> choices are stored locally; nothing about the apps the service sees is transmitted. Only if the user separately turns on optional
> analytics (off by default), the app sends their answer on the disclosure screen and the fact that the service was turned on.

**User control / disclosure**
> The service is off by default. A prominent in-app disclosure is shown before the user is sent to Android Accessibility
> settings: from a card on the first tab (shown once the user has granted usage access and picked feed apps) or from the "Delayed
> apps" tab; users updating from an earlier version see it once on launch. It explains why the service is
> needed, what Tepera sees (only the app name), what it does not see or do, and where the data goes. It has "I agree" and
> "Not now" buttons; only "I agree" opens Android settings. The service can be turned off at any time in Android Settings →
> Accessibility.

**Is the service designed to help people with disabilities?** — No (`isAccessibilityTool` is not set).

## 3. Текст розкриття в застосунку (як у демо)

Фактичний текст (`a11y_disclosure_*`, оновлено 23.11.2026): заголовок + розділи Why / What Tepera sees / What Tepera doesn't see or do / Where the data goes + один підсумковий рядок.

- EN: «To show ideas over feeds, Tepera needs Accessibility. **Why:** Tepera learns which app is open to offer an idea or a pause in your hour, dim the screen after 5 minutes and, if you turn on Grounding mode, block a feed you stay in too long. **What Tepera sees:** Only the name of the app that's currently open. **What Tepera doesn't see or do:** It does not read messages, text or passwords and taps nothing for you. It only takes you to the home screen: when you tap "Leave", or in Grounding mode. **Where the data goes:** Nowhere. It all stays on your phone. You can turn it off anytime in Android settings. Without it the rest of Tepera works.» — кнопки «I agree» / «Not now».
- UA: те саме в `values-uk/strings.xml` (`a11y_disclosure_*`, кнопки «Погоджуюсь» / «Не зараз»).

Розкриття не є окремим кроком онбордингу: коли людина надала доступ до статистики й обрала стрічки, на першій вкладці з'являється картка (`A11yPromptCard`), яка відкриває це розкриття; також воно відкривається з вкладки «Delayed apps». Тим, хто пройшов онбординг раніше й ще не бачив розкриття, — один раз при відкритті. Відео під новий порядок не перезняте. Тексти тут і в застосунку мають збігатися; якщо міняєш один — міняй обидва.

## 4. Відео

Наявне відео (`release/tepera-accessibility-demo-37.mp4`, build 37, 10.11.2026) **застаріло**: інший порядок онбордингу й
меню, нема короткого відкриття на 2 хв, таймера, повідомлення після виходу й режиму заземлення. Для 1.7.1 перезняти:

| # | Кадр |
|---|---|
| 1 | Перший запуск → години → перша вкладка → доступ до статистики → стрічки → картка на першій вкладці → розкриття повністю |
| 2 | «Not now»: нічого не ввімкнено; повторний показ розкриття з картки чи вкладки «Delayed apps» |
| 3 | «I agree» → «Tepera: pauses and ideas» → увімкнути |
| 4 | Пауза перед обраним застосунком → «Not now»; необраний застосунок відкривається без паузи |
| 5 | Година скролінгу: підказка поверх стрічки → «Open for 5 min» → затемнення й «5 more» / «Leave» → повідомлення після виходу |
| 6 | Екран із завданням → «I need to reply to a message» → таймер на краю → нагадування |
| 7 | Режим заземлення: увімкнути, екран блоку, «OK» → робочий стіл, «Important thing» |
| 8 | Вимкнення служби в налаштуваннях Android |

## 5–7. Історичні рішення й план beta — див. git (файл до 27.12.2026)

## 8. Інструкція для рецензента (поле в декларації, EN) — для 1.7.1

> Install and open the app. Pass the welcome screen and the choice of hours. On the first tab tap "Show me", grant usage
> access and pick feed apps; you return to the first tab. Tap the Accessibility card there: the disclosure opens, with "I
> agree" and "Not now" buttons. Nothing is requested before "I agree". The same disclosure is available from the "Delayed
> apps" tab. In
> Android settings the service is listed as "Tepera: pauses and ideas" (Installed apps).
