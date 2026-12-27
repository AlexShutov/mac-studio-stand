# СКЕЛЕТ — домен-независимый каркас слоистой Java Swing архитектуры

Извлечён из референса `RGiskard7/jylos` (MIT) и адаптирован под наше приложение
(`ru.macstudio.colorpicker`, Java 17, Swing/Java2D + FlatLaf, сборка `build.bat`,
самописный `SelfTest`). Чужой доменной логики здесь нет.

## Состав

| Файл | Назначение | Как использовать |
|------|------------|------------------|
| `AGENTS.md` | правила для агента: слои, зависимости, именование, DI, ошибки, тесты, сборка, чек-лист | положить в корень приложения (или объединить с существующим `AGENTS.md` проекта) до начала рефакторинга |
| `ARCHITECTURE.md` | описание слоёв, направлений зависимостей, портов/адаптеров, use-case'ов, presentation, composition root, рецепт разбора god-классов, антипаттерны | положить в корень приложения как архитектурный контракт; на него ссылаются `AGENTS.md` и guard-тест |
| `TESTING.md` | протокол самопроверок без JUnit: красный→зелёный, характеризация, виды проверок, отчёт | положить в корень приложения; использовать в задачах рефакторинга |
| `BUILD.md` | как устроена сборка `build.bat`, почему новые пакеты не требуют правки скрипта, обязательная проверка после изменений | прочитать перед правками; при переходе на Maven/Gradle — обновить осознанно |
| `templates/domain/package-info.java` | пример package-info доменного слоя | скопировать в `src/ru/macstudio/colorpicker/domain/package-info.java` |
| `templates/data/package-info.java` | пример package-info слоя данных | скопировать в `.../data/package-info.java` |
| `templates/presentation/package-info.java` | пример package-info слоя представления | скопировать в `.../presentation/package-info.java` |
| `templates/domain/exception/StorageException.java` | unchecked-исключение хранилища | скопировать в `domain/exception/` |
| `templates/domain/port/ColorStateRepository.java` | порт загрузки/сохранения состояния | скопировать в `domain/port/`; реализовать в `data/json/JsonColorStateRepository` |
| `templates/domain/port/PaletteSource.java` | порт источника палитры | скопировать в `domain/port/`; `PaletteColor` — доменная запись в `domain/model`; реализовать в `data/palette/BuiltInPaletteSource` |
| `templates/presentation/view/ColorPickerView.java` | узкий интерфейс отрисовки (порт окна для контроллера) | скопировать в `presentation/view/`; реализовать в `ColorPickerFrame` |
| `templates/presentation/controller/ColorPickerViewModel.java` | неизменяемый снимок состояния для отрисовки | скопировать в `presentation/controller/` и дополнить полями по потребностям UI |
| `templates/presentation/controller/StatusMessage.java` | статус статусной строки (текст + уровень) | скопировать в `presentation/controller/` |
| `templates/app/CompositionRootExample.java` | образец ручной сборки зависимостей | ориентир для `ColorPickerApp`; код в комментарии — пример порядка связывания |
| `templates/tests/ArchitectureGuard.java` | guard-тест запретов импортов в стиле SelfTest | скопировать в `testing/` и подключить проверку в `SelfTest.run()` (ожидается 0 нарушений) |

## Порядок применения (кратко)

1. Прочитать `AGENTS.md`, `ARCHITECTURE.md`, `TESTING.md`, `BUILD.md`.
2. Скопировать `package-info.java` и шаблоны портов/исключений в `src`.
3. Зафиксировать текущее поведение существующими 16 тестами (`--test` PASS) —
   это характеризующая сетка перед рефакторингом.
4. Переносить код по слоям снизу вверх: домен → порты/адаптеры данных →
   presentation/контроллер → разбор god-классов → composition root.
5. После каждого шага: `build.bat`, `--test`, ручная проверка GUI; поведение и
   внешний вид не меняются.
6. Добавить `ArchitectureGuard` в SelfTest и держать его зелёным.

Все шаблоны `*.java` в `templates/` — заготовки для копирования в `src`;
они не компилируются из папки `_architecture_ref` и требуют доменных классов,
которые появятся при рефакторинге.
