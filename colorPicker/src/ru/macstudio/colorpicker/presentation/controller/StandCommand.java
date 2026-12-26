package ru.macstudio.colorpicker.presentation.controller;

/** Команда движку визуализации (потокобезопасно передаётся через StandRenderEngine.send). */
public sealed interface StandCommand permits StandCommand.Stop, StandCommand.Resume, StandCommand.SetDirection,
        StandCommand.Step, StandCommand.Orbit, StandCommand.ResetView, StandCommand.Resize, StandCommand.SetActive,
        StandCommand.SetPalette, StandCommand.Pick, StandCommand.Snapshot {

    record Stop() implements StandCommand {
    }

    record Resume() implements StandCommand {
    }

    /** clockwise=true — «вправо» (передняя грань уходит вправо). */
    record SetDirection(boolean clockwise) implements StandCommand {
    }

    /** Шаг поворота на 5°. */
    record Step(boolean clockwise) implements StandCommand {
    }

    /** Поворот мышью: dYawDeg>0 — вправо, dPitchDeg>0 — камера поднимается. */
    record Orbit(float dYawDeg, float dPitchDeg) implements StandCommand {
    }

    /** Наклон камеры обратно к 15°. */
    record ResetView() implements StandCommand {
    }

    /** Размер буфера рендера в пикселях. */
    record Resize(int width, int height) implements StandCommand {
    }

    /** false — панель скрыта: кадры не рисовать. */
    record SetActive(boolean active) implements StandCommand {
    }

    /** 50 цветов ARGB по id (0 = не светится). */
    record SetPalette(int[] colors) implements StandCommand {
    }

    /** Какая часть видна в пикселе буфера рендера (x вправо, y вниз). */
    record Pick(int x, int y) implements StandCommand {
    }

    /** Остановить, повернуть на yawDeg и выдать кадр вместе с буфером id (для --stand-poster). */
    record Snapshot(float yawDeg) implements StandCommand {
    }
}
