# -*- coding: utf-8 -*-
"""Применить профиль матовой (рассеивающей) печати PETG к .3mf проекту Creality Print / Orca Slicer.

Меняет только Metadata/project_settings.config внутри архива .3mf; геометрия, тарелки
и остальные файлы сохраняются. Все параметры профиля — именованные константы CAPS ниже.
"""
import argparse
import json
import os
import shutil
import sys
import zipfile

# ---------------------------------------------------------------------------
# Все параметры профиля (правьте только эти константы)
# ---------------------------------------------------------------------------
PROFILE_TITLE = "матовый (рассеивающий) PETG"

SETTINGS_ENTRY = "Metadata/project_settings.config"
BACKUP_SUFFIX = ".bak"
TEMP_SUFFIX = ".tmp_apply_matte_profile"
JSON_INDENT = 4

LAYER_HEIGHT_MM = 0.20
WALL_LOOPS = 2
TOP_SHELL_LAYERS = 3
BOTTOM_SHELL_LAYERS = 2
SPARSE_INFILL_DENSITY_PERCENT = "20%"
SPARSE_INFILL_PATTERN = "gyroid"
INTERNAL_SOLID_INFILL_PATTERN = "monotonic"

PART_FAN_MIN_PERCENT = 50
PART_FAN_MAX_PERCENT = 50

OUTER_WALL_SPEED_MM_S = 60
INNER_WALL_SPEED_MM_S = 70
SPARSE_INFILL_SPEED_MM_S = 70
INTERNAL_SOLID_INFILL_SPEED_MM_S = 60
TOP_SURFACE_SPEED_MM_S = 60
GAP_INFILL_SPEED_MM_S = 60
INITIAL_LAYER_SPEED_MM_S = 30
INITIAL_LAYER_INFILL_SPEED_MM_S = 45

NOZZLE_TEMPERATURE_C = 255
BED_TEMPERATURE_C = 80

# Ключи, которые в project_settings.config хранятся массивами по филаментам.
VECTOR_SETTING_KEYS = {
    "fan_min_speed",
    "fan_max_speed",
    "nozzle_temperature",
    "nozzle_temperature_initial_layer",
    "hot_plate_temp",
    "hot_plate_temp_initial_layer",
}

PROFILE_SETTINGS = {
    "layer_height": LAYER_HEIGHT_MM,
    "wall_loops": WALL_LOOPS,
    "top_shell_layers": TOP_SHELL_LAYERS,
    "bottom_shell_layers": BOTTOM_SHELL_LAYERS,
    "sparse_infill_density": SPARSE_INFILL_DENSITY_PERCENT,
    "sparse_infill_pattern": SPARSE_INFILL_PATTERN,
    "internal_solid_infill_pattern": INTERNAL_SOLID_INFILL_PATTERN,
    "fan_min_speed": PART_FAN_MIN_PERCENT,
    "fan_max_speed": PART_FAN_MAX_PERCENT,
    "outer_wall_speed": OUTER_WALL_SPEED_MM_S,
    "inner_wall_speed": INNER_WALL_SPEED_MM_S,
    "sparse_infill_speed": SPARSE_INFILL_SPEED_MM_S,
    "internal_solid_infill_speed": INTERNAL_SOLID_INFILL_SPEED_MM_S,
    "top_surface_speed": TOP_SURFACE_SPEED_MM_S,
    "gap_infill_speed": GAP_INFILL_SPEED_MM_S,
    "initial_layer_speed": INITIAL_LAYER_SPEED_MM_S,
    "initial_layer_infill_speed": INITIAL_LAYER_INFILL_SPEED_MM_S,
    "nozzle_temperature": NOZZLE_TEMPERATURE_C,
    "nozzle_temperature_initial_layer": NOZZLE_TEMPERATURE_C,
    "hot_plate_temp": BED_TEMPERATURE_C,
    "hot_plate_temp_initial_layer": BED_TEMPERATURE_C,
}


def adapt_value(old_value, new_value):
    """Сохранить форму значения JSON: список той же длины или скаляр того же типа."""
    if isinstance(old_value, list):
        if not old_value:
            return [new_value]
        if isinstance(old_value[0], str):
            return [str(new_value)] * len(old_value)
        return [new_value] * len(old_value)
    if isinstance(old_value, bool):
        return bool(new_value)
    if isinstance(old_value, (int, float)):
        return new_value if isinstance(new_value, (int, float)) else float(str(new_value).rstrip("%"))
    if isinstance(old_value, str):
        return str(new_value)
    return new_value


def apply_profile_to_settings(settings):
    changed = []
    unchanged = []
    for key, new_value in PROFILE_SETTINGS.items():
        old_exists = key in settings
        old_value = settings.get(key)
        if old_exists:
            value = adapt_value(old_value, new_value)
        else:
            value = [str(new_value)] if key in VECTOR_SETTING_KEYS else new_value
        if old_exists and old_value == value:
            unchanged.append((key, old_value, value))
        else:
            changed.append((key, old_value if old_exists else None, value))
        settings[key] = value
    return changed, unchanged


def rewrite_zip(source_path, output_path, entry_name, new_data):
    tmp_path = output_path + TEMP_SUFFIX
    found = False
    with zipfile.ZipFile(source_path, "r") as zin, zipfile.ZipFile(tmp_path, "w", zipfile.ZIP_DEFLATED) as zout:
        for info in zin.infolist():
            data = zin.read(info.filename)
            if info.filename == entry_name:
                data = new_data
                found = True
            new_info = zipfile.ZipInfo(info.filename, date_time=info.date_time)
            new_info.compress_type = info.compress_type
            new_info.external_attr = info.external_attr
            new_info.internal_attr = info.internal_attr
            new_info.create_system = info.create_system
            new_info.flag_bits = info.flag_bits
            zout.writestr(new_info, data)
    if not found:
        os.remove(tmp_path)
        raise RuntimeError("В архиве нет %s: %s" % (entry_name, source_path))
    with zipfile.ZipFile(tmp_path, "r") as check:
        bad = check.testzip()
        if bad is not None:
            os.remove(tmp_path)
            raise RuntimeError("Повреждённый ZIP после записи: %s" % bad)
    os.replace(tmp_path, output_path)


def main(argv=None):
    parser = argparse.ArgumentParser(description="Применить профиль печати «%s» к .3mf" % PROFILE_TITLE)
    parser.add_argument("files", nargs="+", help="пути к .3mf файлам")
    parser.add_argument("--output", help="записать результат в новый файл (только для одного входного файла)")
    parser.add_argument("--backup", action="store_true", help="сохранить копию исходного файла с суффиксом .bak")
    parser.add_argument("--dry-run", action="store_true", help="показать изменения без записи")
    args = parser.parse_args(argv)

    if args.output and len(args.files) != 1:
        parser.error("--output принимает только один входной файл")
    if args.output and args.backup:
        parser.error("--output и --backup взаимоисключающи")

    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")

    for source_path in args.files:
        if not os.path.isfile(source_path):
            print("ОШИБКА: файл не найден: %s" % source_path)
            return 1
        target_path = os.path.abspath(args.output or source_path)
        with zipfile.ZipFile(source_path, "r") as z:
            if SETTINGS_ENTRY not in z.namelist():
                print("ОШИБКА: в %s нет %s" % (source_path, SETTINGS_ENTRY))
                return 1
            settings = json.loads(z.read(SETTINGS_ENTRY).decode("utf-8"))
        changed, unchanged = apply_profile_to_settings(settings)
        print("Профиль «%s»: %s" % (PROFILE_TITLE, source_path))
        for key, old, new in changed:
            print("  %s: %s -> %s" % (key, old, new))
        print("  изменено: %d, уже совпадает: %d" % (len(changed), len(unchanged)))
        if args.dry_run:
            print("  (dry-run, файл не изменён)")
            continue
        payload = (json.dumps(settings, ensure_ascii=False, indent=JSON_INDENT) + "\n").encode("utf-8")
        if args.backup and target_path == os.path.abspath(source_path):
            backup_path = source_path + BACKUP_SUFFIX
            shutil.copy2(source_path, backup_path)
            print("  резервная копия: %s" % backup_path)
        if target_path != os.path.abspath(source_path):
            # Сначала копируем исходный архив в target, затем правим уже его.
            shutil.copy2(source_path, target_path)
        rewrite_zip(target_path, target_path, SETTINGS_ENTRY, payload)
        print("  записано: %s" % target_path)
    return 0


if __name__ == "__main__":
    sys.exit(main())
