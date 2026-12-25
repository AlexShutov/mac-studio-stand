package ru.macstudio.colorpicker.data.json;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Минимальный самодостаточный JSON-сериализатор и парсер (без внешних зависимостей). */
public final class Json {
    private Json() {
    }

    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder(8192);
        write(sb, value, 0);
        sb.append('\n');
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object value, int indent) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String s) {
            writeString(sb, s);
        } else if (value instanceof Boolean b) {
            sb.append(b ? "true" : "false");
        } else if (value instanceof Number n) {
            writeNumber(sb, n);
        } else if (value instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append("{\n");
            int i = 0;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                indent(sb, indent + 1);
                writeString(sb, String.valueOf(e.getKey()));
                sb.append(": ");
                write(sb, e.getValue(), indent + 1);
                if (++i < map.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            indent(sb, indent);
            sb.append('}');
        } else if (value instanceof Collection<?> col) {
            writeCollection(sb, col, indent);
        } else if (value instanceof int[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (int v : arr) {
                list.add(v);
            }
            writeCollection(sb, list, indent);
        } else {
            throw new IllegalArgumentException("Неподдерживаемый тип для JSON: " + value.getClass());
        }
    }

    private static void writeCollection(StringBuilder sb, Collection<?> col, int indent) {
        if (col.isEmpty()) {
            sb.append("[]");
            return;
        }
        boolean inline = col.size() <= 8;
        for (Object item : col) {
            if (!isScalar(item)) {
                inline = false;
                break;
            }
        }
        if (inline) {
            sb.append('[');
            int i = 0;
            for (Object item : col) {
                if (i++ > 0) {
                    sb.append(", ");
                }
                write(sb, item, indent);
            }
            sb.append(']');
            return;
        }
        sb.append("[\n");
        int i = 0;
        for (Object item : col) {
            indent(sb, indent + 1);
            write(sb, item, indent + 1);
            if (++i < col.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        indent(sb, indent);
        sb.append(']');
    }

    private static boolean isScalar(Object o) {
        return o == null || o instanceof String || o instanceof Number || o instanceof Boolean;
    }

    private static void writeNumber(StringBuilder sb, Number n) {
        if (n instanceof Double || n instanceof Float) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                sb.append("null");
            } else {
                sb.append(Double.toString(d));
            }
        } else {
            sb.append(n.toString());
        }
    }

    private static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    private static void indent(StringBuilder sb, int level) {
        for (int i = 0; i < level; i++) {
            sb.append("  ");
        }
    }

    public static Object parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("JSON: пустой текст");
        }
        String s = text;
        if (!s.isEmpty() && s.charAt(0) == '\uFEFF') {
            s = s.substring(1);
        }
        Parser p = new Parser(s);
        p.skipWs();
        Object value = p.parseValue();
        p.skipWs();
        if (!p.eof()) {
            throw p.error("лишние символы после JSON-значения");
        }
        return value;
    }

    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        boolean eof() {
            return pos >= s.length();
        }

        IllegalArgumentException error(String message) {
            return new IllegalArgumentException("JSON: " + message + " (позиция " + pos + ")");
        }

        void skipWs() {
            while (!eof()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        Object parseValue() {
            skipWs();
            if (eof()) {
                throw error("ожидалось значение");
            }
            char c = s.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> parseNumber();
            };
        }

        Object parseLiteral(String literal, Object value) {
            if (s.startsWith(literal, pos)) {
                pos += literal.length();
                return value;
            }
            throw error("ожидалось " + literal);
        }

        Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                expect(':');
                Object value = parseValue();
                map.put(key, value);
                skipWs();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                if (peek('}')) {
                    pos++;
                    return map;
                }
                throw error("ожидалась ',' или '}'");
            }
        }

        List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skipWs();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWs();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                if (peek(']')) {
                    pos++;
                    return list;
                }
                throw error("ожидалась ',' или ']'");
            }
        }

        String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (!eof()) {
                char c = s.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (eof()) {
                        throw error("незавершённая escape-последовательность");
                    }
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"' -> sb.append('"');
                        case '\\' -> sb.append('\\');
                        case '/' -> sb.append('/');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > s.length()) {
                                throw error("незавершённое \\u-экранирование");
                            }
                            String hex = s.substring(pos, pos + 4);
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException ex) {
                                throw error("неверное \\u-экранирование: " + hex);
                            }
                            pos += 4;
                        }
                        default -> throw error("неизвестное экранирование \\" + e);
                    }
                } else if (c < 0x20) {
                    throw error("управляющий символ в строке");
                } else {
                    sb.append(c);
                }
            }
            throw error("незавершённая строка");
        }

        Number parseNumber() {
            int start = pos;
            if (peek('-')) {
                pos++;
            }
            int digitsStart = pos;
            while (!eof() && Character.isDigit(s.charAt(pos))) {
                pos++;
            }
            if (pos == digitsStart) {
                throw error("ожидалось число");
            }
            boolean floating = false;
            if (peek('.')) {
                floating = true;
                pos++;
                int fracStart = pos;
                while (!eof() && Character.isDigit(s.charAt(pos))) {
                    pos++;
                }
                if (pos == fracStart) {
                    throw error("ожидались цифры дробной части");
                }
            }
            if (peek('e') || peek('E')) {
                floating = true;
                pos++;
                if (peek('+') || peek('-')) {
                    pos++;
                }
                int expStart = pos;
                while (!eof() && Character.isDigit(s.charAt(pos))) {
                    pos++;
                }
                if (pos == expStart) {
                    throw error("ожидались цифры экспоненты");
                }
            }
            String token = s.substring(start, pos);
            try {
                if (!floating) {
                    try {
                        return Integer.valueOf(token);
                    } catch (NumberFormatException ex) {
                        return Long.valueOf(token);
                    }
                }
                return Double.valueOf(token);
            } catch (NumberFormatException ex) {
                throw error("неверное число: " + token);
            }
        }

        boolean peek(char c) {
            return !eof() && s.charAt(pos) == c;
        }

        void expect(char c) {
            if (eof() || s.charAt(pos) != c) {
                throw error("ожидался символ '" + c + "'");
            }
            pos++;
        }
    }
}
