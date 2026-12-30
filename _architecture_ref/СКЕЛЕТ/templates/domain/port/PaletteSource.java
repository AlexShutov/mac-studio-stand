package ru.macstudio.colorpicker.domain.port;

import java.util.List;

/**
 * Порт источника данных палитры (встроенный набор, файл, будущий внешний источник).
 *
 * <p>{@code PaletteColor} — неизменяемый доменный факт (код, название, RGB, группа),
 * ожидается в {@code domain.model} (например, {@code record PaletteColor(String group,
 * String code, String name, int r, int g, int b)}).
 * Адаптер в {@code data} возвращает записи в порядке групп/элементов; доменный
 * {@code PaletteService} строит из них неизменяемый каталог и даёт операции поиска.</p>
 */
public interface PaletteSource {

    List<PaletteColor> entries();
}
