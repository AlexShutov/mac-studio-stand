# BUILD.md — сборка и запуск (Maven Wrapper + maven-shade-plugin)

Проект собирается стандартной декларативной сборкой Maven: `pom.xml` описывает зависимости
из Maven Central и плагины, сам Maven приходит через Apache Maven Wrapper (`mvnw`/`mvnw.cmd`).
Пользовательские команды прежние: `build.sh` (macOS/Linux) и `build.bat` (Windows) — тонкие
обёртки над `./mvnw -q -DskipTests package`, результат по-прежнему `color-picker.jar` в корне
приложения. Локальный Maven/Gradle в системе не обязателен.

## Как собирается проект

- **Maven Wrapper (Apache Maven Wrapper 3.4.0, режим `only-script`, без `maven-wrapper.jar`):**
  `mvnw` (исполняемый), `mvnw.cmd` и `.mvn/wrapper/maven-wrapper.properties` с закреплённым
  `distributionUrl=https://repo1.maven.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip`.
  Первый запуск скачивает дистрибутив Apache Maven 3.9.16 в `~/.m2/wrapper/dists`, затем Maven
  скачивает плагины и артефакты в `~/.m2/repository`. Сам дистрибутив Maven в репозиторий не коммитится.
- **`pom.xml`:** координаты `ru.macstudio:color-picker:1.0`, `packaging=jar`;
  `maven.compiler.release=17`, `project.build.sourceEncoding=UTF-8`; исходники — `src/`
  (`<sourceDirectory>${project.basedir}/src</sourceDirectory>`); версии зависимостей и плагинов
  закреплены в `<properties>`.
- **Ресурсы jar:** `assets/` копируется в корень jar как `assets/...` (`assets/stand.bin`,
  `assets/stand_meta.json`, `assets/themes/*`, `assets/app_icon*.png|.ico`);
  файлы `lib/LICENSE-*` и `lib/NOTICE-*` копируются в `META-INF/` под прежними именами.
- **Плагины:** `maven-resources-plugin` 3.5.0, `maven-compiler-plugin` 3.16.0 (release 17,
  UTF-8), `maven-jar-plugin` 3.5.1, `maven-shade-plugin` 3.6.2.
- **Shade (фаза `package`):** `outputFile=${project.basedir}/color-picker.jar` (прежний путь для
  скриптов, лаунчеров и `.app`), `createDependencyReducedPom=false`;
  `ManifestResourceTransformer` задаёт `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`,
  `Implementation-Title: Mac Studio Color Picker`, `Implementation-Version: 1.0`,
  `Multi-Release: true`; `ServicesResourceTransformer` сливает `META-INF/services/*`;
  фильтры исключают подписи (`META-INF/*.SF|*.DSA|*.RSA`), `**/module-info.class`, чужие
  `META-INF/MANIFEST.MF`, `META-INF/INDEX.LIST`, `META-INF/DEPENDENCIES`, `META-INF/maven/**`,
  чужие лицензии (`META-INF/LICENSE`, `NOTICE`, `AL2.0`, `LGPL2.1`) и служебные метаданные LWJGL
  (`META-INF/native-image/**`, `META-INF/linux/**`, `META-INF/macos/**`, `META-INF/windows/**`).
  Сохраняются `META-INF/versions/**` (multi-release классы FlatLaf `StackUtilsImpl`,
  `LoggingFacadeImpl`, `MultiResolutionImageSupport` и версионные классы LWJGL) и свои
  `META-INF/LICENSE-*`/`NOTICE-*`. Предупреждений Shade об overlapping resources нет.
- **Зависимости:** ровно 17 артефактов из Maven Central (см. таблицу ниже); у каждой зависимости
  стоит wildcard-исключение транзитивов `<exclusion><groupId>*</groupId><artifactId>*</artifactId></exclusion>`,
  чтобы состав fat-jar совпадал с прежним и не приезжали лишние библиотеки.
- `tools/build_step.ps1`, `tools/fetch_libs.py`, `tools/libs.lock` и vendored `lib/*.jar` удалены;
  в `lib/` остались только `LICENSE-*`/`NOTICE-*` и `README.md`.
- Временной выход сборки — `target/` (в `.gitignore`); итоговый fat-jar — `color-picker.jar`
  в корне приложения (тоже игнорируется git).

Следствия для рефакторинга:

- Новые пакеты и классы внутри `src` компилируются автоматически — менять скрипты/`pom.xml`
  под новую структуру пакетов не нужно.
- Корневой класс запуска остаётся `ru.macstudio.colorpicker.ColorPickerApp` (единственный
  класс в корневом пакете).
- Новые ресурсы в `assets/` и лицензии `lib/LICENSE-*`/`NOTICE-*` подхватываются автоматически;
  прочие ресурсы потребуют правки `<resources>` в `pom.xml`.
- Новую зависимость добавляйте в `<dependencies>` с версией в `<properties>` и wildcard-исключением
  транзитивов (если транзитивы не нужны) и проверяйте состав jar и `--test`.

## Внешние зависимости и ассет

| Зависимость (Maven Central) | Версия / классификатор | Лицензия | Назначение |
|---|---|---|---|
| `com.formdev:flatlaf` | 3.8 | Apache-2.0 | тема Swing (multi-release версии 9 в jar) |
| `com.badlogicgames.gdx:gdx` | 1.14.2 | Apache-2.0 | LibGDX: окно, GL-контекст, цикл |
| `com.badlogicgames.gdx:gdx-jnigen-loader` | 2.5.2 | Apache-2.0 | загрузчик натив libGDX |
| `com.badlogicgames.gdx:gdx-backend-lwjgl3` | 1.14.2 | Apache-2.0 | LWJGL3-бэкенд LibGDX |
| `com.badlogicgames.gdx:gdx-platform` | 1.14.2, `natives-desktop` | Apache-2.0 | нативная libgdx |
| `org.lwjgl:lwjgl` | 3.3.3 + `natives-windows`, `natives-macos-arm64` | BSD-3-Clause | ядро LWJGL |
| `org.lwjgl:lwjgl-glfw` | 3.3.3 + `natives-windows`, `natives-macos-arm64` | BSD-3-Clause | GLFW (окно/контекст) |
| `org.lwjgl:lwjgl-opengl` | 3.3.3 + `natives-windows`, `natives-macos-arm64` | BSD-3-Clause | вызовы OpenGL |
| `org.lwjgl:lwjgl-openal` | 3.3.3 | BSD-3-Clause | только классы (аудио выключено), нативы не нужны |
| `org.hid4java:hid4java` | 0.8.0 | MIT | прямой HID SpaceMouse (hidapi, нативы Windows x64 и macOS) |
| `net.java.dev.jna:jna` | 5.14.0 | LGPL-2.1/Apache-2.0 | JNA для hid4java (`jnidispatch` в jar) |

Таблица совпадает с `lib/README.md`. Тексты лицензий лежат в `lib/` (`LICENSE-FlatLaf-Apache-2.0.txt`,
`LICENSE-libGDX-Apache-2.0.txt`, `LICENSE-LWJGL-BSD-3-Clause.txt`, `NOTICE-FlatLaf.txt`,
`LICENSE-hid4java-MIT.txt`, `LICENSE-hidapi-BSD-3-Clause.txt`) и копируются в fat-jar в `META-INF/`
под теми же именами. Лицензии внутри чужих jar (`META-INF/LICENSE` FlatLaf/JNA, `AL2.0`, `LGPL2.1`)
фильтрами Shade не переносятся; свои `META-INF/LICENSE-*` и `NOTICE-FlatLaf.txt` сохранены.

Ассет геометрии `assets/stand.bin` (+ метаданные `assets/stand_meta.json`) собирается скриптом
`python tools\build_stand_bin.py`: вход — STL деталей проекта (`thingiverse\.stl\`,
`вырезы на боковой поверхности\`), выход — бинарный ассет формата MCS1 v2 (с блоком освещения StandLighting) в `assets\stand.bin` и
`assets\stand_meta.json` (части, вершины, треугольники, габарит, хеши исходных STL); сборка
детерминирована по геометрии. Ассет упаковывается в fat-jar (папка `assets/`), при запуске читается
из classpath как `/assets/stand.bin`; при отсутствии ассета панель показывает заглушку.

Ресурсы тем, схемы и иконок (`assets/themes/catalog.txt`, `assets/themes/wildberries.properties`,
`assets/themes/dark.properties`, `assets/default_scheme.json`, `assets/app_icon.png`,
`assets/app_icon_wb.png`, `assets/app_icon_app.png`, `assets/app_icon.ico`) лежат в папке `assets/`
и копируются в fat-jar ресурсами `pom.xml` (изменений сборки не требуется). Проверка состава:
`unzip -l color-picker.jar | grep -E "assets/(themes|app_icon|default_scheme)"`.
Свойства темы читаются из classpath (`ClassLoader`), при отсутствии каталога тем приложение
работает на встроенном WB-fallback (`UiTheme.applyFallback()`).

Нативы включают **Windows (x64)** и **macOS arm64** (Apple Silicon) и лежат внутри jar.
Нативы mac x64 не включаются: у LWJGL файлы разных платформ называются одинаково, в одном jar возможна только одна
архитектура macOS. Intel Mac не поддерживается; поддерживается Apple Silicon (arm64).

## Команды сборки

macOS / Linux (из `colorPicker/`):

```sh
./build.sh                          # обёртка: ./mvnw -q -DskipTests package → Built: .../color-picker.jar
./mvnw -DskipTests package          # прямая сборка Maven
./mvnw -o -q -DskipTests package    # офлайн-сборка после прогрева кэша ~/.m2
./run_colorPicker.sh --test         # SELF-TEST RESULT: PASS (115/115 tests)
```

Windows (из папки `colorPicker`):

```powershell
cmd /c build.bat                    # обёртка: mvnw.cmd -q -DskipTests package → Built: ...\color-picker.jar
.\mvnw.cmd -DskipTests package
.\run_colorPicker.bat --test
```

Первый запуск требует сеть до Maven Central (дистрибутив Maven, плагины и 17 артефактов);
после прогрева `~/.m2` сборка и запуск полностью офлайн (`./mvnw -o ...`), версии закреплены в `pom.xml`.
Проверка с чистого локального кэша: `./mvnw -Dmaven.repo.local=/tmp/kilo/rt/m2fresh -q -DskipTests package`
проходит с нуля (скачано ~33 МБ в отдельный репозиторий).

### Фактические замеры (macOS arm64, OpenJDK 26.0.2.1)

- До миграции (старые скрипты + vendored `lib/*.jar`): `./build.sh` — `real 3m22.217s`,
  `user 0m18.835s`, `sys 0m19.641s` (узкое место — shell-цикл слияния fat-jar).
- После миграции: полная сборка с чистым `target/` — `real 5.775s` (повторно с чистым `target/` —
  `real 6.253s`); тёплая сборка `./build.sh` без очистки — `real 3.444s`; офлайн
  `./mvnw -o -q -DskipTests package` — `real 3.676s`. Сборка из `mac/build-app.sh` на JDK 21 — код 0.

## Состав fat-jar (фактически проверено)

- Размер `color-picker.jar`: 19 054 284 байт (старый эталон: 19 043 234 байт); SHA256 текущей сборки
  `7ad8c75d918ec8c4325ed20fd19d3c39fa52fde6333ff2d51085ddb7dd0c5940` (байты jar зависят от
  временных меток сборки; содержимое приложения/ресурсов/натив совпадает с эталоном).
- Файловых записей: 3091 (старый эталон: 3147); приложение — 222 класса `ru/macstudio/...`
  (0 потерянных относительно эталона; добавлены синтетические `package-info.class` трёх слоёв,
  которые javac 26 генерирует даже без аннотаций).
- Нативы: 14 `.dll` и 10 `.dylib` (как в старом jar, SHA256 всех натив совпадают).
- `assets/stand.bin` SHA256 `ff172384e59abf0cd0f878bd7966b484ab131bed034c7f007b3b49f0d30ebc05`
  (совпадает со старым jar); все `assets/*` совпадают побайтово.
- `META-INF/MANIFEST.MF`: `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`,
  `Implementation-Title: Mac Studio Color Picker`, `Implementation-Version: 1.0`,
  `Multi-Release: true` (плюс стандартные поля Maven JAR Plugin `Created-By`, `Java-Version`,
  `Build-Jdk-Spec`, которых не было в старом манифесте).
- `META-INF/versions/9/com/formdev/flatlaf/...`: `StackUtilsImpl.class`, `LoggingFacadeImpl.class`,
  `MultiResolutionImageSupport*.class` сохранены; добавлены версионные классы LWJGL
  (`META-INF/versions/9|10|16/org/lwjgl/...`), которых старый самодельный скрипт не переносил.
- Лицензии в `META-INF/`: `LICENSE-FlatLaf-Apache-2.0.txt`, `LICENSE-LWJGL-BSD-3-Clause.txt`,
  `LICENSE-hid4java-MIT.txt`, `LICENSE-hidapi-BSD-3-Clause.txt`, `LICENSE-libGDX-Apache-2.0.txt`,
  `NOTICE-FlatLaf.txt`.
- Отличия от эталона (65 записей удалено, 9 добавлено): исчезли перенесённые старым скриптом
  `META-INF/<jar>/...` метаданные (чужие лицензии, `META-INF/maven/**` hid4java, LWJGL
  `INDEX.LIST`/`.sha1`/`.git`/`native-image/**`) — не функциональные потери; добавлены
  версионные классы LWJGL (multi-release) и три синтетических `package-info.class`.
- Проверка целостности: `unzip -tq color-picker.jar` — без ошибок; `module-info.class` — 0;
  `META-INF/services/*` в зависимостях отсутствуют (трансформер слияния подключён на будущее).

## Сборка и запуск на macOS (Apple Silicon)

Поддерживается только Apple Silicon (arm64); Intel Mac не поддерживается (нативы LWJGL/GLFW
собраны под arm64). Проверено на OpenJDK 26.0.2.1 (`--release 17`) и JDK 21 (`mac/build-app.sh`):

```sh
./build.sh                                 # → Built: .../color-picker.jar
./run_colorPicker.sh --test                # → SELF-TEST RESULT: PASS (115/115 tests)
```

`--test` на jar: `SELF-TEST RESULT: PASS (115/115 tests)` (23 Domain, 15 Data, 71 Presentation,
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
затем 17), проверяет `os.arch = aarch64`, вызывает `build.sh` (тот через `./mvnw` собирает
`color-picker.jar`), собирает иконку через `mac/make-icon.sh` + `mac/tools/RenderIcon.java`
(10 PNG 16..1024 из мастера «вид модели сбоку» `assets/app_icon_wb.png` через
`AppIconFactory.createMasterIcon`/`scaleMaster` — с 01.01.2027 иконка macOS совпадает с иконкой
внутри приложения; `iconutil -c icns` → `mac/build/AppIcon.icns`),
затем `jpackage` в режиме `app-image` кладёт `mac/dist/Mac Studio Color Picker.app`. Состав `mac/`:
`build-app.sh`, `make-icon.sh`, `tools/RenderIcon.java`, а также создаваемые `build/` и `dist/`.
jpackage сам делает ad-hoc подпись; для JDK major ≥ 24 скрипт добавляет
`--java-options=--enable-native-access=ALL-UNNAMED`. Фактический прогон `sh mac/build-app.sh` на этой
машине — код 0 (проверки ниже пройдены; с 30.12.2026 добавлена проверка иконки бандла).

Проверки в конце `build-app.sh` (скрипт проходит целиком, код 0):
- `codesign --verify --deep --strict` — код 0;
- `plutil -p Info.plist`: `CFBundleIdentifier = ru.macstudio.colorpicker`,
  `LSApplicationCategoryType = public.app-category.utilities`, `NSHighResolutionCapable` = `"true"`
  (строка — так выводит `plutil`), `LSMinimumSystemVersion = 10.11`;
- `Info.plist` содержит `CFBundleIconFile`, файл `Contents/Resources/<имя>.icns` существует, начинается
  с magic `icns` (`69 63 6e 73`) и байт-в-байт равен `mac/build/AppIcon.icns` (свежая иконка вида
  сбоку, а не старая/чужая);
- `Contents/app/Mac Studio Color Picker.cfg` содержит `java-options=-Dcolorpicker.app=true`.
- `mac/make-icon.sh` сам проверяет: jar не устарел относительно `assets/app_icon_wb.png` (ресурс в jar
  совпадает с файлом), все 10 PNG iconset на месте и с PNG-magic, итоговый `.icns` непустой с magic
  `icns` и размером ≥ 4096 байт, печатает SHA256.

Запуск:
- из `.app`: `open "mac/dist/Mac Studio Color Picker.app"` — Dock/Finder получают иконку бандла
  «вид сбоку» с ∞ (та же, что в шапке и окнах приложения); прямой запуск бинарника
  `"mac/dist/Mac Studio Color Picker.app/Contents/MacOS/Mac Studio Color Picker"` тоже идёт из бандла;
- из `run_colorPicker.sh`: если `.app` собран и его `Contents/app/color-picker.jar` совпадает с
  `color-picker.jar` (`cmp`), скрипт на macOS сразу запускает исполняемый файл бандла (`exec ...`), так
  Dock/Finder показывают иконку вида сбоку; скрипт выставляет `COLOR_PICKER_OUT=<папка скрипта>/colors.json`
  при отсутствии переменной, чтобы `.app` через скрипт работал с тем же `colors.json` рядом с
  приложением, что и jar (прямой `open "...app"` — Application Support); если бандла нет/он устарел — ищет
  `./mac/runtime/bin/java`, затем `./runtime/bin/java` и запускает `java -Xdock:icon=./assets/app_icon_wb.png
  -jar color-picker.jar` (плюс `ColorPickerApp.prepareMacDockIcon()` ставит временный PNG в
  `apple.awt.application.icon` до инициализации AWT). Устаревший `.app` (после `build.sh` без
  `mac/build-app.sh`) не используется — пересоберите бандл.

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

Windows-часть: `windows/build-dist.bat` и `windows/run.bat` — тонкие обёртки над `build.bat`/
`run_colorPicker.bat`, они ожидают `color-picker.jar` в корне приложения (путь сохранён); на Windows
обёртки и `build.bat`/`mvnw.cmd` ещё не запускались (п.20, п.29) — статическая проверка на macOS
выполнена, запуск НЕ ПРОВЕРЕН (нужен Windows). Windows-регрессия (п.29) — pending до Windows-машины.

## Обязательная проверка после изменений

macOS/Linux:

```sh
./build.sh
./run_colorPicker.sh --test
./run_colorPicker.sh --stand-poster /tmp/kilo/rt/wb.png --report /tmp/kilo/rt/wb.txt
```

Windows:

```powershell
cd "C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker"
cmd /c build.bat
.\runtime\bin\java.exe "-Djava.awt.headless=true" -jar "color-picker.jar" --test
.\runtime\bin\java.exe -jar "color-picker.jar" --out "$env:TEMP\kilo\cp_smoke\smoke.json"
```

Ожидается: сборка без ошибок (`Built: .../color-picker.jar`), `SELF-TEST RESULT: PASS (115/115 tests)`,
запуск окна без визуальных и поведенческих регрессий, отсутствие исключений в stderr.
Тестовый процесс закрывается после проверки.

## Офлайн-режим и воспроизводимость

- Версии всех 17 зависимостей и плагинов закреплены в `pom.xml` (`<properties>`).
- Первый запуск `./mvnw ...` (или `build.sh`/`build.bat`) скачивает Maven 3.9.16 в
  `~/.m2/wrapper/dists` и плагины/зависимости в `~/.m2/repository`; сеть нужна только тогда.
- После прогрева кэша сборка работает офлайн: `./mvnw -o -q -DskipTests package` (проверено, код 0).
- Запуск приложения и тестов от сети не зависит: всё (классы, нативы, лицензии, ассеты) внутри
  `color-picker.jar`.

## Замечание про Maven/Gradle

В системе Maven/Gradle в PATH может отсутствовать — используется стандартный Maven Wrapper из
репозитория (`./mvnw`, `mvnw.cmd`). Референс (`jylos`) использует Maven, из него перенесён только
архитектурный каркас и правила.

## Windows-доработка 29.12.2026: иконка и app-image

- Мастер окна/шапки «вид модели сбоку»: кадр постера 1024×1024 (`--stand-poster ... --size 1024x1024 --yaw 0
  --pitch 7 --zoom 0.55 --theme wildberries`) → `tools/RenderIconMaster.java <poster.png> assets\app_icon_wb.png`
  (скругление углов 0.22, прозрачные углы; копия в `assets\app_icon.png`).
- Системный 3D-мастер (с 30.12.2026): прозрачный ARGB-кадр постера 1024×1024
  (`--stand-poster assets\app_icon_app.png --size 1024x1024 --yaw 35 --pitch 18 --zoom 0.58 --theme wildberries --transparent`,
  без стола и фона; вид со стороны угла с ∞ и ∯) — им пользуются Windows ICO и app-image; с 01.01.2027
  macOS ICNS/Dock собираются из мастера вида сбоку `assets/app_icon_wb.png` (`RenderIcon` по умолчанию
  `createMasterIcon`).
- Генератор многоразмерного ICO из системного 3D-мастера (`AppIconFactory.createSystemIcon(size)`/`scaleMaster`):
  `runtime\jdk\bin\java.exe "-Djava.awt.headless=true" -cp color-picker.jar tools\RenderIconIco.java assets\app_icon.ico`
  (или с явным мастером: `... RenderIconIco.java assets\app_icon.ico assets\app_icon_app.png`)
  (7 кадров 16,24,32,48,64,128 BMP DIB + 256 PNG; кадры попиксельно равны системному мастеру, прозрачные).
- `windows\build-app.bat` пересобирает jar, перегенерирует ICO и собирает исполняемое приложение
  ``windows\dist\Mac Studio Color Picker\Mac Studio Color Picker.exe`` через
  `jpackage --type app-image --icon assets\app_icon.ico --main-class ru.macstudio.colorpicker.ColorPickerApp`
  (без `--win-console`; модули java.base/java.desktop/java.prefs/java.logging/jdk.unsupported).
- `windows\build-dist.bat` копирует jar/runtime/ICO и вызывает `build-app.bat`; `run_colorPicker.bat --test`
  остаётся прежним (`.\runtime\jdk\bin\java.exe "-Djava.awt.headless=true" -jar color-picker.jar --test`
  → `SELF-TEST RESULT: PASS (120/120 tests)`).

## Две иконки и фабричные цвета из выбранной схемы (30.12.2026)

Единый источник фабричных цветов — `assets/default_scheme.json` (роли ↓∞∯∇²∂ и цикл выбранных цветов;
совпадает с цветами иконок). Смена схемы из сохранённого приложением `colors.json` и перегенерация всех
иконок одним проходом (детерминированно, с проверкой `--test`):

```text
Windows: powershell -ExecutionPolicy Bypass -File tools\apply-scheme.ps1 -ColorsJson "<colors.json>" -Name "<имя>"
macOS:   sh tools/apply-scheme.sh "$HOME/Library/Application Support/Mac Studio Color Picker/colors.json" "<имя>"
```

Подробности и ручной эквивалент (SetDefaultScheme → кадры/мастера → ICO → iconset → сборка → тесты) —
навык `.kilo/skills/colorpicker-default-colors/SKILL.md`. На macOS после смены схемы выполните
`sh mac/make-icon.sh` (или `sh mac/build-app.sh` — он сам пересоберёт jar, `.icns`, бандл и проверит
иконку в `Info.plist`/`Resources`), затем запуск для системной иконки — только
`open "mac/dist/Mac Studio Color Picker.app"`.
