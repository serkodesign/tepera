# Apple (iOS, iPadOS, macOS)
Перевірено 02.01.2027. Настанови: https://developer.apple.com/design/human-interface-guidelines · ресурси: https://developer.apple.com/design/resources/
Figma: «iOS and iPadOS 27», «macOS 27» (офіційні).

**Лише для застосунків на платформах Apple.** Ліцензія Apple Design Resources обмежує їх саме цим: у макети Android чи вебу
компоненти, SF Pro і SF Symbols не вставляй. Дивитись на патерн як на приклад можна.

- Код — SwiftUI, стандартні `NavigationStack`, `List`, `Form`, `sheet`, `TabView`. Власний вигляд — через `tint` і стилі, а не переписані елементи.
- Обмежити чужі застосунки на iOS власним вікном не можна; шлях — Screen Time API (`FamilyControls`,
  `ManagedSettings`, `DeviceActivity`), і `FamilyControls` потребує окремого дозволу Apple. Перевір умови перед плануванням.
