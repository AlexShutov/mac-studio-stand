package ru.macstudio.colorpicker.domain.model;

/** Состояние панели визуализации: пристыкована ли к вкладке; границы отдельного окна. */
public record DockState(boolean docked, int x, int y, int width, int height) {
}
