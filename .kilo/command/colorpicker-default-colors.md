---
description: Сделать выбранную в colorPicker схему цветов фабричной и перегенерировать обе иконки (вид сбоку + прозрачный 3D ∞/∯), ICO, iconset и тесты.
---

Загрузи навык `colorpicker-default-colors` и следуй ему: найди `colorPicker/colors.json` пользователя (Windows: папка colorPicker/`--out`, macOS `.app`: `~/Library/Application Support/Mac Studio Color Picker/colors.json`), запусти `tools/apply-scheme.ps1` (Windows) или `tools/apply-scheme.sh` (macOS/Linux) из папки `colorPicker`, затем на macOS выполни `sh mac/build-app.sh` и проверь запуск через `open "mac/dist/Mac Studio Color Picker.app"`. Отчитайся значениями схемы, SHA256 и результатом `--test`.
