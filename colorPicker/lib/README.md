# Сторонние библиотеки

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
| hid4java-0.8.0.jar | 0.8.0 | MIT | прямой HID SpaceMouse (hidapi; нативы Windows x64 и macOS) |
| jna-5.14.0.jar | 5.14.0 | LGPL-2.1/Apache-2.0 | JNA для hid4java (`jnidispatch` в jar) |

Лицензии в `lib/`: `LICENSE-FlatLaf-Apache-2.0.txt`, `LICENSE-libGDX-Apache-2.0.txt`,
`LICENSE-LWJGL-BSD-3-Clause.txt`, `NOTICE-FlatLaf.txt`, `LICENSE-hid4java-MIT.txt`,
`LICENSE-hidapi-BSD-3-Clause.txt`; у JNA и FlatLaf лицензии находятся внутри их jar.
Загрузка и проверка сумм: `python tools\fetch_libs.py` (закреплено в `tools\libs.lock`, всего 16 jar).
Нативы mac x64 не включаются: у LWJGL файлы разных платформ называются одинаково, в одном jar возможна только одна
архитектура macOS. Поддерживается Apple Silicon (arm64).
