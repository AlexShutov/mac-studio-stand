package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;

import ru.macstudio.colorpicker.domain.model.DefaultColorScheme;

/**
 * Источник схемы цветов приложения по умолчанию (роли и цикл выбранных цветов).
 * Реализуется в data; отсутствие или ошибка ресурса — пустой результат.
 */
public interface DefaultColorSchemeSource {
    Optional<DefaultColorScheme> load();
}
