package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

/**
 * Пикер цвета в стиле Adobe Photoshop: компактный 2D SV-канвас и вертикальная полоса оттенка Hue.
 * Минимальный размер равен исходному компактному 230×166; по горизонтали SV-канвас растягивается
 * вместе с карточкой, по вертикали высота постоянна (166 / SV 150).
 */
public final class ColorPickerPanel extends JPanel implements ColorPicker {
    /** Исходный/минимальный компактный размер: SV 200×150 + зазор 8 + Hue 22×150 + поля 8 сверху/снизу. */
    public static final int PREFIX_W = 230;
    public static final int PREFIX_H = 166;
    public static final int SV_PREF_W = 200;
    public static final int SV_PREF_H = 150;
    public static final int HUE_PREF_W = 22;
    public static final int MIN_W = PREFIX_W;
    public static final int MIN_H = PREFIX_H;

    private final SvCanvas canvas = new SvCanvas();
    private final HueBar hueBar = new HueBar();
    private float hue;
    private float sat;
    private float val;
    private AppColor color;
    private Listener onChange;

    public ColorPickerPanel(AppColor initial) {
        super(new BorderLayout(8, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        add(canvas, BorderLayout.CENTER);
        add(hueBar, BorderLayout.EAST);
        canvas.setParentPanel(this);
        hueBar.setParentPanel(this);
        setPreferredSize(new Dimension(PREFIX_W, PREFIX_H));
        setMinimumSize(new Dimension(MIN_W, MIN_H));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, PREFIX_H));
        setColor(initial);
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
        int[] rgb = hsv.toRgb();
        setHsv(hsv, AppColor.rgb(rgb[0], rgb[1], rgb[2]));
    }

    @Override
    public void setOnColorChanged(Listener listener) {
        this.onChange = listener;
    }

    @Override
    public AppColor selectedColor() {
        return color;
    }

    @Override
    public HsvColor selectedHsv() {
        return new HsvColor(hue, sat, val);
    }

    public AppColor getColor() {
        return color;
    }

    public float getHueDegrees() {
        return hue;
    }

    public float getSaturationPercent() {
        return sat * 100f;
    }

    public float getValuePercent() {
        return val * 100f;
    }

    /** Внешняя синхронизация: серые/чёрные цвета не сбрасывают выбранный оттенок. */
    public void setColor(AppColor c) {
        if (c == null) {
            return;
        }
        boolean same = color != null && color.sameRgb(c);
        color = c;
        if (!same) {
            float[] hsv = HsvColor.rgbToHsv(c.r, c.g, c.b);
            sat = hsv[1];
            val = hsv[2];
            if (sat > 1e-5f && val > 1e-5f) {
                hue = hsv[0];
            }
        }
        canvas.repaint();
        hueBar.repaint();
    }

    /** Отрисовка состояния из view-model: точные HSV и основной цвет без пересчёта оттенка. */
    public void setHsv(HsvColor hsv, AppColor c) {
        if (hsv == null) {
            return;
        }
        hue = clamp(hsv.hue(), 0f, 360f);
        sat = clamp(hsv.saturation() * 100f, 0f, 100f) / 100f;
        val = clamp(hsv.value() * 100f, 0f, 100f) / 100f;
        if (c != null) {
            color = c;
        }
        canvas.repaint();
        hueBar.repaint();
    }

    /** Устанавливает HSV из полей H/S/V без вызова слушателя; возвращает полученный цвет. */
    public AppColor setHsvFromUi(float hDeg, float sPct, float vPct) {
        hue = clamp(hDeg, 0f, 360f);
        sat = clamp(sPct, 0f, 100f) / 100f;
        val = clamp(vPct, 0f, 100f) / 100f;
        int[] rgb = HsvColor.hsvToRgb(hue, sat, val);
        color = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        canvas.repaint();
        hueBar.repaint();
        return color;
    }

    private void setSvFromMouse(int x, int y) {
        int w = canvas.getWidth();
        int h = canvas.getHeight();
        int pad = SvCanvas.PAD;
        int cw = Math.max(1, w - 2 * pad);
        int ch = Math.max(1, h - 2 * pad);
        float s = clamp((x - pad) / (float) cw, 0f, 1f);
        float v = 1f - clamp((y - pad) / (float) ch, 0f, 1f);
        if (Math.abs(s - sat) < 1e-6f && Math.abs(v - val) < 1e-6f) {
            return;
        }
        sat = s;
        val = v;
        emitFromHsv();
    }

    private void setHueFromMouse(int y) {
        int h = hueBar.getHeight();
        int pad = HueBar.PAD;
        int th = Math.max(1, h - 2 * pad);
        float t = clamp((y - pad) / (float) th, 0f, 1f);
        float nh = t * 360f;
        if (Math.abs(nh - hue) < 1e-4f) {
            return;
        }
        hue = nh;
        emitFromHsv();
    }

    private void emitFromHsv() {
        int[] rgb = HsvColor.hsvToRgb(hue, sat, val);
        color = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        canvas.repaint();
        hueBar.repaint();
        if (onChange != null) {
            onChange.colorChanged(color, new HsvColor(hue, sat, val));
        }
    }

    void nudgeSat(float delta) {
        sat = clamp(sat + delta, 0f, 1f);
        emitFromHsv();
    }

    void nudgeVal(float delta) {
        val = clamp(val + delta, 0f, 1f);
        emitFromHsv();
    }

    void nudgeHue(float delta) {
        hue = clamp(hue + delta, 0f, 360f);
        emitFromHsv();
    }

    void setHueDirect(float value) {
        hue = clamp(value, 0f, 360f);
        emitFromHsv();
    }

    static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }

    private static final class SvCanvas extends JComponent {
        static final int PAD = 10;
        private ColorPickerPanel owner;
        private boolean hover;

        SvCanvas() {
            setPreferredSize(new Dimension(SV_PREF_W, SV_PREF_H));
            setMinimumSize(new Dimension(SV_PREF_W, SV_PREF_H));
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
            setToolTipText("Насыщенность S (по горизонтали) × яркость V (по вертикали)");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        owner.setSvFromMouse(e.getX(), e.getY());
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    owner.setSvFromMouse(e.getX(), e.getY());
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
            key(KeyEvent.VK_LEFT, () -> owner.nudgeSat(-0.02f));
            key(KeyEvent.VK_RIGHT, () -> owner.nudgeSat(0.02f));
            key(KeyEvent.VK_UP, () -> owner.nudgeVal(0.02f));
            key(KeyEvent.VK_DOWN, () -> owner.nudgeVal(-0.02f));
        }

        void setParentPanel(ColorPickerPanel p) {
            this.owner = p;
        }

        private void key(int code, Runnable action) {
            String id = "sv-" + code;
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(code, 0), id);
            getActionMap().put(id, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    action.run();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            int cw = Math.max(1, w - 2 * PAD);
            int ch = Math.max(1, h - 2 * PAD);
            Shape shape = PaintUtils.rr(PAD, PAD, cw, ch, 10);
            int[] pureRgb = HsvColor.hsvToRgb(owner.hue, 1f, 1f);
            Color pure = new Color(pureRgb[0], pureRgb[1], pureRgb[2]);

            Graphics2D clip = (Graphics2D) g2.create();
            clip.clip(shape);
            clip.setPaint(new GradientPaint(PAD, 0, Color.WHITE, PAD + cw, 0, pure));
            clip.fillRect(PAD, PAD, cw, ch);
            clip.setPaint(new GradientPaint(0, PAD, UiTheme.alpha(Color.BLACK, 0), 0, PAD + ch, Color.BLACK));
            clip.fillRect(PAD, PAD, cw, ch);
            clip.dispose();

            g2.setColor(UiTheme.alpha(Color.BLACK, 110));
            g2.setStroke(new BasicStroke(1.6f));
            g2.draw(PaintUtils.rr(PAD - 0.5, PAD - 0.5, cw + 1, ch + 1, 10.5));
            g2.setColor(UiTheme.alpha(Color.WHITE, hover || isFocusOwner() ? 90 : 45));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(PaintUtils.rr(PAD + 0.5, PAD + 0.5, cw - 1, ch - 1, 9.5));

            double mx = PAD + owner.sat * cw;
            double my = PAD + (1f - owner.val) * ch;
            double r = 7.5;
            g2.setColor(UiTheme.alpha(Color.BLACK, 150));
            g2.setStroke(new BasicStroke(3.6f));
            g2.draw(new Ellipse2D.Double(mx - r - 1.5, my - r - 1.5, 2 * r + 3, 2 * r + 3));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2.2f));
            g2.draw(new Ellipse2D.Double(mx - r, my - r, 2 * r, 2 * r));
            g2.setColor(UiTheme.alpha(Color.BLACK, 190));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new Ellipse2D.Double(mx - 2.5, my - 2.5, 5, 5));

            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ice(), 210));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(PaintUtils.rr(2.5, 2.5, w - 5, h - 5, 12));
            }
            g2.dispose();
        }
    }

    private static final class HueBar extends JComponent {
        static final int PAD = 4;
        private static final float[] FRACTIONS = {0f, 1f / 6f, 2f / 6f, 3f / 6f, 4f / 6f, 5f / 6f, 1f};
        private static final Color[] COLORS = {
                new Color(0xFF0000), new Color(0xFFFF00), new Color(0x00FF00), new Color(0x00FFFF),
                new Color(0x0000FF), new Color(0xFF00FF), new Color(0xFF0000)
        };
        private ColorPickerPanel owner;
        private boolean hover;

        HueBar() {
            setPreferredSize(new Dimension(HUE_PREF_W, SV_PREF_H));
            setMinimumSize(new Dimension(HUE_PREF_W, SV_PREF_H));
            setMaximumSize(new Dimension(HUE_PREF_W, SV_PREF_H));
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Оттенок Hue H: 0–360° (красный → жёлтый → зелёный → циан → синий → маджента → красный)");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        owner.setHueFromMouse(e.getY());
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    owner.setHueFromMouse(e.getY());
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
            key(KeyEvent.VK_UP, () -> owner.nudgeHue(-1f));
            key(KeyEvent.VK_DOWN, () -> owner.nudgeHue(1f));
            key(KeyEvent.VK_PAGE_UP, () -> owner.nudgeHue(-15f));
            key(KeyEvent.VK_PAGE_DOWN, () -> owner.nudgeHue(15f));
            key(KeyEvent.VK_HOME, () -> owner.setHueDirect(0f));
            key(KeyEvent.VK_END, () -> owner.setHueDirect(360f));
        }

        void setParentPanel(ColorPickerPanel p) {
            this.owner = p;
        }

        private void key(int code, Runnable action) {
            String id = "hue-" + code;
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(code, 0), id);
            getActionMap().put(id, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    action.run();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            int tw = Math.max(4, w - 2 * PAD);
            int th = Math.max(1, h - 2 * PAD);
            Shape track = PaintUtils.rr(PAD, PAD, tw, th, tw);
            g2.setPaint(new LinearGradientPaint(new Point2D.Float(0, PAD), new Point2D.Float(0, PAD + th),
                    FRACTIONS, COLORS));
            g2.fill(track);
            g2.setColor(UiTheme.alpha(Color.WHITE, hover || isFocusOwner() ? 110 : 55));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(PaintUtils.rr(PAD + 0.5, PAD + 0.5, tw - 1, th - 1, Math.max(1, tw - 1)));
            g2.setColor(UiTheme.border());
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(PaintUtils.rr(PAD - 0.6, PAD - 0.6, tw + 1.2, th + 1.2, tw + 0.6));

            double ky = PAD + owner.hue / 360.0 * th;
            Shape indicator = PaintUtils.rr(2, ky - 4, w - 4, 8, 8);
            g2.setColor(UiTheme.alpha(Color.BLACK, 130));
            g2.setStroke(new BasicStroke(2.6f));
            g2.draw(indicator);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.6f));
            g2.draw(indicator);

            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ice(), 210));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(PaintUtils.rr(1, 1, w - 2, h - 2, 9));
            }
            g2.dispose();
        }
    }
}
