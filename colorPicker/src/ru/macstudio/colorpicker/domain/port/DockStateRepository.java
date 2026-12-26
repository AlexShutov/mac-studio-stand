package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;

import ru.macstudio.colorpicker.domain.model.DockState;

/** Запоминание состояния пристыковки панели визуализации между запусками. */
public interface DockStateRepository {
    Optional<DockState> load();

    void save(DockState state);
}
