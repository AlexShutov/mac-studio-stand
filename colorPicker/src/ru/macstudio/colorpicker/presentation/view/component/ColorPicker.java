package ru.macstudio.colorpicker.presentation.view.component;

import javax.swing.JComponent;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;

/**
 * Абстрактный контракт вью-пикера цвета: компонент для размещения в карточке,
 * отображение переданного состояния без генерации события и излучение действий
 * пользователя через {@link Listener}. Пикер не хранит «истинное» состояние цвета —
 * единственный источник состояния находится в контроллере/домене.
 */
public interface ColorPicker {

    /** Колбэк выбора цвета пользователем: RGB-цвет и точное HSV-состояние пикера. */
    @FunctionalInterface
    interface Listener {
        void colorChanged(AppColor color, HsvColor hsv);
    }

    /** Swing-компонент пикера для размещения в карточке. */
    JComponent component();

    /** Внешняя синхронизация отображаемого состояния без вызова слушателя. */
    void showColor(HsvColor hsv);

    /** Подписка на действия пользователя; последний установленный слушатель заменяет прежний. */
    void setOnColorChanged(Listener listener);

    /** Последний отображаемый цвет (синхронизирован через {@link #showColor} или выбран пользователем). */
    AppColor selectedColor();

    /** Последнее отображаемое HSV-состояние (hue сохраняется для серых цветов). */
    HsvColor selectedHsv();
}
