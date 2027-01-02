package ru.macstudio.colorpicker.presentation.controller;

/** Неизменяемый снимок UI-состояния GL-панели кнопок для кадра. */
public record StandUiControlsState(StandControlsLayoutState.Layout layout, int hover, int pressed, int focus,
                                   boolean docked, boolean rotating, boolean clockwise,
                                   int tintArgb, int accentArgb, int borderArgb, int iconArgb, int shadowArgb) {
}
