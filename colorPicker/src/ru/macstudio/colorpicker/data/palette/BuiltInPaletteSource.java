package ru.macstudio.colorpicker.data.palette;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.PaletteColor;
import ru.macstudio.colorpicker.domain.port.PaletteSource;

/** Встроенная палитра проекта: 18 пресетов групп A/B/C (данные приложения). */
public final class BuiltInPaletteSource implements PaletteSource {

    private static final List<PaletteColor> ENTRIES = List.of(
            new PaletteColor("A", "A1", "Ледяной голубой", 140, 230, 255),
            new PaletteColor("A", "A2", "Электрик циан", 110, 238, 255),
            new PaletteColor("A", "A3", "Аква-свет", 150, 225, 255),
            new PaletteColor("A", "A4", "Ледяной белый", 235, 250, 255),
            new PaletteColor("A", "A5", "Бледный PETG", 232, 244, 255),
            new PaletteColor("A", "A6", "Бледный TPU", 217, 242, 255),
            new PaletteColor("B", "B1", "Малина", 248, 38, 142),
            new PaletteColor("B", "B2", "Коралл", 255, 126, 74),
            new PaletteColor("B", "B3", "Розовый блик", 255, 80, 140),
            new PaletteColor("B", "B4", "Румянец кромки", 255, 210, 225),
            new PaletteColor("B", "B5", "Малиновый bloom", 255, 64, 155),
            new PaletteColor("B", "B6", "Фиолетовый bloom", 150, 40, 210),
            new PaletteColor("C", "C1", "Графитовая слива верх", 62, 46, 78),
            new PaletteColor("C", "C2", "Графитовая полоса", 78, 60, 98),
            new PaletteColor("C", "C3", "Тёмно-пурпурная кромка", 120, 40, 120),
            new PaletteColor("C", "C4", "Фиолетовая кромка", 150, 120, 190),
            new PaletteColor("C", "C5", "Графит стенки", 72, 84, 100),
            new PaletteColor("C", "C6", "Островок / деталь", 96, 108, 122));

    @Override
    public List<PaletteColor> entries() {
        return ENTRIES;
    }
}
