package ru.macstudio.colorpicker;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.view.ColorPickerView;

/** Главное окно приложения: собирает панели и отрисовывает снимок контроллера (без бизнес-логики). */
public final class ColorPickerFrame extends JFrame implements ColorPickerView {
    private static final boolean SHOW_ASSIGNMENT = false;

    private final ColorPickerController controller;
    private final List<UiComponents.WindowTile> windowTiles = new ArrayList<>();
    private final List<UiComponents.SelectedSwatch> selectedSwatches = new ArrayList<>();
    private List<AppColor> renderedSelected = List.of();

    private ColorPickerPanel picker;
    private UiComponents.MainSwatch mainSwatch;
    private JTextField hexField;
    private JTextField rField;
    private JTextField gField;
    private JTextField bField;
    private JTextField hueField;
    private JTextField satField;
    private JTextField valField;
    private JLabel mainNameLabel;

    private UiComponents.BigSwatch bigSwatch;
    private UiComponents.SwatchWrapPanel swatchPanel;
    private UiComponents.RoundButton clearButton;

    private UiComponents.PillLabel cyclePill;
    private JLabel assignmentSubtitle;

    private JLabel statusLabel;
    private JLabel statusCycleLabel;

    private boolean syncing;

    public ColorPickerFrame(ColorPickerController controller) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        this.controller = controller;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImage(createAppIcon());
        buildUi();
        render(controller.viewModel());

        setMinimumSize(new Dimension(1120, 740));
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.max(1120, Math.min(1480, screen.width - 40));
        int h = Math.max(740, Math.min(940, screen.height - 70));
        setSize(w, h);
        setLocationRelativeTo(null);
    }

    // ---------------------------------------------------------------- UI build

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG_DEEP);
        setContentPane(root);

        root.add(buildHeader(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(14, 0));
        center.setBackground(UiTheme.BG_DEEP);
        center.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        center.add(buildPaletteCard(), BorderLayout.WEST);
        center.add(buildRightColumn(), BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        root.add(buildStatusBar(), BorderLayout.SOUTH);
    }

    private JComponent buildHeader() {
        HeaderPanel header = new HeaderPanel();
        header.setLayout(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 20));
        header.setPreferredSize(new Dimension(100, 78));

        JPanel brand = new JPanel(new BorderLayout(14, 0));
        brand.setOpaque(false);
        brand.add(new LogoMark(), BorderLayout.WEST);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("<html><span style='color:#F8268E'>MAC STUDIO</span> · COLOR PICKER</html>");
        title.setFont(UiTheme.font(Font.BOLD, 22));
        title.setForeground(UiTheme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitle = new JLabel("Подбор цветов светодиодов WS2812B 5050 для 44 окон угловых панелей");
        subtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        subtitle.setForeground(UiTheme.TEXT_MUTED);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        titles.add(Box.createVerticalGlue());
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(subtitle);
        titles.add(Box.createVerticalGlue());
        brand.add(titles, BorderLayout.CENTER);
        header.add(brand, BorderLayout.WEST);
        return header;
    }

    private static final int PALETTE_COLUMNS = 3;
    private static final int PALETTE_SWATCH = UiComponents.PaletteSwatch.SIZE;
    private static final int PALETTE_GAP = 6;
    private static final int PALETTE_PADDING = 10;
    private static final int PALETTE_SCROLLBAR_WIDTH = 12;
    private static final int PALETTE_CARD_WIDTH = PALETTE_PADDING * 2 + PALETTE_COLUMNS * PALETTE_SWATCH
            + (PALETTE_COLUMNS - 1) * PALETTE_GAP + PALETTE_SCROLLBAR_WIDTH;

    private JComponent buildPaletteCard() {
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout());
        card.setPreferredSize(new Dimension(PALETTE_CARD_WIDTH, 100));
        card.setMinimumSize(new Dimension(PALETTE_CARD_WIDTH, 100));

        JPanel inner = new JPanel(new BorderLayout(0, 8));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(PALETTE_PADDING, PALETTE_PADDING, PALETTE_PADDING, PALETTE_PADDING));
        JLabel title = new JLabel("Палитра проекта");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        inner.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, PALETTE_COLUMNS, PALETTE_GAP, PALETTE_GAP));
        grid.setOpaque(false);
        for (AppColor c : controller.viewModel().paletteColors()) {
            grid.add(new UiComponents.PaletteSwatch(c, () -> controller.onPaletteSwatchClicked(c)));
        }
        JScrollPane paletteScroll = new JScrollPane(new PaletteStrip(grid),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        paletteScroll.setBorder(BorderFactory.createEmptyBorder());
        paletteScroll.setOpaque(false);
        paletteScroll.getViewport().setOpaque(false);
        paletteScroll.getVerticalScrollBar().setUnitIncrement(18);
        paletteScroll.getVerticalScrollBar().setBlockIncrement(120);
        inner.add(paletteScroll, BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    /** Полоса палитры: фиксированная сетка 3 колонки слева, по ширине подстраивается под вьюпорт, высота — по содержимому. */
    private static final class PaletteStrip extends JPanel implements Scrollable {
        private PaletteStrip(JComponent grid) {
            super(new BorderLayout());
            setOpaque(false);
            add(grid, BorderLayout.WEST);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(18, visibleRect.height - 18);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private JComponent buildRightColumn() {
        JPanel col = new JPanel(new GridBagLayout());
        col.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, 12, 0);
        col.add(buildMainColorCard(), gc);

        gc.gridy = 1;
        gc.weighty = 0.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, 0, 0);
        col.add(buildSelectedCard(), gc);

        if (SHOW_ASSIGNMENT) {
            gc.gridy = 2;
            gc.weighty = 0.0;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.insets = new Insets(12, 0, 0, 0);
            col.add(buildAssignmentCard(), gc);
        } else {
            buildAssignmentCard();
        }

        gc.gridy = SHOW_ASSIGNMENT ? 3 : 2;
        gc.weighty = 1.0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.BOTH;
        gc.insets = new Insets(0, 0, 0, 0);
        JPanel glue = new JPanel();
        glue.setOpaque(false);
        col.add(glue, gc);
        return col;
    }

    private JComponent buildMainColorCard() {
        ColorPickerViewModel vm = controller.viewModel();
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout());
        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 16));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Цвет");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        mainNameLabel = new JLabel(vm.mainColor().fullLabel());
        mainNameLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        mainNameLabel.setForeground(UiTheme.ICE);
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(mainNameLabel);
        header.add(titles, BorderLayout.WEST);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.X_AXIS));
        hexField = new JTextField(vm.mainColor().hex(), 9);
        hexField.setFont(UiTheme.mono(Font.BOLD, 16));
        hexField.setHorizontalAlignment(JTextField.CENTER);
        hexField.setPreferredSize(new Dimension(116, 40));
        hexField.setMaximumSize(new Dimension(116, 40));
        hexField.setMinimumSize(new Dimension(116, 40));
        hexField.setToolTipText("HEX #RRGGBB — введите значение и нажмите Enter");
        hexField.addActionListener(e -> commitHexField());
        hexField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                commitHexField();
            }
        });
        controls.add(hexField);
        controls.add(Box.createHorizontalStrut(10));
        UiComponents.AccentButton addButton = new UiComponents.AccentButton("Добавить в список", UiTheme.PURPLE, UiTheme.PINK);
        addButton.setPreferredSize(new Dimension(196, 40));
        addButton.setMaximumSize(new Dimension(196, 40));
        addButton.setMinimumSize(new Dimension(196, 40));
        addButton.setToolTipText("Добавить текущий цвет в конец списка выбранных цветов");
        addButton.addActionListener(e -> controller.onAddCurrentClicked());
        controls.add(addButton);
        header.add(controls, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(14, 0));
        content.setOpaque(false);
        picker = new ColorPickerPanel(vm.mainColor());
        picker.setOnColorChanged(c -> {
            if (!syncing) {
                controller.onPickerColorChanged(c, picker.getHueDegrees(),
                        picker.getSaturationPercent(), picker.getValuePercent());
            }
        });
        content.add(picker, BorderLayout.CENTER);

        JPanel east = new JPanel();
        east.setOpaque(false);
        east.setLayout(new BoxLayout(east, BoxLayout.Y_AXIS));
        east.setPreferredSize(new Dimension(232, 200));
        mainSwatch = new UiComponents.MainSwatch(vm.mainColor());
        mainSwatch.setPreferredSize(new Dimension(232, 84));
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
        fields.setPreferredSize(new Dimension(232, 110));
        fields.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        fields.add(makeFieldCell("R", new Color(0xFF5266), rField));
        fields.add(makeFieldCell("G", new Color(0x58E08C), gField));
        fields.add(makeFieldCell("B", new Color(0x7E8CFF), bField));
        fields.add(makeFieldCell("H", UiTheme.CYAN, hueField));
        fields.add(makeFieldCell("S", UiTheme.PINK, satField));
        fields.add(makeFieldCell("V", UiTheme.CORAL, valField));
        east.add(fields);
        east.add(Box.createVerticalGlue());
        content.add(east, BorderLayout.EAST);

        inner.add(content, BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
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

    private JComponent buildSelectedCard() {
        ColorPickerViewModel vm = controller.viewModel();
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout());
        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JLabel title = new JLabel("Список выбранных цветов");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        header.add(title, BorderLayout.WEST);
        clearButton = new UiComponents.RoundButton("Очистить список", UiTheme.CORAL, true);
        clearButton.setPreferredSize(new Dimension(140, 28));
        clearButton.setToolTipText("Удалить все цвета из списка (предпросмотр вернётся к текущему цвету)");
        clearButton.addActionListener(e -> controller.onClearClicked());
        header.add(clearButton, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        bigSwatch = new UiComponents.BigSwatch(vm.mainColor());
        bigSwatch.setOnClick(() -> controller.onBigSwatchClicked());
        swatchPanel = new UiComponents.SwatchWrapPanel();
        swatchPanel.setBig(bigSwatch);
        inner.add(swatchPanel, BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildAssignmentCard() {
        ColorPickerViewModel vm = controller.viewModel();
        UiComponents.CardPanel card = new UiComponents.CardPanel(new BorderLayout());
        JPanel inner = new JPanel(new BorderLayout(0, 6));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Назначение цветов окнам 1–44");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        assignmentSubtitle = new JLabel("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod M");
        assignmentSubtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        assignmentSubtitle.setForeground(UiTheme.TEXT_MUTED);
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(assignmentSubtitle);
        header.add(titles, BorderLayout.WEST);
        cyclePill = new UiComponents.PillLabel("Цикл: 1 цвет", UiTheme.CYAN, UiTheme.ICE);
        JPanel pillWrap = new JPanel(new BorderLayout());
        pillWrap.setOpaque(false);
        pillWrap.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        pillWrap.add(cyclePill, BorderLayout.EAST);
        header.add(pillWrap, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        List<Assignment.Entry> initial = vm.assignment();
        Color[] accents = {UiTheme.CYAN, UiTheme.PINK, UiTheme.CORAL, new Color(0x9678BE)};
        JPanel groups = new JPanel();
        groups.setOpaque(false);
        groups.setLayout(new BoxLayout(groups, BoxLayout.Y_AXIS));
        groups.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        for (int corner = 1; corner <= Assignment.CORNERS; corner++) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setPreferredSize(new Dimension(600, 58));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
            row.setMinimumSize(new Dimension(400, 58));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(new UiComponents.CornerLabel(corner, accents[corner - 1]), BorderLayout.WEST);
            JPanel tiles = new JPanel(new GridLayout(1, Assignment.WINDOWS_PER_CORNER, 6, 0));
            tiles.setOpaque(false);
            for (int local = 1; local <= Assignment.WINDOWS_PER_CORNER; local++) {
                int wNum = (corner - 1) * Assignment.WINDOWS_PER_CORNER + local;
                UiComponents.WindowTile tile = new UiComponents.WindowTile(initial.get(wNum - 1), vm.fallbackCycle());
                windowTiles.add(tile);
                tiles.add(tile);
            }
            row.add(tiles, BorderLayout.CENTER);
            groups.add(row);
            if (corner < Assignment.CORNERS) {
                groups.add(Box.createVerticalStrut(6));
            }
        }
        JPanel groupsWrap = new JPanel(new BorderLayout());
        groupsWrap.setOpaque(false);
        groupsWrap.add(groups, BorderLayout.NORTH);
        inner.add(groupsWrap, BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(UiTheme.BG_DEEP);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.BORDER),
                BorderFactory.createEmptyBorder(7, 18, 7, 18)));
        statusLabel = new JLabel(" ");
        statusLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        statusLabel.setForeground(UiTheme.TEXT_SOFT);
        statusCycleLabel = new JLabel(" ");
        statusCycleLabel.setFont(UiTheme.font(Font.BOLD, 12));
        statusCycleLabel.setForeground(UiTheme.CYAN);
        bar.add(statusLabel, BorderLayout.CENTER);
        bar.add(statusCycleLabel, BorderLayout.EAST);
        return bar;
    }

    // ----------------------------------------------------- ColorPickerView

    @Override
    public void render(ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        applyMainColorToControls(vm);
        syncSelectedSwatches(vm);
        if (bigSwatch != null) {
            bigSwatch.setColor(vm.mainColor());
            bigSwatch.setSelected(vm.mainSelected());
        }
        if (clearButton != null) {
            clearButton.setEnabled(vm.canClearSelected());
        }
        updateAssignment(vm);
    }

    @Override
    public void showStatus(StatusMessage status) {
        if (status == null) {
            return;
        }
        Color color = switch (status.level()) {
            case OK -> UiTheme.CYAN;
            case WARN -> UiTheme.CORAL;
            case INFO -> UiTheme.TEXT_SOFT;
        };
        statusLabel.setForeground(color);
        statusLabel.setText(status.text());
        statusLabel.setToolTipText(status.text());
    }

    @Override
    public void beep() {
        Toolkit.getDefaultToolkit().beep();
    }

    // ------------------------------------------------------------- отрисовка

    private void applyMainColorToControls(ColorPickerViewModel vm) {
        if (picker == null) {
            return;
        }
        AppColor c = vm.mainColor();
        syncing = true;
        try {
            picker.setHsv(vm.hsv(), c);
            hexField.setText(c.hex());
            rField.setText(String.valueOf(c.r));
            gField.setText(String.valueOf(c.g));
            bField.setText(String.valueOf(c.b));
            hueField.setText(String.valueOf(Math.round(vm.hsv().hue())));
            satField.setText(String.valueOf(Math.round(vm.hsv().saturation() * 100f)));
            valField.setText(String.valueOf(Math.round(vm.hsv().value() * 100f)));
            mainNameLabel.setText(c.fullLabel());
            mainSwatch.setColor(c);
            if (bigSwatch != null) {
                bigSwatch.setColor(c);
            }
        } finally {
            syncing = false;
        }
    }

    private void syncSelectedSwatches(ColorPickerViewModel vm) {
        if (swatchPanel == null) {
            return;
        }
        List<AppColor> sel = vm.selectedColors();
        boolean same = sel.size() == renderedSelected.size();
        if (same) {
            for (int i = 0; i < sel.size(); i++) {
                if (!sel.get(i).sameRgb(renderedSelected.get(i))) {
                    same = false;
                    break;
                }
            }
        }
        if (!same) {
            renderedSelected = List.copyOf(sel);
            selectedSwatches.clear();
            for (int i = 0; i < sel.size(); i++) {
                final int idx = i;
                UiComponents.SelectedSwatch sw = new UiComponents.SelectedSwatch(i, sel.size(), sel.get(i),
                        () -> controller.onSelectedSwatchClicked(idx),
                        () -> controller.onMoveSwatch(idx, -1),
                        () -> controller.onMoveSwatch(idx, 1),
                        () -> controller.onRemoveSwatch(idx));
                selectedSwatches.add(sw);
            }
            swatchPanel.setSmall(new ArrayList<>(selectedSwatches));
        }
        int smallIdx = vm.selectedSmallIndex();
        for (int i = 0; i < selectedSwatches.size(); i++) {
            selectedSwatches.get(i).setActive(i == smallIdx);
        }
        if (bigSwatch != null) {
            bigSwatch.setSelected(vm.mainSelected());
        }
        swatchPanel.revalidate();
        swatchPanel.repaint();
    }

    private void updateAssignment(ColorPickerViewModel vm) {
        List<Assignment.Entry> entries = vm.assignment();
        boolean fallback = vm.fallbackCycle();
        for (int i = 0; i < windowTiles.size() && i < entries.size(); i++) {
            windowTiles.get(i).setEntry(entries.get(i), fallback);
        }
        updateCycleStatus(vm);
    }

    private void updateCycleStatus(ColorPickerViewModel vm) {
        int m = vm.cycleLength();
        if (vm.fallbackCycle()) {
            statusCycleLabel.setText("Цикл: резервный — текущий цвет для всех 44 окон");
            statusCycleLabel.setForeground(UiTheme.mix(UiTheme.CORAL, Color.WHITE, 0.25));
            if (cyclePill != null) {
                cyclePill.set("Резерв: текущий цвет как 1 цвет", UiTheme.CORAL, Color.WHITE);
            }
            if (assignmentSubtitle != null) {
                assignmentSubtitle.setText("Список выбранных цветов пуст → все 44 окна получают текущий цвет как один цвет цикла");
            }
        } else {
            statusCycleLabel.setText("Цикл: " + m + " " + RussianPlural.colorsWord(m)
                    + " · окно N → цвет[(N−1) mod " + m + "]");
            statusCycleLabel.setForeground(UiTheme.CYAN);
            if (cyclePill != null) {
                cyclePill.set("Цикл: " + m + " " + RussianPlural.colorsWord(m) + " · 44 окна", UiTheme.CYAN, UiTheme.ICE);
            }
            if (assignmentSubtitle != null) {
                assignmentSubtitle.setText("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod " + m
                        + " (порядок — как в списке)");
            }
        }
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

    // ------------------------------------------------------------- decorations

    private static BufferedImage createAppIcon() {
        int s = 64;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        UiTheme.aa(g);
        g.setPaint(new GradientPaint(0, 0, UiTheme.PINK, s, s, UiTheme.PURPLE));
        g.fill(UiComponents.rr(4, 4, s - 8, s - 8, 16));
        g.setPaint(new GradientPaint(0, 4, UiTheme.alpha(Color.WHITE, 80), 0, (float) (s * 0.5), UiTheme.alpha(Color.WHITE, 0)));
        g.fill(UiComponents.rr(6, 6, s - 12, s * 0.42, 13));
        g.setColor(UiTheme.alpha(Color.WHITE, 110));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(UiComponents.rr(5, 5, s - 10, s - 10, 15));
        Color[] dots = {UiTheme.ICE, UiTheme.CYAN, UiTheme.CORAL, Color.WHITE};
        int[] xs = {17, 35, 17, 35};
        int[] ys = {17, 17, 35, 35};
        for (int i = 0; i < 4; i++) {
            g.setColor(dots[i]);
            g.fill(UiComponents.rr(xs[i], ys[i], 12, 12, 5));
        }
        g.dispose();
        return img;
    }

    /** Фоновая шапка с градиентом и акцентной линией. */
    private static final class HeaderPanel extends JPanel {
        private HeaderPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, UiTheme.BG_DEEP, w, h, UiTheme.mix(UiTheme.BG_DEEP, UiTheme.BG, 0.85)));
            g2.fillRect(0, 0, w, h);
            float[] fr = {0f, 1f};
            g2.setPaint(new RadialGradientPaint(new Point2D.Float(w - 150f, h / 2f), Math.max(180f, h * 3.2f),
                    fr, new Color[]{UiTheme.alpha(UiTheme.PINK, 42), UiTheme.alpha(UiTheme.PINK, 0)}));
            g2.fillRect(0, 0, w, h);
            g2.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.38f, h / 2f), 240f,
                    fr, new Color[]{UiTheme.alpha(UiTheme.CYAN, 20), UiTheme.alpha(UiTheme.CYAN, 0)}));
            g2.fillRect(0, 0, w, h);
            g2.setPaint(new GradientPaint(0, h - 2, UiTheme.PINK, w / 2f, h - 2, UiTheme.PURPLE));
            g2.fillRect(0, h - 2, w / 2, 2);
            g2.setPaint(new GradientPaint(w / 2f, h - 2, UiTheme.PURPLE, w, h - 2, UiTheme.CYAN));
            g2.fillRect(w / 2, h - 2, w - w / 2, 2);
            g2.setColor(UiTheme.alpha(Color.BLACK, 120));
            g2.fillRect(0, h - 3, w, 1);
            g2.dispose();
        }
    }

    /** Логотип: скруглённый квадрат с 4 «окнами»-светодиодами. */
    private static final class LogoMark extends JComponent {
        private LogoMark() {
            setPreferredSize(new Dimension(46, 46));
            setMinimumSize(new Dimension(46, 46));
            setMaximumSize(new Dimension(46, 46));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int s = Math.min(getWidth(), getHeight());
            int ox = (getWidth() - s) / 2;
            int oy = (getHeight() - s) / 2;
            for (int i = 4; i >= 1; i--) {
                g2.setColor(UiTheme.alpha(UiTheme.PURPLE, 16));
                g2.fill(UiComponents.rr(ox - i * 1.5 + 2, oy - i * 1.5 + 2, s + i * 3 - 4, s + i * 3 - 4, 16 + i));
            }
            g2.setPaint(new GradientPaint(ox, oy, UiTheme.PINK, ox + s, oy + s, UiTheme.PURPLE));
            g2.fill(UiComponents.rr(ox + 2, oy + 2, s - 4, s - 4, 14));
            g2.setPaint(new GradientPaint(0, oy + 2, UiTheme.alpha(Color.WHITE, 95), 0, (float) (oy + s * 0.55), UiTheme.alpha(Color.WHITE, 0)));
            g2.fill(UiComponents.rr(ox + 4, oy + 4, s - 8, s * 0.5, 11));
            g2.setColor(UiTheme.alpha(Color.WHITE, 120));
            g2.setStroke(new BasicStroke(1.4f));
            g2.draw(UiComponents.rr(ox + 3, oy + 3, s - 6, s - 6, 13));
            Color[] dots = {UiTheme.ICE, UiTheme.CYAN, UiTheme.CORAL, Color.WHITE};
            int d = 10;
            int x1 = ox + s / 2 - d - 3;
            int x2 = ox + s / 2 + 3;
            int y1 = oy + s / 2 - d - 3;
            int y2 = oy + s / 2 + 3;
            int[][] pos = {{x1, y1}, {x2, y1}, {x1, y2}, {x2, y2}};
            for (int i = 0; i < 4; i++) {
                g2.setColor(UiTheme.alpha(Color.BLACK, 60));
                g2.fill(UiComponents.rr(pos[i][0] + 1, pos[i][1] + 1, d, d, 4));
                g2.setColor(dots[i]);
                g2.fill(UiComponents.rr(pos[i][0], pos[i][1], d, d, 4));
            }
            g2.dispose();
        }
    }
}
