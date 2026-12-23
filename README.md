# DRAIN://TIME

**Y2K drain-часы** для Android-виджета в эстетике [Cybersigilism](https://chrislemke.github.io/website_designs/examples/Cybersigilism.html): шипастый шрифт, хром-градиент, свечение и сканлайны.

![preview](preview.png)

## Возможности

- Виджет с часами `HH:MM` на весь стиль drain: хром-градиент по контурам глифов + свечение + тень
- **8 шрифтов**: Cybersigilism, UnifrakturCook, UnifrakturMaguntia, Metal Mania, Creepster, Megrim, Orbitron, Share Tech Mono
- **7 типов хрома**: Classic Chrome, Liquid Metal, Void Black, Holographic (purple→chrome→green), Electric Purple, Neon Green, Blood Red
- **Фон виджета**: прозрачный / тёмное стекло / светлое стекло / сплошной цвет (+ сканлайны и блик)
- Настройки: цвет свечения, цвет фона, размер шрифта (50–150%), межзнаковый интервал (−30%…+30%)
- Живое превью в настройках, пин виджета из приложения
- Обновление каждую минуту (точный AlarmManager), переживает перезагрузку, рендерится под размер виджета при ресайзе

![chrome types](chrome_preview.png)

## Сборка

```bash
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Требуется JDK 17+ и Android SDK (SDK 35). `local.properties` с путём к SDK генерируется локально.

## Установка

```bash
adb install -r DrainTime.apk
```

minSdk 26 (Android 8.0), targetSdk 35. Без внешних зависимостей — чистый Android SDK + Kotlin.

## Шрифты

- 7 шрифтов из [Google Fonts](https://fonts.google.com) — SIL OFL 1.1
- **CyberSigilism** (latin + cyrilic) — шрифт **Sanji Tefaze**, распространяется бесплатно
  («name your price», $0+) на [Gumroad](https://sanjitefaze.gumroad.com/l/cybersigilism_font).
  Все права на шрифт принадлежат автору; здесь TTF лежит как есть, без изменений, с указанием авторства.

## Как это работает

Виджет рендерит время в `Bitmap` через `Canvas` (`ClockRenderer.kt`):

- глифы позиционируются по фактическим «чернильным» границам (`Paint.getTextBounds`), а не по метрикам шрифта — декоративные шрифты вроде Cybersigilism имеют огромные advance-ширины;
- вертикальное центрирование — по union-границам всей надписи;
- хром-градиент строится один на строку по вертикали, чтобы полосы были на одной высоте во всех символах;
- если в выбранном шрифте нет глифа — фрагмент рисуется системным шрифтом вместо «тофу».

## Лицензия

MIT. Шрифты — [OFL](https://openfontlicense.org) (Google Fonts), Cybersigilism — авторский шрифт пользователя.
