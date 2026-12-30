package ru.macstudio.colorpicker.data.palette;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.PaletteColor;
import ru.macstudio.colorpicker.domain.port.PaletteSource;

/**
 * Встроенная палитра проекта: 24 пресета четырёх тем — Киберпанк 2077, Wildberries,
 * лазурные оттенки и весенние свежие цвета (данные приложения).
 */
public final class BuiltInPaletteSource implements PaletteSource {

    private static final List<PaletteColor> ENTRIES = List.of(
            // A — Киберпанк 2077
            new PaletteColor("A", "A1", "Неон жёлтый", 252, 238, 10),
            new PaletteColor("A", "A2", "Кибер-циан", 0, 240, 255),
            new PaletteColor("A", "A3", "Неон маджента", 255, 42, 109),
            new PaletteColor("A", "A4", "Неон фиолетовый", 176, 38, 255),
            new PaletteColor("A", "A5", "Неон зелёный", 0, 255, 156),
            new PaletteColor("A", "A6", "Неон оранжевый", 255, 107, 0),
            // B — Wildberries
            new PaletteColor("B", "B1", "Фиолетовый WB", 72, 17, 115),
            new PaletteColor("B", "B2", "Маджента WB", 203, 17, 171),
            new PaletteColor("B", "B3", "Ягодный розовый", 255, 46, 154),
            new PaletteColor("B", "B4", "Сиреневая упаковка", 168, 85, 247),
            new PaletteColor("B", "B5", "Брусничный", 214, 51, 108),
            new PaletteColor("B", "B6", "Светлая сирень", 233, 200, 255),
            // C — Лазурные оттенки
            new PaletteColor("C", "C1", "Лазурный", 0, 127, 255),
            new PaletteColor("C", "C2", "Светло-лазурный", 63, 169, 245),
            new PaletteColor("C", "C3", "Небесно-лазурный", 110, 198, 255),
            new PaletteColor("C", "C4", "Бледно-лазурный", 179, 229, 252),
            new PaletteColor("C", "C5", "Глубокий лазурный", 30, 111, 168),
            new PaletteColor("C", "C6", "Лазурная бирюза", 0, 168, 204),
            // D — Весенние свежие цвета
            new PaletteColor("D", "D1", "Весенняя зелень", 126, 217, 87),
            new PaletteColor("D", "D2", "Свежая мята", 124, 245, 192),
            new PaletteColor("D", "D3", "Свежий лимон", 239, 255, 107),
            new PaletteColor("D", "D4", "Яблочный", 168, 224, 99),
            new PaletteColor("D", "D5", "Весенний цвет", 255, 183, 213),
            new PaletteColor("D", "D6", "Свежая аква", 107, 240, 224));

    @Override
    public List<PaletteColor> entries() {
        return ENTRIES;
    }
}
