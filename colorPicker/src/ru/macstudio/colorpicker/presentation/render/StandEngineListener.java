package ru.macstudio.colorpicker.presentation.render;

import ru.macstudio.colorpicker.presentation.controller.StandRotationState;

/** Колбэки движка. Вызываются в потоке GL — получатель сам переключает поток (например, на EDT). */
public interface StandEngineListener {
    /** Кадр сверху вниз: ARGB (0xFFRRGGBB), width×height пикселей; idBuffer — id части в тех же пикселях или null. */
    void onFrame(int[] argb, int width, int height, int[] idBuffer);

    void onState(StandRotationState state);

    /** Результат клика: id части в пикселе (0 = фон), x/y — координаты пикселя буфера. */
    void onPick(int id, int x, int y);

    void onError(String message);
}
