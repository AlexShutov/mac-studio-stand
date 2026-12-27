package ru.macstudio.colorpicker.domain.port;

import ru.macstudio.colorpicker.domain.model.SpaceMouseSample;

/** Порт источника SpaceMouse: запуск/остановка демон-потока, наличие устройства и последний отсчёт. */
public interface SpaceMouseSource {
    void start();

    void stop();

    boolean available();

    /** Последний полученный отсчёт или null, если устройство ещё не прислало данных. */
    SpaceMouseSample latest();

    /** Человекочитаемое имя устройства (для подсказки панели); пусто, если не найдено. */
    String deviceName();

    /** Последняя ошибка открытия/чтения, один раз сохранённая для статуса; пусто, если ошибок не было. */
    String lastError();

    /**
     * Поглотить одно колесо-событие, порождённое драйвером 3DxWare при вращении SpaceMouse вокруг оси X
     * (драйвер шлёт WM_MOUSEWHEEL на поворот Rx). true — событие колеса надо подавить, чтобы не было зума.
     */
    boolean consumeDriverWheelEvent();
}
