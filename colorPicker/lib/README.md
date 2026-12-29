# Лицензии и уведомления сторонних библиотек

Jar-зависимости больше не хранятся в `lib/` — они скачиваются из Maven Central
по координатам в `pom.xml` и упаковываются в fat-jar плагином `maven-shade-plugin`.
В `lib/` остались только тексты лицензий и уведомлений, которые при сборке копируются
в `META-INF/` итогового `color-picker.jar`.

| Зависимость (Maven Central) | Версия | Лицензия | Назначение |
|---|---|---|---|
| `com.formdev:flatlaf` | 3.8 | Apache-2.0 | тема Swing |
| `com.badlogicgames.gdx:gdx` | 1.14.2 | Apache-2.0 | LibGDX: окно, GL-контекст, цикл |
| `com.badlogicgames.gdx:gdx-jnigen-loader` | 2.5.2 | Apache-2.0 | загрузчик натив libGDX |
| `com.badlogicgames.gdx:gdx-backend-lwjgl3` | 1.14.2 | Apache-2.0 | LWJGL3-бэкенд LibGDX |
| `com.badlogicgames.gdx:gdx-platform:natives-desktop` | 1.14.2 | Apache-2.0 | нативная libgdx |
| `org.lwjgl:lwjgl` (+ классификаторы `natives-windows`, `natives-macos-arm64`) | 3.3.3 | BSD-3-Clause | ядро LWJGL |
| `org.lwjgl:lwjgl-glfw` (+ те же нативы) | 3.3.3 | BSD-3-Clause | GLFW (окно/контекст) |
| `org.lwjgl:lwjgl-opengl` (+ те же нативы) | 3.3.3 | BSD-3-Clause | вызовы OpenGL |
| `org.lwjgl:lwjgl-openal` | 3.3.3 | BSD-3-Clause | только классы (аудио выключено), нативы не нужны |
| `org.hid4java:hid4java` | 0.8.0 | MIT | прямой HID SpaceMouse (hidapi; нативы Windows x64 и macOS) |
| `net.java.dev.jna:jna` | 5.14.0 | LGPL-2.1/Apache-2.0 | JNA для hid4java (`jnidispatch` в jar) |

Файлы в `lib/`: `LICENSE-FlatLaf-Apache-2.0.txt`, `LICENSE-libGDX-Apache-2.0.txt`,
`LICENSE-LWJGL-BSD-3-Clause.txt`, `NOTICE-FlatLaf.txt`, `LICENSE-hid4java-MIT.txt`,
`LICENSE-hidapi-BSD-3-Clause.txt`. Лицензии JNA и FlatLaf входят внутрь их jar
и при сборке в итоговый jar не копируются (свои тексты `LICENSE-*`/`NOTICE-*` — копируются в `META-INF/`).

Нативы mac x64 не включаются: у LWJGL файлы разных платформ называются одинаково, в одном jar возможна только одна
архитектура macOS. Поддерживается Apple Silicon (arm64).
