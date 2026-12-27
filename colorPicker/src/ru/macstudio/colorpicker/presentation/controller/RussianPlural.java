package ru.macstudio.colorpicker.presentation.controller;

/** Склонение существительного «цвет» для числительных интерфейса. */
public final class RussianPlural {

    private RussianPlural() {
    }

    public static String colorsWord(int n) {
        int m100 = Math.abs(n) % 100;
        int m10 = m100 % 10;
        if (m100 >= 11 && m100 <= 19) {
            return "цветов";
        }
        if (m10 == 1) {
            return "цвет";
        }
        if (m10 >= 2 && m10 <= 4) {
            return "цвета";
        }
        return "цветов";
    }
}
