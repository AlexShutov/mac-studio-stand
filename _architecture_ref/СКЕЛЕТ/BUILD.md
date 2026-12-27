# BUILD.md — сборка и запуск без Maven/Gradle

Каркас не требует изменения системы сборки. Используются существующие скрипты
`build.bat` / `build.sh` и локальный runtime (`runtime\bin\javac.exe`, `jar.exe`,
`java.exe`) или `JAVA_HOME`/PATH с JDK 17+.

## Как собирается проект

- Компиляция: `javac --release 17 -encoding UTF-8 -cp lib\flatlaf-3.8.jar -d <temp>\classes`
  по списку всех `src/**/*.java` (список строится рекурсивно PowerShell-строкой в `build.bat`).
- Упаковка: распаковка `lib\flatlaf-3.8.jar` во временную папку, добавление
  скомпилированных классов, лицензии FlatLaf, манифеста с
  `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`, `Multi-Release: true`;
  результат — `color-picker.jar` в корне приложения.
- Временная папка сборки — `%TEMP%\color_picker_build` (удаляется при успехе).

Следствия для рефакторинга:

- Новые пакеты и классы внутри `src` компилируются автоматически — **менять
  `build.bat` под новую структуру пакетов не нужно**.
- Корневой класс запуска должен остаться `ru.macstudio.colorpicker.ColorPickerApp`
  (или манифест нужно осознанно обновить в `build.bat` и `build.sh` одновременно).
- Внешние зависимости не добавляются; единственная библиотека — FlatLaf в `lib/`.
- Если добавляете ресурсы (например, JSON-файл палитры в `resources`), учтите, что
  текущий `build.bat` копирует только классы; подключение ресурсов потребует
  правки скрипта сборки и проверки обоих вариантов (`build.bat` и `build.sh`).

## Обязательная проверка после изменений

```powershell
cd "C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker"
.\build.bat
.\run_colorPicker.bat --test
.\run_colorPicker.bat            # ручная проверка GUI
```

Ожидается: сборка без ошибок, `SELF-TEST RESULT: PASS (N/N tests)`, запуск окна
без визуальных и поведенческих регрессий.

## Замечание про Maven/Gradle

В среде нет Maven/Gradle в PATH; переход на них не требуется и не проверялся.
Референс (`jylos`) использует Maven, но из него переносится только архитектурный
каркас и правила, а не система сборки.
