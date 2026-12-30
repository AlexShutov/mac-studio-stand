package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HslColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Нативный Java2D honeycomb-пикер: большой шестиугольник из 61 цветной ячейки
 * (9 рядов 5..9..5) для текущего оттенка, гексагональная полоса Hue из 24 ячеек
 * (шаг 15°, сетка 3×8 со сдвигом рядов), ряд из 6 серых ячеек и превью текущего цвета.
 * Пикер отображает переданный HSV через {@link #showColor} и излучает выбор пользователя.
 */
public final class HexagonalColorPicker extends JComponent implements ColorPicker {
    /** Постоянный размер honeycomb-пикера: не растягивается ни по ширине, ни по высоте. */
    public static final int PREF_W = 300;
    public static final int PREF_H = 204;
    public static final int MIN_W = PREF_W;
    public static final int MIN_H = PREF_H;

    private static final float SQRT3 = (float) Math.sqrt(3.0);
    private static final int[] ROW_LENGTHS = {5, 6, 7, 8, 9, 8, 7, 6, 5};
    private static final int HUE_CELL_COUNT = 24;
    private static final int GRAY_CELL_COUNT = 6;
    private static final int KIND_COLOR = 0;
    private static final int KIND_HUE = 1;
    private static final int KIND_GRAY = 2;

    private final List<ColorCell> colorCells = new ArrayList<>();
    private final List<HueCell> hueCells = new ArrayList<>();
    private final List<GrayCell> grayCells = new ArrayList<>();

    private float hue;
    private float sat;
    private float val;
    private AppColor color = AppColor.rgb(0, 0, 0);
    private Listener listener;

    private Layout layout;
    private int layoutW = -1;
    private int layoutH = -1;
    private int hoverKind = -1;
    private int hoverIndex = -1;
    private boolean mouseDown;
    private String draggedKey = "";

    public HexagonalColorPicker() {
        buildCells();
        setPreferredSize(new Dimension(PREF_W, PREF_H));
        setMinimumSize(new Dimension(PREF_W, PREF_H));
        setMaximumSize(new Dimension(PREF_W, PREF_H));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("<html><b>Hexagonal Color Picker</b><br>Клик по соте выбирает цвет текущего оттенка;"
                + "<br>полоса справа меняет оттенок, серый ряд — насыщенность 0.</html>");
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                requestFocusInWindow();
                mouseDown = true;
                int[] hit = hitTest(e.getX(), e.getY());
                if (hit != null) {
                    draggedKey = hit[0] + ":" + hit[1];
                    emitCell(hit[0], hit[1]);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!mouseDown || (e.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) == 0) {
                    return;
                }
                int[] hit = hitTest(e.getX(), e.getY());
                if (hit == null) {
                    return;
                }
                String key = hit[0] + ":" + hit[1];
                if (!key.equals(draggedKey)) {
                    draggedKey = key;
                    emitCell(hit[0], hit[1]);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                mouseDown = false;
                draggedKey = "";
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e.getX(), e.getY());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoverKind >= 0) {
                    hoverKind = -1;
                    hoverIndex = -1;
                    repaint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private void buildCells() {
        float unitW = SQRT3;
        float minX = -4f * unitW;
        float maxX = 4f * unitW;
        for (int r = 0; r < ROW_LENGTHS.length; r++) {
            int len = ROW_LENGTHS[r];
            for (int c = 0; c < len; c++) {
                float cx = (c - (len - 1) / 2f) * unitW;
                float t = maxX - minX <= 1e-6f ? 0.5f : (cx - minX) / (maxX - minX);
                float s = 0.06f + t * 0.94f;
                float l = 0.93f - (r * 1.5f / 12f) * 0.85f;
                colorCells.add(new ColorCell(s, l));
            }
        }
        for (int i = 0; i < HUE_CELL_COUNT; i++) {
            hueCells.add(new HueCell(i * 15f));
        }
        for (int k = 0; k < GRAY_CELL_COUNT; k++) {
            float v = 0.08f + k * (0.84f / (GRAY_CELL_COUNT - 1));
            grayCells.add(new GrayCell(v));
        }
    }

    @Override
    public JComponent component() {
        return this;
    }

    @Override
    public void showColor(HsvColor hsv) {
        if (hsv == null) {
            return;
        }
        hue = normHue(hsv.hue());
        sat = clamp01(hsv.saturation());
        val = clamp01(hsv.value());
        int[] rgb = new HsvColor(hue, sat, val).toRgb();
        color = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        repaint();
    }

    @Override
    public void setOnColorChanged(Listener listener) {
        this.listener = listener;
    }

    @Override
    public AppColor selectedColor() {
        return color;
    }

    @Override
    public HsvColor selectedHsv() {
        return new HsvColor(hue, sat, val);
    }

    public int colorCellCount() {
        return colorCells.size();
    }

    public int hueCellCount() {
        return hueCells.size();
    }

    public int grayCellCount() {
        return grayCells.size();
    }

    public Point colorCellCenter(int index) {
        ensureLayout();
        CellGeometry g = layout.colorCells[index];
        return new Point(Math.round(g.cx), Math.round(g.cy));
    }

    public Point hueCellCenter(int index) {
        ensureLayout();
        CellGeometry g = layout.hueCells[index];
        return new Point(Math.round(g.cx), Math.round(g.cy));
    }

    public Point grayCellCenter(int index) {
        ensureLayout();
        CellGeometry g = layout.grayCells[index];
        return new Point(Math.round(g.cx), Math.round(g.cy));
    }

    public Point previewCenter() {
        ensureLayout();
        return new Point(Math.round(layout.previewX), Math.round(layout.previewY));
    }

    public int previewRadius() {
        ensureLayout();
        return Math.round(layout.previewRadius);
    }

    /** Цвет цветной ячейки для переданного оттенка (HSL сетки). */
    public AppColor colorAtCell(int index, float hueDeg) {
        ColorCell c = colorCells.get(index);
        int[] rgb = HslColor.hslToRgb(hueDeg, c.sat, c.light);
        return AppColor.rgb(rgb[0], rgb[1], rgb[2]);
    }

    /** Hue-ячейки (градусы) и серой ячейки (яркость) для проверок и тултипов. */
    public float hueAtCell(int index) {
        return hueCells.get(index).hue;
    }

    public float grayValueAtCell(int index) {
        return grayCells.get(index).value;
    }

    // ------------------------------------------------------------- взаимодействие

    private void updateHover(int x, int y) {
        int[] hit = hitTest(x, y);
        int k = hit == null ? -1 : hit[0];
        int i = hit == null ? -1 : hit[1];
        if (k != hoverKind || i != hoverIndex) {
            hoverKind = k;
            hoverIndex = i;
            repaint();
        }
    }

    private int[] hitTest(int x, int y) {
        ensureLayout();
        for (int i = 0; i < layout.colorCells.length; i++) {
            if (layout.colorCells[i].polygon.contains(x, y)) {
                return new int[]{KIND_COLOR, i};
            }
        }
        for (int i = 0; i < layout.hueCells.length; i++) {
            if (layout.hueCells[i].polygon.contains(x, y)) {
                return new int[]{KIND_HUE, i};
            }
        }
        for (int i = 0; i < layout.grayCells.length; i++) {
            if (layout.grayCells[i].polygon.contains(x, y)) {
                return new int[]{KIND_GRAY, i};
            }
        }
        return null;
    }

    private void emitCell(int kind, int index) {
        HsvColor picked;
        AppColor rgbColor;
        if (kind == KIND_COLOR) {
            ColorCell c = colorCells.get(index);
            HslColor hsl = new HslColor(hue, c.sat, c.light);
            picked = hsl.toHsv();
            int[] rgb = hsl.toRgb();
            rgbColor = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        } else if (kind == KIND_HUE) {
            picked = new HsvColor(hueCells.get(index).hue, sat, val);
            int[] rgb = picked.toRgb();
            rgbColor = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        } else {
            picked = new HsvColor(hue, 0f, grayCells.get(index).value);
            int[] rgb = picked.toRgb();
            rgbColor = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        }
        hue = normHue(picked.hue());
        sat = picked.saturation();
        val = picked.value();
        color = rgbColor;
        repaint();
        if (listener != null) {
            listener.colorChanged(rgbColor, picked);
        }
    }

    // ------------------------------------------------------------- отрисовка

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            g2.dispose();
            return;
        }
        ensureLayout();
        g2.setColor(UiTheme.alpha(UiTheme.fieldBg(), 190));
        g2.fill(PaintUtils.rr(1, 1, w - 2, h - 2, 14));
        g2.setColor(UiTheme.alpha(UiTheme.border(), 170));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(PaintUtils.rr(1.5, 1.5, w - 3, h - 3, 13));

        int selectedColor = sat > 0.015f ? nearestColorCell() : -1;
        int selectedGray = sat <= 0.015f ? nearestGrayCell() : -1;
        int selectedHue = nearestHueCell();

        for (int i = 0; i < layout.colorCells.length; i++) {
            ColorCell c = colorCells.get(i);
            int[] rgb = HslColor.hslToRgb(hue, c.sat, c.light);
            paintCell(g2, layout.colorCells[i], new Color(rgb[0], rgb[1], rgb[2]),
                    KIND_COLOR, i, selectedColor);
        }
        for (int i = 0; i < layout.hueCells.length; i++) {
            float hDeg = hueCells.get(i).hue;
            int[] rgb = HslColor.hslToRgb(hDeg, 1f, 0.5f);
            paintCell(g2, layout.hueCells[i], new Color(rgb[0], rgb[1], rgb[2]), KIND_HUE, i, selectedHue);
        }
        for (int i = 0; i < layout.grayCells.length; i++) {
            int v = Math.round(grayCells.get(i).value * 255f);
            paintCell(g2, layout.grayCells[i], new Color(v, v, v), KIND_GRAY, i, selectedGray);
        }
        paintPreview(g2);
        g2.dispose();
    }

    private void paintCell(Graphics2D g2, CellGeometry geom, Color fill, int kind, int index, int selectedIndex) {
        Path2D path = geom.polygon;
        g2.setColor(fill);
        g2.fill(path);
        g2.setColor(UiTheme.alpha(UiTheme.mix(fill, Color.BLACK, 0.45), 150));
        g2.setStroke(new BasicStroke(0.9f));
        g2.draw(path);
        if (hoverKind == kind && hoverIndex == index) {
            g2.setColor(UiTheme.alpha(Color.WHITE, 42));
            g2.fill(path);
            g2.setColor(UiTheme.alpha(UiTheme.ice(), 190));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(path);
        }
        if (selectedIndex == index) {
            g2.setColor(UiTheme.ice());
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(path);
        }
    }

    private void paintPreview(Graphics2D g2) {
        Path2D hex = hexPath(layout.previewX, layout.previewY, layout.previewRadius);
        g2.setColor(UiTheme.awt(color));
        g2.fill(hex);
        g2.setColor(UiTheme.alpha(Color.WHITE, 36));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(hexPath(layout.previewX, layout.previewY, layout.previewRadius * 0.68f));
        g2.setColor(UiTheme.ice());
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(hex);
    }

    private int nearestColorCell() {
        HslColor cur = HslColor.fromHsv(new HsvColor(hue, sat, val));
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < colorCells.size(); i++) {
            ColorCell c = colorCells.get(i);
            float ds = cur.saturation() - c.sat;
            float dl = cur.lightness() - c.light;
            float d = ds * ds + 1.4f * dl * dl;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private int nearestHueCell() {
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < hueCells.size(); i++) {
            float d = HslColor.hueDistance(hue, hueCells.get(i).hue);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private int nearestGrayCell() {
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < grayCells.size(); i++) {
            float d = Math.abs(val - grayCells.get(i).value);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    // ------------------------------------------------------------- геометрия

    private void ensureLayout() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            w = PREF_W;
            h = PREF_H;
        }
        if (layout == null || layoutW != w || layoutH != h) {
            layout = new Layout(w, h, colorCells.size(), hueCells.size(), grayCells.size());
            layoutW = w;
            layoutH = h;
        }
    }

    private static Path2D hexPath(float cx, float cy, float radius) {
        Path2D.Double p = new Path2D.Double();
        for (int k = 0; k < 6; k++) {
            double a = Math.toRadians(-90.0 + 60.0 * k);
            double x = cx + Math.cos(a) * radius;
            double y = cy + Math.sin(a) * radius;
            if (k == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.closePath();
        return p;
    }

    private static float normHue(float h) {
        float r = h % 360f;
        if (r < 0f) {
            r += 360f;
        }
        return r >= 360f ? 0f : r;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static final class ColorCell {
        final float sat;
        final float light;

        ColorCell(float sat, float light) {
            this.sat = sat;
            this.light = light;
        }
    }

    private static final class HueCell {
        final float hue;

        HueCell(float hue) {
            this.hue = hue;
        }
    }

    private static final class GrayCell {
        final float value;

        GrayCell(float value) {
            this.value = value;
        }
    }

    private static final class CellGeometry {
        final float cx;
        final float cy;
        final Path2D polygon;

        CellGeometry(float cx, float cy, Path2D polygon) {
            this.cx = cx;
            this.cy = cy;
            this.polygon = polygon;
        }
    }

    private static final class Layout {
        final CellGeometry[] colorCells;
        final CellGeometry[] hueCells;
        final CellGeometry[] grayCells;
        final float previewX;
        final float previewY;
        final float previewRadius;

        Layout(int w, int h, int colorCount, int hueCount, int grayCount) {
            float margin = 6f;
            float gap = 8f;
            float hueAreaW = Math.max(40f, w * 0.24f);
            float previewH = Math.max(22f, h * 0.18f);
            float hueGridH = h - 2f * margin - previewH - 4f;
            float hueS = Math.min(hueGridH / 12.5f, hueAreaW / (3.5f * SQRT3));
            if (hueS < 2f) {
                hueS = 2f;
            }
            float hueCellW = SQRT3 * hueS;
            float hueCenterX = w - margin - hueAreaW / 2f;
            float hueOriginX = hueCenterX - 0.25f * hueCellW;
            float hueTopY = margin + Math.max(0f, (hueGridH - 12.5f * hueS) / 2f);
            hueCells = new CellGeometry[hueCount];
            for (int i = 0; i < hueCount; i++) {
                int row = i / 3;
                int col = i % 3;
                float offset = col - 1 + (row % 2 == 0 ? 0f : 0.5f);
                float cx = hueOriginX + offset * hueCellW;
                float cy = hueTopY + hueS + row * 1.5f * hueS;
                hueCells[i] = new CellGeometry(cx, cy, hexPath(cx, cy, hueS * 0.88f));
            }
            previewRadius = Math.max(5f, previewH / 2f - 2f);
            previewX = hueCenterX;
            previewY = h - margin - previewH / 2f;

            float honeyAreaW = w - 2f * margin - gap - hueAreaW;
            float grayH = Math.max(16f, h * 0.11f);
            float honeyAreaH = h - 2f * margin - grayH - gap;
            float honeyS = Math.min(honeyAreaW / (9f * SQRT3), honeyAreaH / 14f);
            if (honeyS < 1f) {
                honeyS = 1f;
            }
            float honeyCellW = SQRT3 * honeyS;
            float honeyCenterX = margin + honeyAreaW / 2f;
            float honeyTop = margin + Math.max(0f, (honeyAreaH - 14f * honeyS) / 2f);
            colorCells = new CellGeometry[colorCount];
            int idx = 0;
            for (int r = 0; r < ROW_LENGTHS.length; r++) {
                int len = ROW_LENGTHS[r];
                for (int c = 0; c < len && idx < colorCount; c++) {
                    float cx = honeyCenterX + (c - (len - 1) / 2f) * honeyCellW;
                    float cy = honeyTop + honeyS + r * 1.5f * honeyS;
                    colorCells[idx++] = new CellGeometry(cx, cy, hexPath(cx, cy, honeyS * 0.88f));
                }
            }

            float grayS = grayH / 2f;
            float grayCellW = SQRT3 * grayS;
            float grayY = h - margin - grayH / 2f;
            grayCells = new CellGeometry[grayCount];
            for (int k = 0; k < grayCount; k++) {
                float cx = honeyCenterX + (k - (grayCount - 1) / 2f) * grayCellW;
                grayCells[k] = new CellGeometry(cx, grayY, hexPath(cx, grayY, grayS * 0.88f));
            }
        }
    }
}
