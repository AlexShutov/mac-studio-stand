package ru.macstudio.colorpicker;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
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
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Главное окно приложения «Color Picker» в тёмной теме проекта. */
public final class ColorPickerFrame extends JFrame {
    private static final boolean SHOW_ASSIGNMENT = false;

    private final ColorState state;
    private final Path outputPath;
    private final boolean loadedExisting;
    private final String initialMessage;

    private final List<UiComponents.WindowTile> windowTiles = new ArrayList<>();
    private final List<UiComponents.SelectedSwatch> selectedSwatches = new ArrayList<>();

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
    private JPanel swatchPanel;
    private JScrollPane selectedScroll;
    private UiComponents.RoundButton clearButton;

    private UiComponents.PillLabel cyclePill;
    private JLabel assignmentSubtitle;

    private JLabel statusLabel;
    private JLabel statusCycleLabel;

    private int activeSelectedIndex = -1;
    private Timer autosaveTimer;
    private boolean dirty;
    private boolean syncing;

    public ColorPickerFrame(ColorState state, Path outputPath, boolean loadedExisting, String initialMessage) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        this.state = state;
        this.outputPath = outputPath;
        this.loadedExisting = loadedExisting;
        this.initialMessage = initialMessage;

        autosaveTimer = new Timer(450, e -> saveState(false));
        autosaveTimer.setRepeats(false);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setIconImage(createAppIcon());
        initActiveSelection();
        buildUi();
        applyMainColorToControls();
        refreshSelectedList(false);
        updateAssignment();
        showInitialStatus();
        installShortcuts();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                autosaveTimer.stop();
                if (dirty) {
                    saveState(false);
                }
                dispose();
            }
        });

        setMinimumSize(new Dimension(1120, 740));
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.max(1120, Math.min(1480, screen.width - 40));
        int h = Math.max(740, Math.min(940, screen.height - 70));
        setSize(w, h);
        setLocationRelativeTo(null);
    }

    public Path getOutputPath() {
        return outputPath;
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

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        UiComponents.AccentButton saveButton = new UiComponents.AccentButton("Сохранить цвета", UiTheme.PINK, UiTheme.PURPLE);
        saveButton.setPreferredSize(new Dimension(196, 40));
        saveButton.setMaximumSize(new Dimension(196, 40));
        saveButton.setMinimumSize(new Dimension(196, 40));
        saveButton.setToolTipText("Сохранить цвета в colors.json (Ctrl+S)");
        saveButton.addActionListener(e -> saveState(true));
        right.add(Box.createVerticalGlue());
        right.add(saveButton);
        right.add(Box.createVerticalGlue());
        header.add(right, BorderLayout.EAST);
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
        for (AppColor c : Palette.ALL) {
            grid.add(new UiComponents.PaletteSwatch(c, () -> onPaletteSwatchClicked(c)));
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

    private void onPaletteSwatchClicked(AppColor preset) {
        AppColor picked = AppColor.rgb(preset.r, preset.g, preset.b);
        boolean changed = !state.getMainColor().sameRgb(picked);
        state.setMainColor(picked);
        activeSelectedIndex = -1;
        refreshActiveHighlight();
        applyMainColorToControls();
        updateAssignment();
        if (changed) {
            scheduleAutosave();
        }
        statusInfo("Текущий цвет: " + picked.fullLabel() + " " + picked.hex() + " · из палитры проекта");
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
        gc.weighty = 1.0;
        gc.fill = GridBagConstraints.BOTH;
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
        return col;
    }

    private JComponent buildMainColorCard() {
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
        mainNameLabel = new JLabel(state.getMainColor().fullLabel());
        mainNameLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        mainNameLabel.setForeground(UiTheme.ICE);
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(mainNameLabel);
        header.add(titles, BorderLayout.WEST);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.X_AXIS));
        hexField = new JTextField(state.getMainColor().hex(), 9);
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
        addButton.addActionListener(e -> onAddToSelected());
        controls.add(addButton);
        header.add(controls, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(14, 0));
        content.setOpaque(false);
        picker = new ColorPickerPanel(state.getMainColor());
        picker.setOnColorChanged(this::commitMainColor);
        content.add(picker, BorderLayout.CENTER);

        JPanel east = new JPanel();
        east.setOpaque(false);
        east.setLayout(new BoxLayout(east, BoxLayout.Y_AXIS));
        east.setPreferredSize(new Dimension(232, 200));
        mainSwatch = new UiComponents.MainSwatch(state.getMainColor());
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
        clearButton.addActionListener(e -> onClearSelected());
        header.add(clearButton, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(14, 0));
        body.setOpaque(false);
        bigSwatch = new UiComponents.BigSwatch(state.getMainColor());
        bigSwatch.setOnClick(this::deselectActive);
        body.add(bigSwatch, BorderLayout.WEST);

        swatchPanel = new JPanel(new UiComponents.WrapLayout(FlowLayout.LEFT, 8, 8));
        swatchPanel.setOpaque(false);
        swatchPanel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        selectedScroll = makeScroll(swatchPanel);
        body.add(selectedScroll, BorderLayout.CENTER);
        inner.add(body, BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildAssignmentCard() {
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

        List<Assignment.Entry> initial = state.assignment();
        JPanel groups = new JPanel();
        groups.setOpaque(false);
        groups.setLayout(new BoxLayout(groups, BoxLayout.Y_AXIS));
        groups.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        Color[] accents = {UiTheme.CYAN, UiTheme.PINK, UiTheme.CORAL, new Color(0x9678BE)};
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
                UiComponents.WindowTile tile = new UiComponents.WindowTile(initial.get(wNum - 1), state.isFallback());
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

    private static JScrollPane makeScroll(Component view) {
        JScrollPane sp = new JScrollPane(view, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.getVerticalScrollBar().setBlockIncrement(140);
        return sp;
    }

    // ------------------------------------------------------------ logic & state

    private void initActiveSelection() {
        List<AppColor> sel = state.getSelectedColors();
        if (sel.isEmpty()) {
            activeSelectedIndex = -1;
            return;
        }
        int idx = state.activeIndexForMain();
        activeSelectedIndex = idx;
        state.setMainColor(sel.get(idx));
    }

    private void installShortcuts() {
        JRootPane rp = getRootPane();
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), "save-colors");
        rp.getActionMap().put("save-colors", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveState(true);
            }
        });
    }

    private void applyMainColorToControls() {
        if (picker == null) {
            return;
        }
        AppColor c = state.getMainColor();
        syncing = true;
        try {
            picker.setColor(c);
            hexField.setText(c.hex());
            rField.setText(String.valueOf(c.r));
            gField.setText(String.valueOf(c.g));
            bField.setText(String.valueOf(c.b));
            hueField.setText(String.valueOf(Math.round(picker.getHueDegrees())));
            satField.setText(String.valueOf(Math.round(picker.getSaturationPercent())));
            valField.setText(String.valueOf(Math.round(picker.getValuePercent())));
            mainNameLabel.setText(c.fullLabel());
            mainSwatch.setColor(c);
            if (bigSwatch != null) {
                bigSwatch.setColor(c);
            }
        } finally {
            syncing = false;
        }
    }

    private void commitMainColor(AppColor c) {
        if (syncing || c == null) {
            return;
        }
        boolean changed = !state.getMainColor().sameRgb(c);
        List<AppColor> sel = state.getSelectedColors();
        int active = activeSelectedIndex;
        boolean activeChanged = active >= 0 && active < sel.size() && !sel.get(active).sameRgb(c);
        state.setMainColor(c);
        if (active >= 0 && active < sel.size()) {
            state.setSelected(active, c);
            if (activeChanged && active < selectedSwatches.size()) {
                selectedSwatches.get(active).setColor(c);
            }
        }
        applyMainColorToControls();
        updateAssignment();
        if (changed || activeChanged) {
            scheduleAutosave();
        }
    }

    private void commitHexField() {
        if (syncing) {
            return;
        }
        AppColor parsed = AppColor.fromHex(hexField.getText());
        if (parsed == null) {
            hexField.setText(state.getMainColor().hex());
            statusWarn("HEX должен быть вида #RRGGBB — оставлено прежнее значение " + state.getMainColor().hex());
            return;
        }
        commitMainColor(parsed);
    }

    private void commitRgbFields() {
        if (syncing) {
            return;
        }
        AppColor cur = state.getMainColor();
        int r = readClampedField(rField, cur.r, 0, 255);
        int g = readClampedField(gField, cur.g, 0, 255);
        int b = readClampedField(bField, cur.b, 0, 255);
        commitMainColor(AppColor.rgb(r, g, b));
    }

    private void commitHsvFields() {
        if (syncing) {
            return;
        }
        int h = readClampedField(hueField, Math.round(picker.getHueDegrees()), 0, 360);
        int s = readClampedField(satField, Math.round(picker.getSaturationPercent()), 0, 100);
        int v = readClampedField(valField, Math.round(picker.getValuePercent()), 0, 100);
        AppColor c = picker.setHsvFromUi(h, s, v);
        commitMainColor(c);
    }

    private int readClampedField(JTextField field, int fallback, int min, int max) {
        String text = field.getText() == null ? "" : field.getText().trim();
        try {
            int v = Integer.parseInt(text);
            if (v < min) {
                v = min;
            }
            if (v > max) {
                v = max;
            }
            field.setText(String.valueOf(v));
            return v;
        } catch (NumberFormatException ex) {
            field.setText(String.valueOf(fallback));
            return fallback;
        }
    }

    private void onSelectedSwatchClicked(int index) {
        List<AppColor> sel = state.getSelectedColors();
        if (index < 0 || index >= sel.size()) {
            return;
        }
        activeSelectedIndex = index;
        AppColor c = sel.get(index);
        boolean changed = !state.getMainColor().sameRgb(c);
        state.setMainColor(c);
        applyMainColorToControls();
        refreshActiveHighlight();
        updateAssignment();
        if (changed) {
            scheduleAutosave();
        }
        statusInfo("Текущий цвет: " + c.fullLabel() + " " + c.hex() + " · позиция "
                + (index + 1) + " из " + sel.size());
    }

    private void refreshActiveHighlight() {
        for (int i = 0; i < selectedSwatches.size(); i++) {
            selectedSwatches.get(i).setActive(i == activeSelectedIndex);
        }
    }

    private void deselectActive() {
        if (activeSelectedIndex < 0) {
            return;
        }
        activeSelectedIndex = -1;
        refreshActiveHighlight();
        statusInfo("Выделение снято — правки меняют только текущий цвет, «Добавить в список» добавит его как новый");
    }

    private void onAddToSelected() {
        AppColor c = state.getMainColor();
        int existing = state.indexOfRgb(c.r, c.g, c.b);
        if (existing >= 0) {
            Toolkit.getDefaultToolkit().beep();
            statusWarn("Цвет " + c.fullLabel() + " " + c.hex() + " уже есть в списке (позиция "
                    + (existing + 1) + ") — дубль не добавлен");
            return;
        }
        state.addSelected(c);
        activeSelectedIndex = state.getSelectedColors().size() - 1;
        refreshSelectedList(true);
        updateAssignment();
        scheduleAutosave();
        statusOk("Цвет " + c.fullLabel() + " " + c.hex() + " добавлен в список (позиция "
                + (activeSelectedIndex + 1) + " из " + state.cycleLength() + ")");
    }

    private void moveSelected(int index, int dir) {
        List<AppColor> sel = state.getSelectedColors();
        if (index < 0 || index >= sel.size()) {
            return;
        }
        AppColor c = sel.get(index);
        boolean moved = dir < 0 ? state.moveUp(index) : state.moveDown(index);
        if (!moved) {
            return;
        }
        int target = index + dir;
        if (activeSelectedIndex == index) {
            activeSelectedIndex = target;
        } else if (activeSelectedIndex == target) {
            activeSelectedIndex = index;
        }
        refreshSelectedList(false);
        updateAssignment();
        scheduleAutosave();
        statusInfo("Цвет " + c.fullLabel() + " " + c.hex() + " перемещён на позицию " + (target + 1) + " в цикле");
    }

    private void removeSelectedAt(int index) {
        if (index < 0 || index >= state.getSelectedColors().size()) {
            return;
        }
        boolean wasActive = index == activeSelectedIndex;
        AppColor removed = state.removeSelected(index);
        int newSize = state.getSelectedColors().size();
        if (newSize == 0) {
            activeSelectedIndex = -1;
        } else if (wasActive) {
            int ni = Math.min(index, newSize - 1);
            activeSelectedIndex = ni;
            state.setMainColor(state.getSelectedColors().get(ni));
        } else if (index < activeSelectedIndex) {
            activeSelectedIndex--;
        }
        applyMainColorToControls();
        refreshSelectedList(false);
        updateAssignment();
        scheduleAutosave();
        statusInfo("Цвет " + removed.fullLabel() + " " + removed.hex() + " удалён из списка · осталось "
                + newSize + " " + colorsWord(newSize));
    }

    private void onClearSelected() {
        if (state.isFallback()) {
            return;
        }
        state.clearSelected();
        activeSelectedIndex = -1;
        applyMainColorToControls();
        refreshSelectedList(false);
        updateAssignment();
        scheduleAutosave();
        statusInfo("Список выбранных цветов очищен — используется текущий цвет как один цвет цикла");
    }

    private void refreshSelectedList(boolean scrollBottom) {
        if (swatchPanel == null) {
            return;
        }
        int oldScroll = selectedScroll.getVerticalScrollBar().getValue();
        swatchPanel.removeAll();
        selectedSwatches.clear();
        List<AppColor> sel = state.getSelectedColors();
        if (sel.isEmpty()) {
            activeSelectedIndex = -1;
        } else if (activeSelectedIndex < 0 || activeSelectedIndex >= sel.size()) {
            activeSelectedIndex = 0;
        }
        for (int i = 0; i < sel.size(); i++) {
            final int idx = i;
            UiComponents.SelectedSwatch sw = new UiComponents.SelectedSwatch(i, sel.size(), sel.get(i),
                    () -> onSelectedSwatchClicked(idx),
                    () -> moveSelected(idx, -1),
                    () -> moveSelected(idx, 1),
                    () -> removeSelectedAt(idx));
            sw.setActive(i == activeSelectedIndex);
            selectedSwatches.add(sw);
            swatchPanel.add(sw);
        }
        clearButton.setEnabled(!sel.isEmpty());
        if (bigSwatch != null) {
            bigSwatch.setColor(state.getMainColor());
        }
        swatchPanel.revalidate();
        swatchPanel.repaint();
        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = selectedScroll.getVerticalScrollBar();
            int max = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
            bar.setValue(scrollBottom ? max : Math.min(oldScroll, max));
        });
    }

    private void updateAssignment() {
        List<Assignment.Entry> entries = state.assignment();
        boolean fallback = state.isFallback();
        for (int i = 0; i < windowTiles.size() && i < entries.size(); i++) {
            windowTiles.get(i).setEntry(entries.get(i), fallback);
        }
        updateCycleStatus();
    }

    private void updateCycleStatus() {
        int m = state.cycleLength();
        if (state.isFallback()) {
            statusCycleLabel.setText("Цикл: резервный — текущий цвет для всех 44 окон");
            statusCycleLabel.setForeground(UiTheme.mix(UiTheme.CORAL, Color.WHITE, 0.25));
            if (cyclePill != null) {
                cyclePill.set("Резерв: текущий цвет как 1 цвет", UiTheme.CORAL, Color.WHITE);
            }
            if (assignmentSubtitle != null) {
                assignmentSubtitle.setText("Список выбранных цветов пуст → все 44 окна получают текущий цвет как один цвет цикла");
            }
        } else {
            statusCycleLabel.setText("Цикл: " + m + " " + colorsWord(m) + " · окно N → цвет[(N−1) mod " + m + "]");
            statusCycleLabel.setForeground(UiTheme.CYAN);
            if (cyclePill != null) {
                cyclePill.set("Цикл: " + m + " " + colorsWord(m) + " · 44 окна", UiTheme.CYAN, UiTheme.ICE);
            }
            if (assignmentSubtitle != null) {
                assignmentSubtitle.setText("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod " + m
                        + " (порядок — как в списке)");
            }
        }
    }

    private void scheduleAutosave() {
        dirty = true;
        autosaveTimer.restart();
        statusSet("Есть изменения — автосохранение…", UiTheme.TEXT_MUTED);
    }

    private void saveState(boolean manual) {
        autosaveTimer.stop();
        try {
            Path saved = ColorStore.save(state, outputPath);
            dirty = false;
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            int m = state.cycleLength();
            String msg = (manual ? "Сохранено: " : "Автосохранено: ") + saved + " · " + time + " · "
                    + m + " " + colorsWord(m) + " цикла · 44 окна"
                    + (state.isFallback() ? " (резервный текущий цвет)" : "");
            statusOk(msg);
        } catch (IOException ex) {
            statusWarn("Ошибка сохранения " + outputPath + ": " + ex.getMessage());
            if (manual) {
                JOptionPane.showMessageDialog(this,
                        "Не удалось сохранить файл:\n" + outputPath + "\n\n" + ex.getMessage(),
                        "Сохранение цветов", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showInitialStatus() {
        if (initialMessage != null) {
            statusWarn(initialMessage);
            return;
        }
        AppColor main = state.getMainColor();
        int m = state.cycleLength();
        if (loadedExisting) {
            statusInfo("Загружено при старте: " + outputPath + " · текущий " + main.fullLabel() + " " + main.hex()
                    + " · цикл: " + m + " " + colorsWord(m)
                    + (state.isFallback() ? " (резервный текущий цвет)" : ""));
        } else {
            statusInfo("Файл для сохранения: " + outputPath
                    + " · colors.json ещё не создан — нажмите «Сохранить цвета» (Ctrl+S); правки автосохраняются");
        }
    }

    private void statusSet(String text, Color color) {
        statusLabel.setForeground(color);
        statusLabel.setText(text);
        statusLabel.setToolTipText(text);
    }

    private void statusOk(String text) {
        statusSet(text, UiTheme.CYAN);
    }

    private void statusInfo(String text) {
        statusSet(text, UiTheme.TEXT_SOFT);
    }

    private void statusWarn(String text) {
        statusSet(text, UiTheme.CORAL);
    }

    static String colorsWord(int n) {
        int m100 = Math.abs(n) % 100;
        int m10 = m100 % 10;
        if (m100 >= 11 && m100 <= 19) {
            return "цветов";
        }
        if (m10 == 1) {
            return "цвет";
        }
        if (m10 >= 2 && m10 <= 4) {
            return "цвета";
        }
        return "цветов";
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
