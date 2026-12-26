package ru.macstudio.colorpicker.presentation.controller;

/** Состояние вращения модели. yawDeg убывает, когда модель крутится «вправо». */
public record StandRotationState(boolean rotating, boolean clockwise, float yawDeg, float pitchDeg) {
}
