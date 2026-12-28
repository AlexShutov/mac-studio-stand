# BUILD.md — сборка и запуск без Maven/Gradle

Проект не требует изменения системы сборки. Используются существующие скрипты
`build.bat` / `build.sh` и локальный runtime (`runtime\bin\javac.exe`, `jar.exe`,
`java.exe`) или `JAVA_HOME`/PATH с JDK 17+.

## Как собирается проект

- Компиляция: `javac --release 17 -encoding UTF-8 -cp "lib\*" -d <temp>\classes`
  по списку всех `src/**/*.java` (рекурсивно).
- Упаковка (на Windows — `tools\build_step.ps1`, на macOS/Linux — цикл в `build.sh`): распаковка
  всех jar из `lib/` во временную папку с проверкой дублей (файлы `META-INF/*` разносятся по
  `META-INF/<имя-jar>/`, служебные `MANIFEST.MF`, `module-info.class`, подписи пропускаются),
  добавление скомпилированных классов, лицензий (`LICENSE-*`/`NOTICE-*` в `META-INF`) и манифеста
  с `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`, `Multi-Release: true`; результат —
  `color-picker.jar` в корне приложения (один fat-jar с нативами Windows и macOS arm64).
- Временная папка сборки — `%TEMP%\color_picker_build` (удаляется при успехе).

Следствия для рефакторинга:

- Новые пакеты и классы внутри `src` компилируются автоматически — **менять
  `build.bat`/`build.sh` под новую структуру пакетов не нужно**.
- Корневой класс запуска остаётся `ru.macstudio.colorpicker.ColorPickerApp` (единственный
  класс в корневом пакете).
- Внешние зависимости — FlatLaf и стек визуализации LibGDX + LWJGL в `lib/` (см. раздел ниже).
- Если добавляете ресурсы (например, JSON-файл палитры), учтите, что скрипты копируют только
  классы (и `assets/`, если папка есть); подключение ресурсов потребует правки обоих скриптов и проверки.

## Внешние зависимости и ассет

| Jar | Версия | Лицензия | Назначение |
|---|---|---|---|
| flatlaf-3.8.jar | 3.8 | Apache-2.0 | тема Swing |
| gdx-1.14.2.jar | 1.14.2 | Apache-2.0 | LibGDX: окно, GL-контекст, цикл |
| gdx-jnigen-loader-2.5.2.jar | 2.5.2 | Apache-2.0 | загрузчик натив libGDX (транзитивная зависимость gdx) |
| gdx-backend-lwjgl3-1.14.2.jar | 1.14.2 | Apache-2.0 | LWJGL3-бэкенд LibGDX |
| gdx-platform-1.14.2-natives-desktop.jar | 1.14.2 | Apache-2.0 | нативная libgdx |
| lwjgl-3.3.3.jar (+natives-windows, natives-macos-arm64) | 3.3.3 | BSD-3-Clause | ядро LWJGL |
| lwjgl-glfw-3.3.3.jar (+natives-windows, natives-macos-arm64) | 3.3.3 | BSD-3-Clause | GLFW (окно/контекст) |
| lwjgl-opengl-3.3.3.jar (+natives-windows, natives-macos-arm64) | 3.3.3 | BSD-3-Clause | вызовы OpenGL |
| lwjgl-openal-3.3.3.jar | 3.3.3 | BSD-3-Clause | только классы (аудио выключено), нативы не нужны |
| hid4java-0.8.0.jar | 0.8.0 | MIT | прямой HID SpaceMouse (hidapi, нативы Windows x64 и macOS) |
| jna-5.14.0.jar | 5.14.0 | LGPL-2.1/Apache-2.0 | JNA для hid4java (нативы `jnidispatch`) |

Таблица совпадает с `lib/README.md` (всего 16 jar из `fetch_libs.py` + FlatLaf); лицензии лежат в `lib/`
(`LICENSE-FlatLaf-Apache-2.0.txt`, `LICENSE-libGDX-Apache-2.0.txt`, `LICENSE-LWJGL-BSD-3-Clause.txt`,
`NOTICE-FlatLaf.txt`, `LICENSE-hid4java-MIT.txt`, `LICENSE-hidapi-BSD-3-Clause.txt`; у JNA и FlatLaf
файлы лицензий есть внутри jar), при сборке копируются в fat-jar в `META-INF/` (`META-INF/LICENSE*`,
`META-INF/NOTICE*`, `META-INF/jna-5.14.0/LICENSE`, `META-INF/flatlaf-3.8/LICENSE`).

Загрузка и проверка сумм: `python tools\fetch_libs.py` (закреплено в `tools/libs.lock`; одна команда
скачивает и проверяет весь список jar визуализации и лицензии).

Ассет геометрии `assets/stand.bin` (+ метаданные `assets/stand_meta.json`) собирается скриптом
`python tools\build_stand_bin.py`: вход — STL деталей проекта (`thingiverse\.stl\`,
`вырезы на боковой поверхности\`), выход — бинарный ассет формата MCS1 v2 (с блоком освещения StandLighting) в `assets\stand.bin` и
`assets\stand_meta.json` (части, вершины, треугольники, габарит, хеши исходных STL); сборка
детерминирована по геометрии. Ассет упаковывается в fat-jar (папка `assets/`), при запуске читается
из classpath как `/assets/stand.bin`; при отсутствии ассета панель показывает заглушку.

Ресурсы тем и иконок (`assets/themes/catalog.txt`, `assets/themes/wildberries.properties`,
`assets/themes/dark.properties`, `assets/app_icon.png`, `assets/app_icon_wb.png`) лежат в папке
`assets/` и копируются в fat-jar теми же скриптами `build.sh`/`build.bat` (изменений сборки не
требуется). Проверка состава: `unzip -l color-picker.jar | grep -E "assets/(themes|app_icon)"`.
Свойства темы читаются из classpath (`ClassLoader`), при отсутствии каталога тем приложение
работает на встроенном WB-fallback (`UiTheme.applyFallback()`).

Сборка идёт через `build.bat` → `tools/build_step.ps1` (или `build.sh` — тот же алгоритм):
javac `--release 17 -encoding UTF-8` с `-cp lib\*`, распаковка всех jar из `lib/` в один fat-jar с
проверкой дублей, добавление классов, лицензий и манифеста. Нативы включают **Windows (x64)** и
**macOS arm64** (Apple Silicon) и лежат внутри jar.
Нативы mac x64 не включаются: у LWJGL файлы разных платформ называются одинаково, в одном jar возможна только одна
архитектура macOS. Intel Mac не поддерживается; поддерживается Apple Silicon (arm64). Точный перечень
jar и лицензий — в `lib/README.md` и `lib/`.

## Сборка и запуск на macOS (Apple Silicon)

Поддерживается только Apple Silicon (arm64); Intel Mac не поддерживается (нативы LWJGL/GLFW
собраны под arm64). Проверено на JDK 21 LTS:

```sh
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
java -XshowSettings:properties -version   # os.arch = aarch64
sh build.sh                                # → Built: .../color-picker.jar
java -jar color-picker.jar --test          # → SELF-TEST RESULT: PASS (108/108 tests)
```

`--test` на jar: `SELF-TEST RESULT: PASS (108/108 tests)` (22 Domain, 15 Data, 65 Presentation,
6 ArchitectureGuard). Темы: `./run_colorPicker.sh --theme dark` (или без флага — `wildberries`),
постеры `--stand-poster ... --report ...` → `Color check: 48/48 OK`, `White clip check: OK`.

Настройки окон между запусками хранятся в системном `java.util.prefs.Preferences` (macOS plist,
Windows реестр), без самодельных файлов: границы главного окна (`WindowBounds`, ключи
`mainWindow*`), идентификатор экрана `screenId` и состояние/границы отдельного окна визуализации
(`DockState`). Окно стартует по полному preferred контенту без полос прокрутки (таблицы и палитра
без `JScrollPane`/`Scrollable`, зазоры таблиц 4 px, `PaletteCard.TITLE_GAP=4`, высота палитры на
полной ширине ~187–188 px) и может только увеличиваться (стандартные Swing
`getPreferredSize`/`setMinimumSize`/`GraphicsConfiguration`); при перетаскивании угла минимум
считается по эффективной ширине не меньше базовой и не опускается ниже контентного минимума.
В пристыкованном режиме шапка — NORTH левой колонки над визуализацией (ширина 810 = 18 + 792),
правая колонка таблиц начинается с верхнего отступа 10 px (ширина 792, x=824); высота контента =
`statusHeight + 18 + max(таблицы, шапка + визуализация)` ≈ 30+18+max(925, 78+420) = 973, окно с
декорациями ~1001 и целиком помещается в рабочую область 1079 на экране 1728×1117. Компактная
раскладка (визуализация отстыкована): шапка сверху на всю ширину окна над таблицами, контент
828×~1051, окно ~1079.

Сборка `.app`:

```sh
sh mac/build-app.sh
```

Скрипт требует macOS и arm64, находит JDK (`JDK_HOME`, `JAVA_HOME`, `/usr/libexec/java_home -v 21`,
затем 17), проверяет `os.arch = aarch64`, вызывает `build.sh`, собирает иконку через
`mac/make-icon.sh` + `mac/tools/RenderIcon.java` (10 PNG 16..1024 из `assets/app_icon.png` —
студия с нижней подсветкой без фона, прозрачные поля 100 px по сетке macOS; запасной вариант —
векторный градиент, если ассет недоступен; `iconutil -c icns` → `mac/build/AppIcon.icns`), затем `jpackage` в режиме `app-image`
кладёт `mac/dist/Mac Studio Color Picker.app`. Состав `mac/`: `build-app.sh`, `make-icon.sh`,
`tools/RenderIcon.java`, а также создаваемые `build/` и `dist/`. jpackage сам делает ad-hoc подпись;
для JDK major ≥ 24 скрипт добавляет `--java-options=--enable-native-access=ALL-UNNAMED`.

Проверки в конце `build-app.sh` (скрипт проходит целиком, код 0):
- `codesign --verify --deep --strict` — код 0;
- `plutil -p Info.plist`: `CFBundleIdentifier = ru.macstudio.colorpicker`,
  `LSApplicationCategoryType = public.app-category.utilities`,
  `NSHighResolutionCapable` = `"true"` (строка — так выводит `plutil`), `LSMinimumSystemVersion = 10.11`;
- `Contents/app/Mac Studio Color Picker.cfg` содержит `java-options=-Dcolorpicker.app=true`.

Запуск:
- из `.app`: `open "mac/dist/Mac Studio Color Picker.app"` или напрямую
  `"mac/dist/Mac Studio Color Picker.app/Contents/MacOS/Mac Studio Color Picker"`;
- из `run_colorPicker.sh`: ищет `./mac/runtime/bin/java`, затем `./runtime/bin/java` (затем
  `./runtime/bin/java.exe` и системную Java).

Gatekeeper macOS 15: при отказе запустить ad-hoc приложение — «System Settings → Open Anyway»
либо снять карантин: `xattr -dr com.apple.quarantine "mac/dist/Mac Studio Color Picker.app"`.

`colors.json` в `.app` (решение 1 плана): `~/Library/Application Support/Mac Studio Color Picker/colors.json`.
Свойство `colorpicker.app=true` задаёт только `.app`; jar вне `.app` пишет в `<user.dir>/colors.json`
как раньше, миграции нет. Приоритеты: `--out` → `COLOR_PICKER_OUT` → app-режим → `<user.dir>/colors.json`.

Постер на macOS запускать **без** `-Djava.awt.headless=true`:

```sh
java -jar color-picker.jar --stand-poster /tmp/p.png --report /tmp/r.txt
```

Ожидается `Poster written: /tmp/p.png (1210x250)`, `White clip check: OK (0 clipped pixels)`,
`Color check: 48/48 OK`, код 0. С `-Djava.awt.headless=true` на macOS постер пишет
«Рендер не выдал кадр», код 1.

Windows-часть: `windows/build-dist.bat` и `windows/run.bat` созданы как тонкие обёртки и на Windows
ещё не запускались (п.20); Windows-регрессия (п.29) — pending до Windows-машины.

## Обязательная проверка после изменений

```powershell
cd "C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker"
cmd /c build.bat
.\runtime\bin\java.exe "-Djava.awt.headless=true" -jar "color-picker.jar" --test
.\runtime\bin\java.exe -jar "color-picker.jar" --out "$env:TEMP\kilo\cp_smoke\smoke.json"
```

Ожидается: сборка без ошибок, `SELF-TEST RESULT: PASS (N/N tests)`, запуск окна без
визуальных и поведенческих регрессий, отсутствие исключений в stderr. Тестовый процесс
закрывается после проверки.

## Замечание про Maven/Gradle

В среде нет Maven/Gradle в PATH; переход на них не требуется и не проверялся.
Референс (`jylos`) использует Maven, но из него перенесён только архитектурный каркас и правила.
