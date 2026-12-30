package ru.macstudio.colorpicker.presentation.render;

import com.badlogic.gdx.ApplicationLogger;

/** Сообщения libGDX уходят слушателю, а не в консоль (в presentation консоль запрещена guard-тестом). */
public final class StandEngineLogger implements ApplicationLogger {
    private final StandEngineListener listener;

    public StandEngineLogger(StandEngineListener listener) {
        this.listener = listener;
    }

    @Override
    public void log(String tag, String message) {
    }

    @Override
    public void log(String tag, String message, Throwable exception) {
    }

    @Override
    public void error(String tag, String message) {
        listener.onError(tag + ": " + message);
    }

    @Override
    public void error(String tag, String message, Throwable exception) {
        listener.onError(tag + ": " + message + " (" + exception + ")");
    }

    @Override
    public void debug(String tag, String message) {
    }

    @Override
    public void debug(String tag, String message, Throwable exception) {
    }
}
