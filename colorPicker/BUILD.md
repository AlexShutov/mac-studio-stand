# BUILD.md — сборка и запуск без Maven/Gradle

Проект не требует изменения системы сборки. Используются существующие скрипты
`build.bat` / `build.sh` и локальный runtime (`runtime\bin\javac.exe`, `jar.exe`,
`java.exe`) или `JAVA_HOME`/PATH с JDK 17+.

## Как собирается проект

- Компиляция: `javac --release 17 -encoding UTF-8 -cp lib\flatlaf-3.8.jar -d <temp>\classes`
  по списку всех `src/**/*.java` (рекурсивно).
- Упаковка: распаковка `lib/flatlaf-3.8.jar` во временную папку, добавление скомпилированных
  классов, лицензий FlatLaf и манифеста с `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`,
  `Multi-Release: true`; результат — `color-picker.jar` в корне приложения.
- Временная папка сборки — `%TEMP%\color_picker_build` (удаляется при успехе).

Следствия для рефакторинга:

- Новые пакеты и классы внутри `src` компилируются автоматически — **менять
  `build.bat`/`build.sh` под новую структуру пакетов не нужно**.
- Корневой класс запуска остаётся `ru.macstudio.colorpicker.ColorPickerApp` (единственный
  класс в корневом пакете).
- Внешние зависимости не добавляются; единственная библиотека — FlatLaf в `lib/`.
- Если добавляете ресурсы (например, JSON-файл палитры), учтите, что скрипты копируют только
  классы; подключение ресурсов потребует правки обоих скриптов и проверки.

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
