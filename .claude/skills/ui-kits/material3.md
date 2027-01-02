# Material 3 Expressive (Android, Compose)
Перевірено 02.01.2027. Ліцензія коду — Apache 2.0. Документація: https://m3.material.io · https://developer.android.com/develop/ui/compose/designsystems/material3
Figma: «Material 3 Design Kit».

**Версії.** Стабільна `material3` 1.5.0 (02.12.2026): у ній Expressive-компоненти вийшли з експериментальних. Tepera стоїть на BOM
`2026.08.00`, а це ще 1.4.0. Тож компоненти зі списку «1.5» потребують оновлення Compose, тобто згоди власника. Не обходь це alpha-версією.

| Потрібно | 1.4 (є зараз) | 1.5 |
|---|---|---|
| Кнопки | `Button`, `FilledTonalButton`, `OutlinedButton`, `TextButton` | `ButtonGroup`, `SplitButtonLayout`, `ToggleButton` |
| Вибір | `SegmentedButton`, `FilterChip`, `RadioButton`, `Checkbox`, `Switch` | чипи, що міняють форму |
| Поверхні | `ModalBottomSheet`, `AlertDialog`, `Card`, `Snackbar`, `RichTooltip` | |
| Навігація | `NavigationBar`, `NavigationRail`, `TopAppBar`, `SearchBar` | `HorizontalFloatingToolbar` |
| Ввід | `OutlinedTextField`, `Slider`, `RangeSlider`, `TimePicker`, `DatePicker` | |
| Очікування | `LinearProgressIndicator`, `CircularProgressIndicator` | `LoadingIndicator`, хвилясті індикатори |

**У Tepera вже замінено своїм:** кнопки — `TeperaButton`; `AlertDialog` — `TeperaDialog`; `SegmentedButton` — `PillSegmentedControl`;
`TopAppBar` — `GlassScreenHeader`; `SearchBar` — `TeperaSearchField`; індикатор — `TeperaLoadingIndicator`. Оригінали не вживай.

Що завжди брати з M3: зона дотику від 48dp, стани натиснення й фокусу, `role` і `contentDescription`, повернення жестом «назад» у шторці.
