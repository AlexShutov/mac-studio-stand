package ru.macstudio.colorpicker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Исходная палитра проекта: 18 заготовленных цветов, разбитых на группы A/B/C. */
public final class Palette {

    public record Group(String code, String title, String subtitle, List<AppColor> colors) {
    }

    public static final List<AppColor> ALL;
    public static final List<Group> GROUPS;

    static {
        List<AppColor> a = List.of(
                AppColor.palette("A1", "Ледяной голубой", 140, 230, 255),
                AppColor.palette("A2", "Электрик циан", 110, 238, 255),
                AppColor.palette("A3", "Аква-свет", 150, 225, 255),
                AppColor.palette("A4", "Ледяной белый", 235, 250, 255),
                AppColor.palette("A5", "Бледный PETG", 232, 244, 255),
                AppColor.palette("A6", "Бледный TPU", 217, 242, 255)
        );
        List<AppColor> b = List.of(
                AppColor.palette("B1", "Малина", 248, 38, 142),
                AppColor.palette("B2", "Коралл", 255, 126, 74),
                AppColor.palette("B3", "Розовый блик", 255, 80, 140),
                AppColor.palette("B4", "Румянец кромки", 255, 210, 225),
                AppColor.palette("B5", "Малиновый bloom", 255, 64, 155),
                AppColor.palette("B6", "Фиолетовый bloom", 150, 40, 210)
        );
        List<AppColor> c = List.of(
                AppColor.palette("C1", "Графитовая слива верх", 62, 46, 78),
                AppColor.palette("C2", "Графитовая полоса", 78, 60, 98),
                AppColor.palette("C3", "Тёмно-пурпурная кромка", 120, 40, 120),
                AppColor.palette("C4", "Фиолетовая кромка", 150, 120, 190),
                AppColor.palette("C5", "Графит стенки", 72, 84, 100),
                AppColor.palette("C6", "Островок / деталь", 96, 108, 122)
        );
        List<AppColor> all = new ArrayList<>();
        all.addAll(a);
        all.addAll(b);
        all.addAll(c);
        ALL = Collections.unmodifiableList(all);
        GROUPS = List.of(
                new Group("A", "Свет и лёд", "холодные голубые и белые", a),
                new Group("B", "Малина и коралл", "тёплые акценты и bloom", b),
                new Group("C", "Графит и пурпур", "тёмные корпусные тона", c)
        );
    }

    private Palette() {
    }

    public static AppColor findByRgb(int r, int g, int b) {
        for (AppColor color : ALL) {
            if (color.r == r && color.g == g && color.b == b) {
                return color;
            }
        }
        return null;
    }
}
