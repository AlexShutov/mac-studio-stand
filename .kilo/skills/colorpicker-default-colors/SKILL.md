---
name: colorpicker-default-colors
description: Выбрать схему цветов в приложении colorPicker и сделать её фабричной по умолчанию: записать assets/default_scheme.json из colors.json, перегенерировать обе иконки (вид сбоку для окна/шапки/иконки macOS ICNS+Dock и прозрачный 3D-вид со стороны угла ∞/∯ для Windows ICO/app-image), iconset/.icns и проверить тесты. Используется для задач «дефолтные цвета как на иконке», «сменить фабричную схему цветов», «перегенерировать иконки из схемы».
---

# Фабричная схема цветов и иконки colorPicker

Скилл превращает сохранённую пользователем схему (`colors.json`) в единственный источник цветов по умолчанию и в обе иконки приложения. Работает для любой схемы; код менять не нужно.

## Что где лежит

- Репозиторий: `C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр`, приложение `colorPicker/`.
- Единственный источник фабричных цветов: `colorPicker/assets/default_scheme.json` (роли `main_colors` и цикл `selected_colors`). Его читает `JsonDefaultColorSchemeSource` → `PaletteService.defaultScheme()` → `ColorSelectionService.loadOrDefault()` (свежий запуск без `colors.json`) и постер без `--colors`.
- Мастера иконок:
  - `assets/app_icon_wb.png` = `assets/app_icon.png` — вид сбоку (окно, шапка `BrandMark`, диалоги, темы WB/dark; с 01.01.2027 также иконка macOS: ICNS бандла и Dock — см. «иконка похожа на ту, что внутри приложения»);
  - `assets/app_icon_app.png` — прозрачный ARGB 1024×1024, 3D-вид со стороны угла со знаками ∞ и ∯ (Windows ICO и app-image).
- Генераторы: `tools/RenderIconMaster.java` (скругление углов мастера сбоку), `tools/RenderIconIco.java` (ICO 16..256 из системного 3D-мастера), `mac/tools/RenderIcon.java` (10 PNG iconset 16..1024 из мастера вида сбоку по умолчанию `createMasterIcon`; можно передать явный мастер), `tools/SetDefaultScheme.java` (нормализует colors.json → default_scheme.json), скрипты `tools/apply-scheme.ps1` (Windows) и `tools/apply-scheme.sh` (macOS/Linux).
- Параметры кадров иконок (зафиксированы в скриптах):
  - вид сбоку: `--size 1024x1024 --yaw 0 --pitch 7 --zoom 0.55 --theme wildberries` → `RenderIconMaster` (радиус углов 0.22);
  - система: `--size 1024x1024 --yaw 35 --pitch 18 --zoom 0.58 --theme wildberries --transparent` (фон и синтетический стол прозрачны, знаки ∞ и ∯ читаемы).

## Текущая схема с иконки (30.12.2026)

| Роль | Знак | Цвет | Пресет |
|---|---|---|---|
| BACKLIGHT | ↓ | `#00F0FF` | A2 Кибер-циан |
| INFINITY | ∞ | `#00F0FF` | A2 Кибер-циан |
| CLOSED_DOUBLE_INTEGRAL | ∯ | `#007FFF` | C1 Лазурный |
| LAPLACIAN | ∇² | `#7ED957` | D1 Весенняя зелень |
| PARTIAL_DERIVATIVE | ∂ | `#FF6B00` | A6 Неон оранжевый |

Цикл выбранных цветов (окна 1–44 повторяют по кругу): `#00F0FF` (A2) → `#CB11AB` (B2 Маджента WB) → `#FCEE0A` (A1 Неон жёлтый).

## Где взять colors.json пользователя

Сначала пользователь выбирает цвета в приложении (5 ролевых слотов и список выбранных цветов); приложение само пишет `colors.json`. Не редактируйте реальный файл пользователя без его выбора.

- Windows (запуск из папки `colorPicker` через `run_colorPicker.bat` или `run_colorPicker.bat --out <путь>`): обычно `<папка colorPicker>\colors.json` либо путь из `--out` / `%COLOR_PICKER_OUT%`; у app-image (`windows\dist\...`) файл лежит в рабочей папке запуска. Поиск при необходимости:
  ```powershell
  Get-ChildItem -Path "C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker" -Filter colors.json
  Get-ChildItem -Path "$env:USERPROFILE\Documents","$env:LOCALAPPDATA","$env:APPDATA" -Recurse -Filter colors.json -ErrorAction SilentlyContinue
  ```
- macOS:
  - запуск через `.app`: `~/Library/Application Support/Mac Studio Color Picker/colors.json`;
  - запуск jar/скриптом: `<рабочая папка запуска>/colors.json` или путь `--out`.
  ```sh
  ls -l "$HOME/Library/Application Support/Mac Studio Color Picker/colors.json"
  ```
- Явный путь всегда можно передать аргументом скрипту/инструменту.

## Быстрый способ (скрипт делает всё)

Предварительно один раз соберите jar после правок кода (`cmd /c build.bat` на Windows или `sh build.sh` на macOS/Linux) и запускайте скрипты из папки `colorPicker`.

Windows:
```powershell
cd "C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker"
powershell -ExecutionPolicy Bypass -File tools\apply-scheme.ps1 -ColorsJson "C:\путь\к\colors.json" -Name "моя-схема"
```

macOS/Linux:
```sh
cd /путь/к/colorPicker
sh tools/apply-scheme.sh "$HOME/Library/Application Support/Mac Studio Color Picker/colors.json" "моя-схема"
```

Скрипт детерминированно выполняет: `SetDefaultScheme` → сборка jar → кадр сбоку → `RenderIconMaster` → копия `app_icon.png` → прозрачный кадр 3D → `RenderIconIco` → проверка 10 PNG iconset → финальная сборка jar → `--test` → SHA256 файлов. На macOS при наличии `iconutil` дополнительно вызывает `mac/make-icon.sh` и печатает SHA256 `.icns`.

## Ручной эквивалент (те же команды по шагам)

Задайте `JAVA` (Windows: `runtime\bin\java.exe` или `runtime\jdk\bin\java.exe`; macOS: `java` или `$JAVA_HOME/bin/java`) и работайте из `colorPicker/`.

1. Записать фабричную схему из выбранного `colors.json`:
   ```text
   java -Djava.awt.headless=true -cp color-picker.jar tools/SetDefaultScheme.java <colors.json> --out assets/default_scheme.json --name моя-схема
   ```
2. Пересобрать jar (код + ресурсы):
   ```text
   Windows: cmd /c build.bat      macOS/Linux: sh build.sh
   ```
3. Мастер вида сбоку (окно/шапка):
   ```text
   java -Djava.awt.headless=true -jar color-picker.jar --stand-poster "$TMP/side.png" --size 1024x1024 --yaw 0 --pitch 7 --zoom 0.55 --theme wildberries --colors assets/default_scheme.json
   java -Djava.awt.headless=true -cp color-picker.jar tools/RenderIconMaster.java "$TMP/side.png" assets/app_icon_wb.png
   cp assets/app_icon_wb.png assets/app_icon.png
   ```
4. Прозрачный системный 3D-мастер (угол ∞/∯):
   ```text
   java -Djava.awt.headless=true -jar color-picker.jar --stand-poster assets/app_icon_app.png --size 1024x1024 --yaw 35 --pitch 18 --zoom 0.58 --theme wildberries --transparent --colors assets/default_scheme.json
   ```
5. Windows ICO из 3D-мастера:
   ```text
   java -Djava.awt.headless=true -cp color-picker.jar tools/RenderIconIco.java assets/app_icon.ico assets/app_icon_app.png
   ```
6. macOS iconset/icns:
   ```text
   Для проверки PNG (macOS, вид сбоку): java -Djava.awt.headless=true -cp color-picker.jar mac/tools/RenderIcon.java "$TMP/AppIcon.iconset" assets/app_icon_wb.png
   Полный .icns на macOS: sh mac/make-icon.sh   (проверяет свежесть jar относительно assets/app_icon_wb.png, 10 PNG и magic/size .icns)
   Бандл .app и проверка CFBundleIconFile в Info.plist + совпадения иконки: sh mac/build-app.sh
   ```
7. Финальная сборка jar (встраивает новые схему, мастера и ICO) и тесты:
   ```text
   Windows: cmd /c build.bat ; runtime\bin\java.exe "-Djava.awt.headless=true" -jar color-picker.jar --test
   macOS/Linux: sh build.sh ; java -Djava.awt.headless=true -jar color-picker.jar --test
   ```
   Ожидание: `SELF-TEST RESULT: PASS` (тесты проверяют равенство дефолтного состояния схеме, прозрачность/цвета 3D-мастера, попиксельное совпадение Windows ICO с системным мастером, macOS iconset — с мастером вида сбоку и сохраняют совместимость со старой миграцией JSON).

## Проверка результата и откат

- Повторный запуск скрипта даёт те же SHA256 (детерминизм рендера и генераторов). На эталонной схеме 30.12.2026:
  `default_scheme.json 568C5A1B…`, `app_icon_wb.png = app_icon.png CA707A66…`, `app_icon_app.png 136D8270…`, `app_icon.ico EE71F7BF…`.
- Постер с прозрачным фоном печатает `Color check: 23/23 OK` (стол исключён), обычный постер — `48/48 OK`; оба без исключений.
- На macOS иконка Dock/Finder — вид сбоку (ICNS бандла из `app_icon_wb.png`): после генерации пересоберите `sh mac/make-icon.sh` и `sh mac/build-app.sh`; `./run_colorPicker.sh` сам предпочитает свежий `.app` (совпадает jar по `cmp`) и запускает его бинарник, поэтому Dock получает иконку приложения; устаревший/отсутствующий `.app` откатывается на `java -Xdock:icon=./assets/app_icon_wb.png -jar` (Dock может показать стандартную Java). `ColorPickerApp.prepareMacDockIcon()` ставит `apple.awt.application.icon` из временного PNG мастера до инициализации AWT.
- Откат: вернуть прежние `assets/default_scheme.json`, `assets/app_icon_wb.png`, `assets/app_icon.png`, `assets/app_icon_app.png`, `assets/app_icon.ico` из git и пересобрать jar обёрткой сборки.
- Не трогайте реальный `colors.json` пользователя при проверках: используйте `--out` во временный путь. Архитектурные ограничения проекта (`colorPicker/AGENTS.md`) не нарушаются: инструменты лежат в `tools/` и `mac/tools/`.
