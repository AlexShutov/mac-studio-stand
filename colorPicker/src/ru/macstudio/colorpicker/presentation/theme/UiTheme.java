package ru.macstudio.colorpicker.presentation.theme;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatPropertiesLaf;

import ru.macstudio.colorpicker.domain.exception.ThemeException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.ThemeModel;

/**
 * Фасад UI-токенов темы: геттеры читают разрешённые цвета из UIManager
 * ({@code MacStudio.<name>Color}) с неизменяемым Wildberries-fallback. Не хранит mutable static.
 */
public final class UiTheme {
    private static final Color WB_BG_DEEP = new Color(0x0F0618);
    private static final Color WB_BG = new Color(0x1B0B2C);
    private static final Color WB_SURFACE = new Color(0x1B0B2C);
    private static final Color WB_SURFACE_RAISED = new Color(0x29123E);
    private static final Color WB_SURFACE_HOVER = new Color(0x371850);
    private static final Color WB_FIELD_BG = new Color(0x140924);
    private static final Color WB_BORDER = new Color(0x4C2B69);
    private static final Color WB_BORDER_LIGHT = new Color(0x6A3D8F);
    private static final Color WB_TEXT = new Color(0xF6F6F9);
    private static final Color WB_TEXT_SOFT = new Color(0xD7CAE8);
    private static final Color WB_TEXT_MUTED = new Color(0xA98EC4);
    private static final Color WB_PINK = new Color(0xE313BF);
    private static final Color WB_CORAL = new Color(0xEC238D);
    private static final Color WB_CYAN = new Color(0xC77DFF);
    private static final Color WB_ICE = new Color(0xE9DDFF);
    private static final Color WB_PURPLE = new Color(0xA73AFD);
    private static final Color WB_PURPLE_DARK = new Color(0x481173);
    private static final Color WB_GRAPHITE = new Color(0x5A3A75);
    private static final Color WB_CHANNEL_RED = new Color(0xFF4D8D);
    private static final Color WB_CHANNEL_GREEN = new Color(0x3ED598);
    private static final Color WB_CHANNEL_BLUE = new Color(0x8E6BFF);
    private static final Color WB_LAVENDER = new Color(0xC77DFF);
    private static final Color WB_CARD_TOP = new Color(0x33194F);
    private static final Color WB_SLOT_NEUTRAL = new Color(0xB8A5CF);
    private static final Color WB_ON_COLOR_DARK = new Color(0x242424);
    private static final Color WB_ON_COLOR_LIGHT = new Color(0xF6F6F9);
    private static final Color WB_ON_ACCENT = new Color(0xFFFFFF);

    private static final List<String> STANDARD_KEYS = List.of(
            "Panel.background", "Viewport.background", "ScrollPane.background",
            "Label.foreground", "Label.disabledForeground",
            "TextField.background", "TextField.foreground", "TextField.caretForeground",
            "TextField.selectionBackground", "TextField.selectionForeground",
            "TextField.borderColor", "TextField.focusedBorderColor",
            "Component.focusColor", "Component.focusedBorderColor",
            "Button.background", "Button.foreground", "Button.hoverBackground",
            "Button.pressedBackground", "Button.disabledText", "Button.focusedBorderColor",
            "ScrollBar.track", "ScrollBar.thumb", "ScrollBar.hoverThumb", "ScrollBar.pressedThumb",
            "ToolTip.background", "ToolTip.foreground", "ToolTip.borderColor",
            "OptionPane.background", "OptionPane.messageForeground", "Separator.foreground");

    private static final List<String> COLOR_TOKENS = List.of(
            "bgDeep", "bg", "surface", "surfaceRaised", "surfaceHover", "fieldBg", "border", "borderLight",
            "text", "textSoft", "textMuted", "pink", "coral", "cyan", "ice", "purple", "purpleDark",
            "graphite", "channelRed", "channelGreen", "channelBlue", "lavender", "cardTop", "slotNeutral",
            "onColorDark", "onColorLight", "onAccent");

    private static final Pattern VARIABLE_REF = Pattern.compile("@([A-Za-z0-9_-]+)");

    /**
     * Семейства шрифтов определяются лениво после FlatLaf.setup(): обращение к
     * GraphicsEnvironment до установки LAF оставляет FlatLaf-окно без отрисовки на Windows.
     */
    private static final class Families {
        static final String UI_FAMILY = pickFamily("Segoe UI", "Helvetica Neue", "Tahoma", "Dialog");
        static final String MONO_FAMILY = pickFamily("Consolas", "JetBrains Mono", "Menlo", "Courier New", "Monospaced");
        static final String GLYPH_FAMILY = pickFamily("Segoe UI Symbol", "Cambria Math", "Apple Symbols", "Segoe UI", "Dialog");
    }

    private UiTheme() {
    }

    private static Color token(String name, Color fallback) {
        Color value = UIManager.getColor("MacStudio." + name + "Color");
        return value == null ? fallback : value;
    }

    public static Color bgDeep() { return token("bgDeep", WB_BG_DEEP); }
    public static Color bg() { return token("bg", WB_BG); }
    public static Color surface() { return token("surface", WB_SURFACE); }
    public static Color surfaceRaised() { return token("surfaceRaised", WB_SURFACE_RAISED); }
    public static Color surfaceHover() { return token("surfaceHover", WB_SURFACE_HOVER); }
    public static Color fieldBg() { return token("fieldBg", WB_FIELD_BG); }
    public static Color border() { return token("border", WB_BORDER); }
    public static Color borderLight() { return token("borderLight", WB_BORDER_LIGHT); }
    public static Color text() { return token("text", WB_TEXT); }
    public static Color textSoft() { return token("textSoft", WB_TEXT_SOFT); }
    public static Color textMuted() { return token("textMuted", WB_TEXT_MUTED); }
    public static Color pink() { return token("pink", WB_PINK); }
    public static Color coral() { return token("coral", WB_CORAL); }
    public static Color cyan() { return token("cyan", WB_CYAN); }
    public static Color ice() { return token("ice", WB_ICE); }
    public static Color purple() { return token("purple", WB_PURPLE); }
    public static Color purpleDark() { return token("purpleDark", WB_PURPLE_DARK); }
    public static Color graphite() { return token("graphite", WB_GRAPHITE); }
    public static Color channelRed() { return token("channelRed", WB_CHANNEL_RED); }
    public static Color channelGreen() { return token("channelGreen", WB_CHANNEL_GREEN); }
    public static Color channelBlue() { return token("channelBlue", WB_CHANNEL_BLUE); }
    public static Color lavender() { return token("lavender", WB_LAVENDER); }
    public static Color cardTop() { return token("cardTop", WB_CARD_TOP); }
    public static Color slotNeutral() { return token("slotNeutral", WB_SLOT_NEUTRAL); }
    public static Color onColorDark() { return token("onColorDark", WB_ON_COLOR_DARK); }
    public static Color onColorLight() { return token("onColorLight", WB_ON_COLOR_LIGHT); }
    public static Color onAccent() { return token("onAccent", WB_ON_ACCENT); }

    /** HEX-строка цвета в формате #RRGGBB (для HTML-подписей и тултипов). */
    public static String hex(Color color) {
        Color c = color == null ? WB_PINK : color;
        return String.format(Locale.ROOT, "#%06X", c.getRGB() & 0xFFFFFF);
    }

    /** HEX текущего акцентного цвета бренда (pink). */
    public static String hex() {
        return hex(pink());
    }

    /** Необязательный ресурс иконки темы из UIManager или null. */
    public static String iconResource() {
        Object value = UIManager.get("MacStudio.iconResource");
        if (value instanceof String s && !s.isBlank()) {
            return s.trim();
        }
        return null;
    }

    /**
     * Применение темы: FlatPropertiesLaf получает только UI-часть (@baseTheme, переменные,
     * стандартные ключи и MacStudio.*Color); render-токены и iconResource в него не передаются.
     */
    public static void apply(ThemeModel model) {
        if (model == null) {
            throw new ThemeException("Тема не задана");
        }
        Map<String, String> properties = model.properties();
        for (String token : COLOR_TOKENS) {
            String key = "MacStudio." + token + "Color";
            String value = properties.get(key);
            if (value == null || value.trim().isEmpty()) {
                throw new ThemeException("Тема " + model.id() + ": отсутствует ключ " + key);
            }
            validateColorValue(model, properties, key, value);
        }
        for (String key : STANDARD_KEYS) {
            String value = properties.get(key);
            if (value != null) {
                validateColorValue(model, properties, key, value);
            }
        }
        Properties uiProps = new Properties();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.startsWith("MacStudio.render.") || "MacStudio.iconResource".equals(key)) {
                continue;
            }
            uiProps.setProperty(key, entry.getValue());
        }
        // Пользовательские ключи аварийного fallback в UIManager перекрыли бы defaults FlatPropertiesLaf.
        javax.swing.UIDefaults defaults = UIManager.getDefaults();
        for (String key : STANDARD_KEYS) {
            defaults.remove(key);
        }
        for (String token : COLOR_TOKENS) {
            defaults.remove("MacStudio." + token + "Color");
        }
        try {
            FlatPropertiesLaf laf = new FlatPropertiesLaf(model.displayName(), uiProps);
            FlatLaf.setup(laf);
        } catch (RuntimeException ex) {
            throw new ThemeException("Не удалось применить тему " + model.id() + ": " + ex.getMessage(), ex);
        }
        applyGeometryAndFonts();
        String icon = properties.get("MacStudio.iconResource");
        UIManager.put("MacStudio.iconResource", icon == null || icon.isBlank() ? null : icon.trim());
        for (String token : COLOR_TOKENS) {
            String key = "MacStudio." + token + "Color";
            if (UIManager.getColor(key) == null) {
                throw new ThemeException("Тема " + model.id() + ": цвет токена не разрешён: " + key);
            }
        }
    }

    /** Проверка цвета до FlatLaf.setup: переменные @name раскрываются, невалидный токен не пишет лог FlatLaf. */
    private static void validateColorValue(ThemeModel model, Map<String, String> properties, String key, String raw) {
        String resolved = resolveVariables(model.id(), raw.trim(), properties, new HashSet<>());
        if (resolved.isEmpty()) {
            throw new ThemeException("Тема " + model.id() + ": пустой цвет токена " + key);
        }
        try {
            FlatLaf.parseDefaultsValue(key, resolved, Color.class);
        } catch (IllegalArgumentException ex) {
            throw new ThemeException("Тема " + model.id() + ": цвет токена не разрешён: " + key, ex);
        }
    }

    private static String resolveVariables(String themeId, String value, Map<String, String> properties, Set<String> visiting) {
        Matcher matcher = VARIABLE_REF.matcher(value);
        if (!matcher.find()) {
            return value;
        }
        StringBuilder out = new StringBuilder();
        int last = 0;
        do {
            String name = matcher.group(1);
            String variable = properties.get("@" + name);
            if (variable == null || variable.isBlank()) {
                throw new ThemeException("Тема " + themeId + ": переменная @" + name + " не задана");
            }
            if (!visiting.add(name)) {
                throw new ThemeException("Тема " + themeId + ": циклическая переменная @" + name);
            }
            String resolvedVariable = resolveVariables(themeId, variable.trim(), properties, visiting);
            visiting.remove(name);
            out.append(value, last, matcher.start()).append(resolvedVariable);
            last = matcher.end();
        } while (matcher.find());
        out.append(value, last, value.length());
        return out.toString();
    }

    /** Аварийный fallback без ассетов тем: FlatDarkLaf + Wildberries-токены и стандартные ключи. */
    public static void applyFallback() {
        FlatDarkLaf.setup();
        applyGeometryAndFonts();
        UIManager.put("MacStudio.iconResource", null);
        put("Panel.background", WB_BG);
        put("Viewport.background", WB_SURFACE);
        put("ScrollPane.background", WB_SURFACE);
        put("Label.foreground", WB_TEXT);
        put("Label.disabledForeground", WB_TEXT_MUTED);
        put("TextField.background", WB_FIELD_BG);
        put("TextField.foreground", WB_TEXT);
        put("TextField.caretForeground", WB_ICE);
        put("TextField.selectionBackground", WB_PURPLE_DARK);
        put("TextField.selectionForeground", WB_TEXT);
        put("TextField.borderColor", WB_BORDER_LIGHT);
        put("TextField.focusedBorderColor", WB_PINK);
        put("Component.focusColor", WB_PINK);
        put("Component.focusedBorderColor", WB_PINK);
        put("Button.background", WB_SURFACE_RAISED);
        put("Button.foreground", WB_TEXT);
        put("Button.hoverBackground", WB_SURFACE_HOVER);
        put("Button.pressedBackground", WB_PURPLE_DARK);
        put("Button.disabledText", WB_TEXT_MUTED);
        put("Button.focusedBorderColor", WB_PINK);
        put("ScrollBar.track", WB_BG_DEEP);
        put("ScrollBar.thumb", WB_BORDER_LIGHT);
        put("ScrollBar.hoverThumb", WB_PURPLE_DARK);
        put("ScrollBar.pressedThumb", WB_PURPLE);
        put("ToolTip.background", WB_FIELD_BG);
        put("ToolTip.foreground", WB_TEXT);
        put("ToolTip.borderColor", WB_BORDER_LIGHT);
        put("OptionPane.background", WB_SURFACE);
        put("OptionPane.messageForeground", WB_TEXT);
        put("Separator.foreground", WB_BORDER);
        put("MacStudio.bgDeepColor", WB_BG_DEEP);
        put("MacStudio.bgColor", WB_BG);
        put("MacStudio.surfaceColor", WB_SURFACE);
        put("MacStudio.surfaceRaisedColor", WB_SURFACE_RAISED);
        put("MacStudio.surfaceHoverColor", WB_SURFACE_HOVER);
        put("MacStudio.fieldBgColor", WB_FIELD_BG);
        put("MacStudio.borderColor", WB_BORDER);
        put("MacStudio.borderLightColor", WB_BORDER_LIGHT);
        put("MacStudio.textColor", WB_TEXT);
        put("MacStudio.textSoftColor", WB_TEXT_SOFT);
        put("MacStudio.textMutedColor", WB_TEXT_MUTED);
        put("MacStudio.pinkColor", WB_PINK);
        put("MacStudio.coralColor", WB_CORAL);
        put("MacStudio.cyanColor", WB_CYAN);
        put("MacStudio.iceColor", WB_ICE);
        put("MacStudio.purpleColor", WB_PURPLE);
        put("MacStudio.purpleDarkColor", WB_PURPLE_DARK);
        put("MacStudio.graphiteColor", WB_GRAPHITE);
        put("MacStudio.channelRedColor", WB_CHANNEL_RED);
        put("MacStudio.channelGreenColor", WB_CHANNEL_GREEN);
        put("MacStudio.channelBlueColor", WB_CHANNEL_BLUE);
        put("MacStudio.lavenderColor", WB_LAVENDER);
        put("MacStudio.cardTopColor", WB_CARD_TOP);
        put("MacStudio.slotNeutralColor", WB_SLOT_NEUTRAL);
        put("MacStudio.onColorDarkColor", WB_ON_COLOR_DARK);
        put("MacStudio.onColorLightColor", WB_ON_COLOR_LIGHT);
        put("MacStudio.onAccentColor", WB_ON_ACCENT);
    }

    /** Совместимость до перехода на ThemeController: аварийный fallback Wildberries. */
    public static void setup() {
        applyFallback();
    }

    private static void put(String key, Color color) {
        UIManager.put(key, new ColorUIResource(color));
    }

    private static void applyGeometryAndFonts() {
        JFrame.setDefaultLookAndFeelDecorated(true);
        JDialog.setDefaultLookAndFeelDecorated(true);
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ToolTip.font", font(Font.PLAIN, 12));
        UIManager.put("OptionPane.buttonFont", font(Font.PLAIN, 13));
        UIManager.put("OptionPane.messageFont", font(Font.PLAIN, 13));
    }

    public static Font font(int style, int size) {
        return new Font(Families.UI_FAMILY, style, size);
    }

    public static Font mono(int style, int size) {
        return new Font(Families.MONO_FAMILY, style, size);
    }

    /** Шрифт математических глифов ролей (∞, ∯, ∇², ∂, ↓) с доступным запасным семейством. */
    public static Font glyphFont(int style, int size) {
        return new Font(Families.GLYPH_FAMILY, style, size);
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
