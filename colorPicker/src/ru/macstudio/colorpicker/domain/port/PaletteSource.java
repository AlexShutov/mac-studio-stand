package ru.macstudio.colorpicker.domain.port;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.PaletteColor;

/**
 * Порт источника данных палитры (встроенный набор, файл, будущий внешний источник).
 * Адаптер в {@code data} возвращает записи в порядке групп/элементов; доменный
 * {@code PaletteService} строит из них неизменяемый каталог и операции поиска.
 */
public interface PaletteSource {

    List<PaletteColor> entries();
}
