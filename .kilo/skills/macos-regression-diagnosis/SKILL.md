---
name: macos-regression-diagnosis
description: Запусти диагностику регрессии macOS в colorPicker. Использовать, когда на Mac сломалось положение виджетов, палитра слева/вкладки «Визуализация» и «Назначение цветов окнам 1–44» вернулись, или кнопки/клики срабатывают со второго раза; проверить ветку и артефакты, найти старую сборку, пересобрать из main и проверить.
---

# Диагностика macOS-регрессии colorPicker

Выполни процедуру сам, команды ниже — для терминала агента. Не проси пользователя копировать их.
Ничего не коммить и не делай `git reset --hard`; чужие незакоммиченные изменения не трогай.
Ветку `agent/2026-12-28-macos-port` не удаляй.

Симптомы старой сборки: вкладки «Визуализация» / «Назначение цветов окнам 1–44», палитра
слева вертикальной колонкой, шапка на всю ширину; кнопки требуют второго клика. В актуальном
`main` этого быть не должно: раскладка docked (шапка над левой колонкой 3D, справа сверху вниз
«Цвет» → «Список выбранных цветов» → «Палитра проекта» → «Назначение цветов окнам 1–44»),
вкладок нет, тема по умолчанию `wildberries`, клики с первого раза (MAC-13 `fab7cbd`, MAC-16
`3de5ecc`, раскладка MAC-22 `8f4ddbb`).

## 1. Проверка git-состояния

Из корня репозитория (или из `colorPicker`, если открыт он):

```sh
REPO="$(git rev-parse --show-toplevel)"
APP="$REPO/colorPicker"
cd "$APP"
git status --short --branch
git rev-parse HEAD && git log -1 --oneline
git fetch origin
git rev-parse origin/main
git merge-base --is-ancestor fab7cbd HEAD && echo MAC13_ACTIVATE_OK || echo MAC13_MISSING
git merge-base --is-ancestor 3de5ecc HEAD && echo MAC16_CLICKGESTURE_OK || echo MAC16_MISSING
git merge-base --is-ancestor 8f4ddbb HEAD && echo MAC22_DOCKED_LAYOUT_OK || echo MAC22_MISSING
git merge-base --is-ancestor 8a60eef main && echo MACOS_PORT_ALREADY_IN_MAIN || echo MACOS_PORT_NOT_IN_MAIN
```

`origin/agent/2026-12-28-macos-port` — историческая ветка, уже влитая в `main`; её не нужно
мержить. Если `HEAD` не содержит эти коммиты или это старая ветка (`colorPicker-history` и т.п.) —
зафиксируй это как причину. Проверка кода в рабочем дереве:

```sh
git grep -n "mouseClicked" -- src || echo NO_MOUSECLICKED_OK
git grep -n "ClickGesture" -- src | head -5
git grep -n "activateApp" -- src
```

В актуальном коде `mouseClicked` в `src` нет (или он не используется для кликов), есть
`ClickGesture` и `activateApp()` в `StandRenderEngine`.

## 2. Проверка реально запущенного приложения на Mac

```sh
ps -axo pid,comm,args | grep -iE "Mac Studio Color Picker|color-picker\.jar|java" | grep -v grep
```

Для найденного PID приложения:

```sh
lsof -p <PID> | grep -E "color-picker\.jar|\.app"
```

Найди все копии бандла и старые артефакты:

```sh
mdfind "kMDItemFSName == 'Mac Studio Color Picker.app'" 2>/dev/null
find "$HOME/Applications" "$HOME/Desktop" "$HOME/Downloads" "$HOME/Documents" \
  -maxdepth 6 -name "Mac Studio Color Picker.app" 2>/dev/null
ls -ld "$APP/target" "$APP/mac/dist" "$APP/mac/build" "$APP/color-picker.jar" 2>/dev/null
```

Сравни jar репозитория с jar внутри запущенного бандла:

```sh
BUNDLE="<путь к запущенному/найденному .app>"
shasum -a 256 "$APP/color-picker.jar" "$BUNDLE/Contents/app/color-picker.jar" 2>/dev/null
ls -l "$APP/color-picker.jar" "$BUNDLE/Contents/app/color-picker.jar" 2>/dev/null
```

Объективный признак старой сборки — классы в jar бандла:

```sh
unzip -l "$BUNDLE/Contents/app/color-picker.jar" | grep -E "StandTabsCard|ClickGesture|DockedColumnsLayout|ColorPickerLayoutState"
```

Старый jar содержит `StandTabsCard.class` и не содержит `ClickGesture.class`/`DockedColumnsLayout.class`;
актуальный — без `StandTabsCard`, содержит `ClickGesture` и `DockedColumnsLayout`.

## 3. Устранение stale-сборки и пересборка из main

Если диагностика показала старый артефакт/checkout (типичный случай):

1. Закрой все старые экземпляры приложения (по PID из шага 2 или `osascript -e 'tell application "Mac Studio Color Picker" to quit'`).
2. Перейди на свежий `main` без потери чужих правок:
   ```sh
   cd "$APP"
   git status --short --branch
   git checkout main && git pull --ff-only origin main
   git rev-parse HEAD && git log -1 --oneline   # должно быть e34b6ad или новее
   ```
3. Удали только генерируемые артефакты (не `colors.json`, не `assets`):
   ```sh
   rm -rf target mac/dist mac/build color-picker.jar
   ```
4. Пересобери `.app` штатным скриптом (он сам запускает `build.sh`, делает `AppIcon.icns` и jpackage):
   ```sh
   sh mac/build-app.sh
   ```
5. Прогони self-test и проверь подпись/содержимое:
   ```sh
   ./run_colorPicker.sh --test        # ожидается SELF-TEST RESULT: PASS (актуально 115/115)
   codesign --verify --deep --strict "mac/dist/Mac Studio Color Picker.app"
   shasum -a 256 color-picker.jar "mac/dist/Mac Studio Color Picker.app/Contents/app/color-picker.jar"
   unzip -l "mac/dist/Mac Studio Color Picker.app/Contents/app/color-picker.jar" | grep -E "StandTabsCard|ClickGesture|DockedColumnsLayout"
   ```
6. Запусти новый бандл и убедись, что процесс использует именно его:
   ```sh
   open "$APP/mac/dist/Mac Studio Color Picker.app"
   sleep 2
   ps -axo pid,comm,args | grep -iE "Mac Studio Color Picker|color-picker\.jar" | grep -v grep
   ```
   В выводе `ps`/`lsof` должен быть путь нового бандла и совпадающий SHA256 jar.

## 4. Проверка результата

- Визуально: шапка только над левой колонкой; слева 3D; справа сверху вниз «Цвет» → «Список
  выбранных цветов» → «Палитра проекта» → «Назначение цветов окнам 1–44»; вкладок
  «Визуализация / Назначение цветов окнам 1–44» нет; тема `wildberries`.
- Кнопки «Остановить/Влево/Вправо/Отстыковать», свотчи палитры и слоты срабатывают с первого
  клика; вращение модели мышью работает.
- Если после запуска нового бандла всё ещё старый вид — значит запущен другой бинарник/копия
  `.app`; найди PID/путь/SHA по шагу 2, закрой его и запусти новый бандл заново.
- Если свежий `main` (после чистого rebuild) сам воспроизводит поломку — это кодовая регрессия:
  зафиксируй HEAD, ветку, скриншот, ошибки, проверь последние диффы и сообщи причину; не меняй
  архитектуру вслепую.

## 5. Формат ответа пользователю

Коротко по-русски:
1. Диагноз: старая сборка/старый checkout или регрессия в свежем main (с доказательством:
   HEAD/ветка, PID, путь бандла, SHA256 jar, наличие `StandTabsCard`).
2. Что сделано: checkout/rebuild/запуск (или почему не потребовалось).
3. Результат `--test`, `codesign`, SHA256, визуальная проверка раскладки и кликов.
4. Если проблема осталась — что именно и где смотреть дальше.
