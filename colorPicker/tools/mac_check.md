# Проверка на macOS (Apple Silicon)

1. `java -version` в Terminal должно показывать arm64 (не Rosetta/x86_64).
2. В папке colorPicker: `./build.sh` — ожидание: `Built: .../color-picker.jar`.
3. `./run_colorPicker.sh --test` — ожидание: `SELF-TEST RESULT: PASS (N/N tests)`.
4. `./run_colorPicker.sh --stand-poster /tmp/stand_mac.png --size 960x640` — ожидание: `Poster written: ...`.
5. `./run_colorPicker.sh --stand-spike` — ожидание: окно с вращающейся моделью; клик по вырезу останавливает и
   показывает сообщение; закрытие окна завершает процесс.
6. `unzip -l lib/lwjgl-glfw-3.3.3-natives-macos-arm64.jar | grep async` — ожидание: строка с `glfw_async`.
Результаты (что увидели) записать в docs/BUGS.md строкой «MAC-CHECK-T0: ...».
