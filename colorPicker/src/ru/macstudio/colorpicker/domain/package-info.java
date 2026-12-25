/**
 * Доменный слой: модели, агрегаты, бизнес-правила, use-case'ы и порты.
 *
 * <p>Не зависит от Swing/AWT/FlatLaf, файлов, JSON и других слоёв.
 * Импортирует только JDK (коллекции, время, математика).</p>
 *
 * <p>Порты объявляются в {@code domain.port} и реализуются в {@code data}.
 * Исключения домена — unchecked, в {@code domain.exception}.</p>
 */
package ru.macstudio.colorpicker.domain;
