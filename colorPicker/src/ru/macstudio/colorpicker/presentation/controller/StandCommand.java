package ru.macstudio.colorpicker.presentation.controller;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Команда движку визуализации (потокобезопасно передаётся через StandRenderEngine.send). */
public sealed interface StandCommand permits StandCommand.Stop, StandCommand.Resume, StandCommand.SetDirection,
        StandCommand.Step, StandCommand.Orbit, StandCommand.Manipulate, StandCommand.ResetView, StandCommand.Resize,
        StandCommand.SetActive, StandCommand.SetPalette, StandCommand.SetTheme, StandCommand.Pick,
        StandCommand.Snapshot, StandCommand.SetUiControlsLayout, StandCommand.SetUiPointer,
        StandCommand.SetUiDocked, StandCommand.SetUiStyle {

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

    /** Шесть осей устройства: орбита экрана, roll, панорама экрана (мм), логарифмический зум. */
    record Manipulate(float orbitRightDeg, float orbitUpDeg, float rollDeg,
                      float panRightMm, float panUpMm, float zoomLog) implements StandCommand {
    }

    /** Сброс позы к каноническому виду (yaw 0°, pitch 15°, roll 0, зум 1, панорама 0). */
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

    /** Смена 3D-темы (18 троек SceneTheme) на GL-потоке. */
    record SetTheme(SceneTheme theme) implements StandCommand {
    }

    /** Какая часть видна в пикселе буфера рендера (x вправо, y вниз). */
    record Pick(int x, int y) implements StandCommand {
    }

    /** Остановить, поставить позу и выдать кадр вместе с буфером id (для --stand-poster). */
    record Snapshot(StandOrbitPose pose) implements StandCommand {
    }

    /** Раскладка GL-панели кнопок в логических координатах вьюшки. */
    record SetUiControlsLayout(StandControlsLayoutState.Layout layout) implements StandCommand {
    }

    /** Указатель на кнопках GL-панели: индексы hover/pressed/focus (0..3 или −1). */
    record SetUiPointer(int hover, int pressed, int focus) implements StandCommand {
    }

    /** Пристыковка панели визуализации: меняет тултип/имя кнопки dock. */
    record SetUiDocked(boolean docked) implements StandCommand {
    }

    /** Стиль GL-панели — токены темы в ARGB (tint, accent, border, icon, shadow). */
    record SetUiStyle(int tintArgb, int accentArgb, int borderArgb, int iconArgb, int shadowArgb)
            implements StandCommand {
        /** Маппинг токенов UiTheme с альфами и тенью из значений по умолчанию. */
        public static SetUiStyle fromUiTheme() {
            return fromUiTheme(StandControlsMetrics.defaults());
        }

        /** Один маппинг токенов UiTheme для GUI и постера (Color → ARGB через getRGB()). */
        public static SetUiStyle fromUiTheme(StandControlsMetrics metrics) {
            StandControlsMetrics m = metrics == null ? StandControlsMetrics.defaults() : metrics;
            return new SetUiStyle(
                    UiTheme.alpha(UiTheme.surfaceRaised(), m.tintAlpha()).getRGB(),
                    UiTheme.coral().getRGB(),
                    UiTheme.alpha(UiTheme.borderLight(), m.borderAlpha()).getRGB(),
                    UiTheme.alpha(UiTheme.text(), m.iconAlpha()).getRGB(),
                    m.shadowArgb());
        }
    }
}
