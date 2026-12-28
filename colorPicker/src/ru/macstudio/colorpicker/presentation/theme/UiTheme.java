package ru.macstudio.colorpicker.presentation.theme;

import ru.macstudio.colorpicker.domain.model.AppColor;

import com.formdev.flatlaf.FlatDarkLaf;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Тёмная тема проекта (фон #1A0924 / #07040D и акценты палитры) поверх FlatLaf Dark. */
public final class UiTheme {
    public static final Color BG_DEEP = new Color(0x07040D);
    public static final Color BG = new Color(0x1A0924);
    public static final Color SURFACE = new Color(0x1A0924);
    public static final Color SURFACE_RAISED = new Color(0x241030);
    public static final Color SURFACE_HOVER = new Color(0x2F1A40);
    public static final Color FIELD_BG = new Color(0x120819);
    public static final Color BORDER = new Color(0x3E2E4E);
    public static final Color BORDER_LIGHT = new Color(0x4E3C62);
    public static final Color TEXT = new Color(0xEBFAFF);
    public static final Color TEXT_SOFT = new Color(0xB9C7D9);
    public static final Color TEXT_MUTED = new Color(0x8E7AA6);

    public static final Color PINK = new Color(0xF8268E);
    public static final Color CORAL = new Color(0xFF7E4A);
    public static final Color CYAN = new Color(0x6EEEFF);
    public static final Color ICE = new Color(0x8CE6FF);
    public static final Color PURPLE = new Color(0x9628D2);
    public static final Color PURPLE_DARK = new Color(0x782878);
    public static final Color GRAPHITE = new Color(0x4E3C62);

    private static final String UI_FAMILY = pickFamily("Segoe UI", "Helvetica Neue", "Tahoma", "Dialog");
    private static final String MONO_FAMILY = pickFamily("Consolas", "JetBrains Mono", "Menlo", "Courier New", "Monospaced");
    private static final String GLYPH_FAMILY = pickFamily("Segoe UI Symbol", "Cambria Math", "Apple Symbols", "Segoe UI", "Dialog");

    private UiTheme() {
    }

    public static void setup() {
        FlatDarkLaf.setup();
        JFrame.setDefaultLookAndFeelDecorated(true);
        JDialog.setDefaultLookAndFeelDecorated(true);
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ScrollBar.track", new ColorUIResource(BG_DEEP));
        UIManager.put("ScrollBar.thumb", new ColorUIResource(BORDER_LIGHT));
        UIManager.put("ScrollBar.hoverThumb", new ColorUIResource(PURPLE_DARK));
        UIManager.put("ScrollBar.pressedThumb", new ColorUIResource(PURPLE));
        UIManager.put("Panel.background", new ColorUIResource(BG));
        UIManager.put("Viewport.background", new ColorUIResource(SURFACE));
        UIManager.put("ScrollPane.background", new ColorUIResource(SURFACE));
        UIManager.put("Label.foreground", new ColorUIResource(TEXT));
        UIManager.put("Label.disabledForeground", new ColorUIResource(TEXT_MUTED));
        UIManager.put("TextField.background", new ColorUIResource(FIELD_BG));
        UIManager.put("TextField.foreground", new ColorUIResource(TEXT));
        UIManager.put("TextField.caretForeground", new ColorUIResource(ICE));
        UIManager.put("TextField.selectionBackground", new ColorUIResource(PURPLE_DARK));
        UIManager.put("TextField.selectionForeground", new ColorUIResource(TEXT));
        UIManager.put("TextField.borderColor", new ColorUIResource(BORDER_LIGHT));
        UIManager.put("TextField.focusedBorderColor", new ColorUIResource(PINK));
        UIManager.put("Component.focusColor", new ColorUIResource(PINK));
        UIManager.put("Component.focusedBorderColor", new ColorUIResource(PINK));
        UIManager.put("Button.background", new ColorUIResource(SURFACE_RAISED));
        UIManager.put("Button.foreground", new ColorUIResource(TEXT));
        UIManager.put("Button.hoverBackground", new ColorUIResource(SURFACE_HOVER));
        UIManager.put("Button.pressedBackground", new ColorUIResource(PURPLE_DARK));
        UIManager.put("Button.disabledText", new ColorUIResource(TEXT_MUTED));
        UIManager.put("Button.focusedBorderColor", new ColorUIResource(PINK));
        UIManager.put("ToolTip.background", new ColorUIResource(FIELD_BG));
        UIManager.put("ToolTip.foreground", new ColorUIResource(TEXT));
        UIManager.put("ToolTip.borderColor", new ColorUIResource(BORDER_LIGHT));
        UIManager.put("ToolTip.font", font(Font.PLAIN, 12));
        UIManager.put("OptionPane.background", new ColorUIResource(SURFACE));
        UIManager.put("OptionPane.messageForeground", new ColorUIResource(TEXT));
        UIManager.put("OptionPane.buttonFont", font(Font.PLAIN, 13));
        UIManager.put("OptionPane.messageFont", font(Font.PLAIN, 13));
        UIManager.put("Separator.foreground", new ColorUIResource(BORDER));
    }

    public static Font font(int style, int size) {
        return new Font(UI_FAMILY, style, size);
    }

    public static Font mono(int style, int size) {
        return new Font(MONO_FAMILY, style, size);
    }

    /** Шрифт математических глифов ролей (∞, ∯, ∇², ∂, ↓) с доступным запасным семейством. */
    public static Font glyphFont(int style, int size) {
        return new Font(GLYPH_FAMILY, style, size);
    }

    private static String pickFamily(String... candidates) {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String c : candidates) {
            if (available.contains(c)) {
                return c;
            }
        }
        return "SansSerif";
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    public static Color awt(AppColor c) {
        return new Color(c.r, c.g, c.b);
    }

    public static Color mix(Color a, Color b, double t) {
        double tt = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * tt),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * tt),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * tt));
    }

    public static Color brighten(Color c, double f) {
        return new Color(
                Math.min(255, (int) Math.round(c.getRed() + (255 - c.getRed()) * f)),
                Math.min(255, (int) Math.round(c.getGreen() + (255 - c.getGreen()) * f)),
                Math.min(255, (int) Math.round(c.getBlue() + (255 - c.getBlue()) * f)));
    }

    public static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }
}
