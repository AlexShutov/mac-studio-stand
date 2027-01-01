package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.AccentButton;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorPicker;
import ru.macstudio.colorpicker.presentation.view.component.ColorPickerPanel;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.view.component.HexagonalColorPicker;
import ru.macstudio.colorpicker.presentation.view.component.MainSwatch;

/**
 * Карточка «Цвет»: слева honeycomb-пикер {@link HexagonalColorPicker}, по центру компактный
 * прямоугольный {@link ColorPickerPanel} SV/Hue (оба через контракт {@link ColorPicker}),
 * справа превью редактируемого слота, поля HEX/RGB/HSV и кнопка «Добавить в список».
 * Единый HSV-снимок контроллера передаётся обоим пикерам; события обоих идут в один колбэк.
 */
public final class ColorPickerCard extends CardPanel implements ThemeAware, Compressible {

    private final ColorPickerController controller;
    private final List<ColorPicker> pickers = new ArrayList<>();
    private final ColorPicker hexPicker;
    private final ColorPicker rectPicker;
    private final MainSwatch mainSwatch;
    private final JTextField hexField;
    private final JTextField rField;
    private final JTextField gField;
    private final JTextField bField;
    private final JTextField hueField;
    private final JTextField satField;
    private final JTextField valField;
    private final JLabel mainNameLabel;
    private final JLabel titleLabel;
    private final JPanel inner;
    private final JPanel header;
    private final JPanel controls;
    private final JPanel content;
    private final JPanel hexHolder;
    private final JPanel pickerHolder;
    private final JPanel east;
    private final JPanel centerWrap;
    private final AccentButton addButton;
    private final List<JLabel> channelLabels = new ArrayList<>();
    private ColorPickerLayoutState.Mode mode = ColorPickerLayoutState.Mode.FULL;
    private boolean syncing;
    private boolean compactSpacing;

    public ColorPickerCard(ColorPickerController controller) {
        super(new BorderLayout());
        this.controller = controller;
        ColorPickerViewModel vm = controller.viewModel();

        inner = new JPanel(new BorderLayout(0, 8));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 16));

        header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titleLabel = new JLabel("Цвет");
        titleLabel.setFont(UiTheme.font(Font.BOLD, 15));
        titleLabel.setForeground(UiTheme.text());
        mainNameLabel = new JLabel(subtitleFor(vm.editedColor(), vm.editingMain() ? vm.activeMainRole() : null));
        mainNameLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        mainNameLabel.setForeground(UiTheme.ice());
        titles.add(titleLabel);
        titles.add(Box.createVerticalStrut(2));
        titles.add(mainNameLabel);
        header.add(titles, BorderLayout.WEST);

        controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.X_AXIS));
        hexField = new JTextField(vm.editedColor().hex(), 9);
        hexField.setFont(UiTheme.mono(Font.BOLD, 16));
        hexField.setHorizontalAlignment(JTextField.CENTER);
        hexField.setToolTipText("HEX #RRGGBB — введите значение и нажмите Enter");
        hexField.addActionListener(e -> commitHexField());
        hexField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                commitHexField();
            }
        });
        JPanel hexBox = new JPanel(new BorderLayout());
        hexBox.setOpaque(false);
        hexBox.setPreferredSize(new Dimension(116, 40));
        hexBox.setMinimumSize(new Dimension(116, 40));
        hexBox.setMaximumSize(new Dimension(116, 40));
        hexBox.add(hexField, BorderLayout.CENTER);
        controls.add(hexBox);
        controls.add(Box.createHorizontalStrut(10));
        addButton = new AccentButton("Добавить в список", UiTheme::purple, UiTheme::pink);
        addButton.setPreferredSize(new Dimension(196, 40));
        addButton.setMaximumSize(new Dimension(196, 40));
        addButton.setMinimumSize(new Dimension(196, 40));
        addButton.setToolTipText("Добавить цвет активной основной роли в конец списка выбранных цветов");
        addButton.addActionListener(e -> controller.onAddCurrentClicked());
        controls.add(addButton);
        header.add(controls, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        content = new JPanel(new BorderLayout(10, 0));
        content.setOpaque(false);
        centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        hexPicker = new HexagonalColorPicker();
        rectPicker = new ColorPickerPanel(vm.editedColor());
        pickers.add(hexPicker);
        pickers.add(rectPicker);
        hexPicker.showColor(vm.hsv());
        hexPicker.setOnColorChanged(this::forwardPickerChange);
        rectPicker.setOnColorChanged(this::forwardPickerChange);
        // Hex-пикер вертикально постоянен 300×204: BoxLayout.Y держит высоту 204 и кладёт
        // свободное место в glue, даже если контейнер строки почему-то выше.
        hexHolder = new JPanel();
        hexHolder.setOpaque(false);
        hexHolder.setLayout(new BoxLayout(hexHolder, BoxLayout.Y_AXIS));
        hexPicker.component().setAlignmentX(Component.LEFT_ALIGNMENT);
        hexHolder.add(hexPicker.component());
        hexHolder.add(Box.createVerticalGlue());

        // Прямоугольный пикер — единственный растягиваемый по ширине контрол в карточке:
        // BoxLayout.X растягивает его до max width = Integer.MAX_VALUE, а по высоте держит 166.
        pickerHolder = new JPanel();
        pickerHolder.setOpaque(false);
        pickerHolder.setLayout(new BoxLayout(pickerHolder, BoxLayout.X_AXIS));
        rectPicker.component().setAlignmentY(Component.TOP_ALIGNMENT);
        rectPicker.component().setMaximumSize(new Dimension(Integer.MAX_VALUE, ColorPickerPanel.PREFIX_H));
        pickerHolder.add(rectPicker.component());

        east = new JPanel();
        east.setOpaque(false);
        east.setLayout(new BoxLayout(east, BoxLayout.Y_AXIS));
        east.setPreferredSize(new Dimension(212, 200));
        east.setMinimumSize(new Dimension(212, 200));
        east.setMaximumSize(new Dimension(212, 200));
        mainSwatch = new MainSwatch(vm.editedColor());
        mainSwatch.setPreferredSize(new Dimension(212, 84));
        mainSwatch.setMinimumSize(new Dimension(180, 70));
        mainSwatch.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        mainSwatch.setAlignmentX(Component.LEFT_ALIGNMENT);
        east.add(mainSwatch);
        east.add(Box.createVerticalStrut(10));

        rField = makeNumberField("Канал R (0–255). Введите число и нажмите Enter");
        gField = makeNumberField("Канал G (0–255). Введите число и нажмите Enter");
        bField = makeNumberField("Канал B (0–255). Введите число и нажмите Enter");
        hueField = makeNumberField("Оттенок H (0–360°). Введите число и нажмите Enter");
        satField = makeNumberField("Насыщенность S (0–100 %). Введите число и нажмите Enter");
        valField = makeNumberField("Яркость V (0–100 %). Введите число и нажмите Enter");
        wireNumberField(rField, this::commitRgbFields);
        wireNumberField(gField, this::commitRgbFields);
        wireNumberField(bField, this::commitRgbFields);
        wireNumberField(hueField, this::commitHsvFields);
        wireNumberField(satField, this::commitHsvFields);
        wireNumberField(valField, this::commitHsvFields);

        JPanel fields = new JPanel(new GridLayout(2, 3, 8, 6));
        fields.setOpaque(false);
        fields.setAlignmentX(Component.LEFT_ALIGNMENT);
        fields.setPreferredSize(new Dimension(212, 110));
        fields.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        fields.add(makeFieldCell("R", UiTheme.channelRed(), rField));
        fields.add(makeFieldCell("G", UiTheme.channelGreen(), gField));
        fields.add(makeFieldCell("B", UiTheme.channelBlue(), bField));
        fields.add(makeFieldCell("H", UiTheme.cyan(), hueField));
        fields.add(makeFieldCell("S", UiTheme.pink(), satField));
        fields.add(makeFieldCell("V", UiTheme.coral(), valField));
        east.add(fields);
        east.add(Box.createVerticalGlue());

        inner.add(content, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
        applyMode(ColorPickerLayoutState.Mode.FULL);
    }

    /** Переустановка заголовков, каналов R/G/B/H/S/V и полей под токены темы. */
    public void applyTheme() {
        titleLabel.setForeground(UiTheme.text());
        mainNameLabel.setForeground(UiTheme.ice());
        Color[] accents = {UiTheme.channelRed(), UiTheme.channelGreen(), UiTheme.channelBlue(),
                UiTheme.cyan(), UiTheme.pink(), UiTheme.coral()};
        for (int i = 0; i < channelLabels.size() && i < accents.length; i++) {
            channelLabels.get(i).setForeground(accents[i]);
        }
        hexField.setForeground(UiTheme.text());
        rField.setForeground(UiTheme.text());
        gField.setForeground(UiTheme.text());
        bField.setForeground(UiTheme.text());
        hueField.setForeground(UiTheme.text());
        satField.setForeground(UiTheme.text());
        valField.setForeground(UiTheme.text());
        mainSwatch.repaint();
        repaint();
    }

    /** Текущий режим карточки «Цвет»: FULL, NO_DETAILS или HEX_ONLY. */
    /** Уплотнение вертикальных отступов без скрытия контролов (стартовый режим «все контролы на экране»). */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        inner.setBorder(BorderFactory.createEmptyBorder(compact ? 6 : 10, 14, compact ? 4 : 10, 16));
        ((BorderLayout) inner.getLayout()).setVgap(compact ? 4 : 8);
        revalidate();
        repaint();
    }

    /** Признак уплотнённых отступов карточки. */
    public boolean isCompactSpacing() {
        return compactSpacing;
    }

    public ColorPickerLayoutState.Mode mode() {
        return mode;
    }

    /** Идемпотентно меняет раскладку и видимость под режим без пересоздания полей и пикеров. */
    public void setMode(ColorPickerLayoutState.Mode newMode) {
        if (newMode == null) {
            throw new IllegalArgumentException("Режим карточки не задан");
        }
        if (mode == newMode) {
            return;
        }
        applyMode(newMode);
    }

    private void applyMode(ColorPickerLayoutState.Mode newMode) {
        mode = newMode;
        boolean full = newMode == ColorPickerLayoutState.Mode.FULL;
        boolean hexOnly = newMode == ColorPickerLayoutState.Mode.HEX_ONLY;
        header.setVisible(!hexOnly);
        controls.setVisible(full);
        east.setVisible(full);
        hexHolder.setVisible(true);
        pickerHolder.setVisible(!hexOnly);
        hexPicker.component().setAlignmentX(hexOnly ? Component.CENTER_ALIGNMENT : Component.LEFT_ALIGNMENT);
        if (hexHolder.getParent() != null) {
            hexHolder.getParent().remove(hexHolder);
        }
        if (pickerHolder.getParent() != null) {
            pickerHolder.getParent().remove(pickerHolder);
        }
        if (east.getParent() != null) {
            east.getParent().remove(east);
        }
        content.removeAll();
        if (hexOnly) {
            centerWrap.removeAll();
            content.setLayout(new BorderLayout());
            GridBagConstraints gc = new GridBagConstraints();
            gc.gridx = 0;
            gc.gridy = 0;
            gc.anchor = GridBagConstraints.CENTER;
            centerWrap.add(hexHolder, gc);
            content.add(centerWrap, BorderLayout.CENTER);
        } else {
            centerWrap.removeAll();
            content.setLayout(new BorderLayout(10, 0));
            content.add(hexHolder, BorderLayout.WEST);
            content.add(pickerHolder, BorderLayout.CENTER);
            if (full) {
                content.add(east, BorderLayout.EAST);
            }
        }
        revalidate();
        repaint();
    }

    private int fullHeight() {
        // 272 = поля 10+10 + заголовок 40 + зазор 8 + контент 204; компактно поля 6+4 и зазор 4 → 258.
        return compactSpacing ? 258 : 272;
    }

    @Override
    public Dimension getPreferredSize() {
        if (mode == ColorPickerLayoutState.Mode.FULL) {
            return new Dimension(792, fullHeight());
        }
        if (mode == ColorPickerLayoutState.Mode.NO_DETAILS) {
            return new Dimension(570, super.getPreferredSize().height);
        }
        return new Dimension(330, 224);
    }

    @Override
    public Dimension getMinimumSize() {
        if (mode == ColorPickerLayoutState.Mode.FULL) {
            return new Dimension(792, fullHeight());
        }
        if (mode == ColorPickerLayoutState.Mode.NO_DETAILS) {
            return new Dimension(570, super.getPreferredSize().height);
        }
        return new Dimension(330, 224);
    }

    /** Высота карточки при заданной ширине (по текущему режиму) без смены видимости. */
    @Override
    public int preferredHeightForWidth(int width) {
        return modeHeightPure(mode);
    }

    private int noDetailsHeight() {
        int top = compactSpacing ? 6 : 10;
        int bottom = compactSpacing ? 4 : 10;
        int vgap = compactSpacing ? 4 : 8;
        int titlesH = titleLabel.getPreferredSize().height + 2 + mainNameLabel.getPreferredSize().height;
        return top + bottom + titlesH + vgap + 204;
    }

    private int modeHeightPure(ColorPickerLayoutState.Mode target) {
        if (target == ColorPickerLayoutState.Mode.FULL) {
            return fullHeight();
        }
        if (target == ColorPickerLayoutState.Mode.NO_DETAILS) {
            return noDetailsHeight();
        }
        return 224;
    }

    private static int modeLevel(ColorPickerLayoutState.Mode m) {
        if (m == ColorPickerLayoutState.Mode.FULL) {
            return 0;
        }
        return m == ColorPickerLayoutState.Mode.NO_DETAILS ? 1 : 2;
    }

    private static ColorPickerLayoutState.Mode modeAtLevel(int level) {
        if (level <= 0) {
            return ColorPickerLayoutState.Mode.FULL;
        }
        return level == 1 ? ColorPickerLayoutState.Mode.NO_DETAILS : ColorPickerLayoutState.Mode.HEX_ONLY;
    }

    private static int modeWidth(int level) {
        if (level <= 0) {
            return 792;
        }
        return level == 1 ? 570 : 330;
    }

    private int measureHeightInMode(ColorPickerLayoutState.Mode target, int width) {
        return modeHeightPure(target);
    }

    @Override
    public int freeReserve(Axis axis) {
        return 0;
    }

    @Override
    public int nextStepRelease(Axis axis) {
        int level = modeLevel(mode);
        if (level >= 2) {
            return 0;
        }
        if (axis == Axis.HORIZONTAL) {
            return Math.max(0, modeWidth(level) - modeWidth(level + 1));
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = measureHeightInMode(mode, width);
        int after = measureHeightInMode(modeAtLevel(level + 1), width);
        return Math.max(1, before - after);
    }

    @Override
    public int applyNextStep(Axis axis) {
        int level = modeLevel(mode);
        if (level >= 2) {
            return 0;
        }
        if (axis == Axis.HORIZONTAL) {
            int released = Math.max(0, modeWidth(level) - modeWidth(level + 1));
            applyMode(modeAtLevel(level + 1));
            return released;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = measureHeightInMode(mode, width);
        int after = measureHeightInMode(modeAtLevel(level + 1), width);
        applyMode(modeAtLevel(level + 1));
        return Math.max(0, before - after);
    }

    @Override
    public int restoreStep(Axis axis) {
        int level = modeLevel(mode);
        if (level <= 0) {
            return 0;
        }
        if (axis == Axis.HORIZONTAL) {
            int occupied = Math.max(0, modeWidth(level - 1) - modeWidth(level));
            applyMode(modeAtLevel(level - 1));
            return occupied;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = measureHeightInMode(mode, width);
        int after = measureHeightInMode(modeAtLevel(level - 1), width);
        applyMode(modeAtLevel(level - 1));
        return Math.max(0, after - before);
    }

    @Override
    public boolean isDegraded(Axis axis) {
        return mode != ColorPickerLayoutState.Mode.FULL;
    }

    @Override
    public int degradedLevel(Axis axis) {
        return modeLevel(mode);
    }

    /** Единый колбэк обоих пикеров: выбор цвета пользователем уходит в контроллер. */
    private void forwardPickerChange(AppColor color, HsvColor pickerHsv) {
        if (syncing) {
            return;
        }
        controller.onPickerColorChanged(color, pickerHsv.hue(),
                pickerHsv.saturation() * 100f, pickerHsv.value() * 100f);
    }

    /** Отрисовка редактируемого цвета и точного HSV из снимка без пересчёта оттенка. */
    public void showEditedColor(AppColor c, HsvColor hsv) {
        showEditedColor(c, hsv, null);
    }

    /**
     * Отрисовка редактируемого цвета; roleOrNull — роль активного основного слота,
     * когда правка меняет основной цвет (MAIN/NONE), иначе null (SMALL/NEW).
     */
    public void showEditedColor(AppColor c, HsvColor hsv, MainColorRole roleOrNull) {
        syncing = true;
        try {
            for (ColorPicker p : pickers) {
                p.showColor(hsv);
            }
            hexField.setText(c.hex());
            rField.setText(String.valueOf(c.r));
            gField.setText(String.valueOf(c.g));
            bField.setText(String.valueOf(c.b));
            hueField.setText(String.valueOf(Math.round(hsv.hue())));
            satField.setText(String.valueOf(Math.round(hsv.saturation() * 100f)));
            valField.setText(String.valueOf(Math.round(hsv.value() * 100f)));
            String subtitle = subtitleFor(c, roleOrNull);
            mainNameLabel.setText(subtitle);
            mainNameLabel.setToolTipText(subtitle);
            mainSwatch.setToolTipText(subtitle);
            mainSwatch.setColor(c);
        } finally {
            syncing = false;
        }
    }

    private static String subtitleFor(AppColor c, MainColorRole roleOrNull) {
        return roleOrNull == null ? c.fullLabel() : roleOrNull.glyph() + " " + roleOrNull.title() + " · " + c.fullLabel();
    }

    private JTextField makeNumberField(String tooltip) {
        JTextField field = new JTextField(3);
        field.setFont(UiTheme.mono(Font.BOLD, 12));
        field.setHorizontalAlignment(JTextField.CENTER);
        field.setPreferredSize(new Dimension(58, 26));
        field.setMinimumSize(new Dimension(40, 26));
        field.setToolTipText(tooltip);
        return field;
    }

    private JComponent makeFieldCell(String labelText, Color accent, JTextField field) {
        JPanel cell = new JPanel(new BorderLayout(0, 2));
        cell.setOpaque(false);
        JLabel label = new JLabel(labelText, SwingConstants.CENTER);
        label.setFont(UiTheme.mono(Font.BOLD, 12));
        label.setForeground(accent);
        channelLabels.add(label);
        cell.add(label, BorderLayout.NORTH);
        cell.add(field, BorderLayout.CENTER);
        return cell;
    }

    private void wireNumberField(JTextField field, Runnable commit) {
        field.addActionListener(e -> commit.run());
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                commit.run();
            }
        });
    }

    private void commitHexField() {
        if (syncing) {
            return;
        }
        controller.onHexSubmitted(hexField.getText());
    }

    private void commitRgbFields() {
        if (syncing) {
            return;
        }
        controller.onRgbSubmitted(rField.getText(), gField.getText(), bField.getText());
    }

    private void commitHsvFields() {
        if (syncing) {
            return;
        }
        controller.onHsvSubmitted(hueField.getText(), satField.getText(), valField.getText());
    }
}
