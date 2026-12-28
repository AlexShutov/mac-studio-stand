# Проверка на macOS (Apple Silicon) — финальный чек-лист

1. `java -XshowSettings:properties -version` в Terminal должно показывать `os.arch = aarch64` (arm64, не Rosetta/x86_64).
2. В папке colorPicker: `./build.sh` — ожидание: `Built: .../color-picker.jar`.
3. `./run_colorPicker.sh --test` — ожидание: `SELF-TEST RESULT: PASS (85/85 tests)`, код возврата 0.
4. `./run_colorPicker.sh --stand-poster /tmp/stand_mac.png --report /tmp/stand_mac.txt` — ожидание:
   `Poster written: ...` и в отчёте `/tmp/stand_mac.txt` строка `Color check: 48/48 OK`, код возврата 0.
5. GUI-смоук на macOS: запустить `.app` (или `./run_colorPicker.sh --out /tmp/colors_mac.json`;
   временный файл, не трогать реальный `colors.json`). Проверить:
   - окно стартует `[12,44,1704,1031]` логических на экране 1728×1117 (меню-бар 38) — **не** 900×754;
     нативная рамка окна (traffic lights); вкладок нет, левая половина — 3D-визуализация (модель
     вращается, 9°/с), правая — прокручиваемая колонка таблиц цветов в порядке: «Цвет», «Список
     выбранных цветов», «Палитра проекта» той же ширины, ниже «Назначение цветов окнам 1–44»
     (прокручивается); все карточки доступны без регрессий;
   - кнопки: «Остановить/Продолжить» останавливает и возобновляет вращение в последнем направлении;
     «Влево»/«Вправо» во вращении меняют направление, в остановке поворачивают на 5°; в полосе видно
     «кадр N мс» ≤ 18; 3D вращается;
   - выход: красная кнопка окна завершает процесс; «Отстыковать» → Cmd+Q → код 0 → повторный запуск
     отстыкованным → «Пристыковать»;
   - Backspace и Delete удаляют выбранный слот списка;
   - колесо/трекпад — зум в остановке (дробные щелчки), natural scrolling не инвертируется;
   - Ctrl+клик — меню слота; Shift+drag — панорама ±80 мм; двойной клик сбрасывает позу к канонической;
   - сворачивание/Cmd+H — кадры не рисуются, после разворачивания возобновляются; закрытие отдельного
     окна визуализации возвращает панель в главное окно;
   - смена цвета пишет в `~/Library/Application Support/Mac Studio Color Picker/colors.json`;
     `--out /tmp/x.json` пишет туда (приоритет `--out`);
   - смешанный DPI (дисплей 1x и Retina): кадр чёткий, иначе записать в BUGS;
   - клик по вырезу (окно/знак) останавливает вращение и выделяет его цвет; уменьшение окна,
     отстыковка/пристыковка и прокрутка работают без регрессий; stdout/stderr без исключений.
6. `unzip -l lib/lwjgl-glfw-3.3.3-natives-macos-arm64.jar | grep async` — ожидание: строка с `glfw_async`.
7. Производительность и замер кадра (чекпоинт №2, T5.2 п.4): при вращении в левой половине окна в панели
   кнопок видно «кадр N мс»; N ≤ 18 мс на Apple Silicon (цель приёмки ≥30 fps; ориентир Windows: 60 fps,
   avg ≈1–2 мс). Нажать «Остановить»: вращение останавливается, значение «кадр» перестаёт меняться (кадры не
   рисуются), в Мониторинге активности (Activity Monitor) загрузка процесса ≈1–2 % CPU или ниже; правка цвета
   или шаг кнопкой сразу рисует кадр. Нажать «Отстыковать», растянуть отдельное окно до 1920×1080: кадр
   строится, N ≤ 25 мс (размер буфера — физические пиксели экрана, внутренний масштаб ограничен статическим
   пределом 5 Мп); вернуть 960×640.

8. SpaceMouse на macOS (hid4java/hidapi через IOHIDManager): hidapi может потребовать разрешение
   «Input Monitoring» для процесса java (Системные настройки → Конфиденциальность и безопасность →
   Мониторинг ввода; после пересборки `.app`/jar разрешение нужно выдавать заново); проверить, что
   `darwin-aarch64/libhidapi.dylib` из jar загружается (arm64, ad-hoc-подпись натива). Запустить
   `./run_colorPicker.sh --spacemouse-probe 10` — устройство
   должно перечислиться с usage page 1/usage 8, дескриптором и живыми сырыми/нормализованными осями;
   в GUI — все 6 осей вращают/панорамируют/зумят только при фокусе окна визуализации (как в Creality
   Print/OrcaSlicer: Rx — вертикальная орбита, Rz — горизонтальная, Ry — крен камеры, X — панорама,
   Y — зум, Z — панорама вверх; полный ввод ≈240°/с), ложные колёсные события драйвера при повороте
   вокруг X не дают зум до вращения, кнопка 1 — остановка/продолжить, кнопка 2 — сброс вида,
   отключение и подключение ресивера восстанавливает ввод.

Результаты (что увидели) записать в docs/BUGS.md строками «MAC-CHECK-T0: ...», «MAC-CHECK-T5: ...» (п.7)
и «MAC-CHECK-T7: ...» (итог финального чек-листа).

Статус на 28.12.2026 (п.28):
- MAC-CHECK-T0: автоматические проверки выполнены — JDK 21 LTS arm64 (`os.arch = aarch64`),
  `sh build.sh` → `Built: .../color-picker.jar`, `--test` на jar → `SELF-TEST RESULT: PASS (85/85 tests)`
  (22 Domain, 14 Data, 43 Presentation, 6 ArchitectureGuard), постер
  `--stand-poster /tmp/p.png --report /tmp/r.txt` → `Poster written: /tmp/p.png (1210x250)`,
  `White clip check: OK (0 clipped pixels)`, `Color check: 48/48 OK`, код 0.
- MAC-CHECK-T5: автоматические проверки выполнены (сборка, `--test` 85/85 на jar, постер 48/48);
  ручные GUI-замеры (кадр ≤ 18 мс, отстыковка 1920×1080 и др.) ждут пользователя.
- MAC-CHECK-T7: `sh mac/build-app.sh` проходит целиком (код 0): `codesign --verify --deep --strict`
  код 0; `plutil -p Info.plist`: `CFBundleIdentifier = ru.macstudio.colorpicker`,
  `LSApplicationCategoryType = public.app-category.utilities`, `NSHighResolutionCapable` = `"true"`,
  `LSMinimumSystemVersion = 10.11`; cfg содержит `java-options=-Dcolorpicker.app=true`.
  `.app` `--test`: из `colorPicker/` → `SELF-TEST RESULT: FAIL (84/85)` (единственный FAIL
  `output path normalization and colorPicker directory target -> default path under cwd`: в `.app`
  задано `-Dcolorpicker.app=true`, поэтому `resolveDefault` → `~/Library/Application Support/Mac Studio
  Color Picker/colors.json`, а не `<cwd>/colors.json`); из другого cwd (`/tmp`) → `FAIL (83/85)`:
  тот же FAIL + `architecture guard: root package contains only ColorPickerApp -> source root not
  found: /.../src/ru/macstudio/colorpicker` — расхождение с ожиданием плана «PASS 85/85 из
  colorPicker» задокументировано.
- Ручные пункты (п.5–8: GUI, колесо/трекпад, Cmd+Q, Application Support, смешанный DPI,
  `--spacemouse-probe 10`) ждут пользователя. Windows-регрессия (п.29) и windows-обёртки (п.20) —
  PENDING (ожидает Windows-машину).
