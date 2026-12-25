package ru.macstudio.colorpicker;

import javax.swing.AbstractAction;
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
import java.util.function.Consumer;

/** Пикер цвета в стиле Adobe Photoshop: 2D SV-канвас и вертикальная полоса оттенка Hue. */
public final class ColorPickerPanel extends JPanel {
    private final SvCanvas canvas = new SvCanvas();
    private final HueBar hueBar = new HueBar();
    private float hue;
    private float sat;
    private float val;
    private AppColor color;
    private Consumer<AppColor> onChange;

    public ColorPickerPanel(AppColor initial) {
        super(new BorderLayout(8, 0));
        setOpaque(false);
        add(canvas, BorderLayout.CENTER);
        add(hueBar, BorderLayout.EAST);
        canvas.setParentPanel(this);
        hueBar.setParentPanel(this);
        setPreferredSize(new Dimension(380, 190));
        setMinimumSize(new Dimension(260, 150));
        setColor(initial);
    }

    public void setOnColorChanged(Consumer<AppColor> listener) {
        this.onChange = listener;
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
            float[] hsv = rgbToHsv(c.r, c.g, c.b);
            sat = hsv[1];
            val = hsv[2];
            if (sat > 1e-5f && val > 1e-5f) {
                hue = hsv[0];
            }
        }
        canvas.repaint();
        hueBar.repaint();
    }

    /** Устанавливает HSV из полей H/S/V без вызова слушателя; возвращает полученный цвет. */
    public AppColor setHsvFromUi(float hDeg, float sPct, float vPct) {
        hue = clamp(hDeg, 0f, 360f);
        sat = clamp(sPct, 0f, 100f) / 100f;
        val = clamp(vPct, 0f, 100f) / 100f;
        int[] rgb = hsvToRgb(hue, sat, val);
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
        int[] rgb = hsvToRgb(hue, sat, val);
        color = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
        canvas.repaint();
        hueBar.repaint();
        if (onChange != null) {
            onChange.accept(color);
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

    /** RGB 0..255 -> HSV: [hue 0..360, sat 0..1, val 0..1]. */
    public static float[] rgbToHsv(int r, int g, int b) {
        float rf = AppColor.clamp(r) / 255f;
        float gf = AppColor.clamp(g) / 255f;
        float bf = AppColor.clamp(b) / 255f;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float d = max - min;
        float h = 0f;
        if (d > 1e-7f) {
            if (max == rf) {
                h = 60f * (((gf - bf) / d) % 6f);
            } else if (max == gf) {
                h = 60f * ((bf - rf) / d + 2f);
            } else {
                h = 60f * ((rf - gf) / d + 4f);
            }
            if (h < 0f) {
                h += 360f;
            }
        }
        float s = max <= 1e-7f ? 0f : d / max;
        return new float[]{h, s, max};
    }

    /** HSV (hue 0..360, sat/val 0..1) -> RGB 0..255. */
    public static int[] hsvToRgb(float h, float s, float v) {
        float hh = ((h % 360f) + 360f) % 360f;
        float ss = clamp(s, 0f, 1f);
        float vv = clamp(v, 0f, 1f);
        float c = vv * ss;
        float x = c * (1f - Math.abs((hh / 60f) % 2f - 1f));
        float m = vv - c;
        float r1;
        float g1;
        float b1;
        if (hh < 60f) {
            r1 = c;
            g1 = x;
            b1 = 0f;
        } else if (hh < 120f) {
            r1 = x;
            g1 = c;
            b1 = 0f;
        } else if (hh < 180f) {
            r1 = 0f;
            g1 = c;
            b1 = x;
        } else if (hh < 240f) {
            r1 = 0f;
            g1 = x;
            b1 = c;
        } else if (hh < 300f) {
            r1 = x;
            g1 = 0f;
            b1 = c;
        } else {
            r1 = c;
            g1 = 0f;
            b1 = x;
        }
        return new int[]{
                AppColor.clamp(Math.round((r1 + m) * 255f)),
                AppColor.clamp(Math.round((g1 + m) * 255f)),
                AppColor.clamp(Math.round((b1 + m) * 255f))
        };
    }

    private static final class SvCanvas extends JComponent {
        static final int PAD = 10;
        private ColorPickerPanel owner;
        private boolean hover;

        SvCanvas() {
            setPreferredSize(new Dimension(340, 190));
            setMinimumSize(new Dimension(220, 150));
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
            Shape shape = UiComponents.rr(PAD, PAD, cw, ch, 10);
            int[] pureRgb = hsvToRgb(owner.hue, 1f, 1f);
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
            g2.draw(UiComponents.rr(PAD - 0.5, PAD - 0.5, cw + 1, ch + 1, 10.5));
            g2.setColor(UiTheme.alpha(Color.WHITE, hover || isFocusOwner() ? 90 : 45));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(UiComponents.rr(PAD + 0.5, PAD + 0.5, cw - 1, ch - 1, 9.5));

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
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 210));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(UiComponents.rr(2.5, 2.5, w - 5, h - 5, 12));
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
            setPreferredSize(new Dimension(26, 190));
            setMinimumSize(new Dimension(24, 150));
            setMaximumSize(new Dimension(26, Integer.MAX_VALUE));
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
            Shape track = UiComponents.rr(PAD, PAD, tw, th, tw);
            g2.setPaint(new LinearGradientPaint(new Point2D.Float(0, PAD), new Point2D.Float(0, PAD + th),
                    FRACTIONS, COLORS));
            g2.fill(track);
            g2.setColor(UiTheme.alpha(Color.WHITE, hover || isFocusOwner() ? 110 : 55));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(UiComponents.rr(PAD + 0.5, PAD + 0.5, tw - 1, th - 1, Math.max(1, tw - 1)));
            g2.setColor(UiTheme.BORDER);
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(UiComponents.rr(PAD - 0.6, PAD - 0.6, tw + 1.2, th + 1.2, tw + 0.6));

            double ky = PAD + owner.hue / 360.0 * th;
            Shape indicator = UiComponents.rr(2, ky - 4, w - 4, 8, 8);
            g2.setColor(UiTheme.alpha(Color.BLACK, 130));
            g2.setStroke(new BasicStroke(2.6f));
            g2.draw(indicator);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.6f));
            g2.draw(indicator);

            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 210));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(UiComponents.rr(1, 1, w - 2, h - 2, 9));
            }
            g2.dispose();
        }
    }
}
