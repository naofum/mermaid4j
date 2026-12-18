/*
 * Copyright 2026 Naofumi Fukue
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.naofum.mermaid4j.internal.icon;

import io.github.naofum.mermaid4j.internal.common.Limits;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Iconify JSON 形式のアイコンパックを解析する。
 */
public final class IconifyJsonParser {

    private static final Pattern PREFIX_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");
    private static final Pattern ICON_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_.-]{1,128}");
    private static final double DEFAULT_SIZE = 16.0;
    private static final double MIN_DIMENSION = 1e-6;
    private static final double MAX_DIMENSION = 1_000_000_000.0;

    private IconifyJsonParser() {
    }

    /** パックの prefix として妥当か。 */
    public static boolean isValidPrefix(String value) {
        return value != null && PREFIX_PATTERN.matcher(value).matches();
    }

    /** アイコン名として妥当か。 */
    public static boolean isValidIconName(String value) {
        return value != null && ICON_NAME_PATTERN.matcher(value).matches();
    }

    /**
     * Iconify JSON 文字列を解析してアイコンパックを返す。
     *
     * @throws IllegalArgumentException 形式が不正な場合
     */
    public static IconPack parse(String json) {
        if (json == null) {
            throw new IllegalArgumentException("Icon pack JSON must not be null");
        }
        if (json.length() > Limits.MAX_ICON_PACK_JSON) {
            throw new IllegalArgumentException("Icon pack JSON exceeds maximum length of "
                    + Limits.MAX_ICON_PACK_JSON + " characters");
        }
        if (!json.isEmpty() && json.charAt(0) == '\uFEFF') {
            json = json.substring(1);
        }
        Object rootValue = new JsonParser(json).parseDocument();
        Map<?, ?> root = expectMap(rootValue, "root");
        Object prefixValue = root.get("prefix");
        if (!(prefixValue instanceof String prefix) || !isValidPrefix(prefix)) {
            throw new IllegalArgumentException("Icon pack prefix must be a non-empty identifier");
        }
        rejectTransforms(root, "icon pack");
        ViewBox packGeometry = geometryFrom(root, new ViewBox(0.0, 0.0, DEFAULT_SIZE, DEFAULT_SIZE), "icon pack");

        Map<?, ?> iconsValue = expectMap(root.get("icons"), "icons");
        if (iconsValue.isEmpty()) {
            throw new IllegalArgumentException("Icon pack contains no icons");
        }
        Map<String, IconDefinition> definitions = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : iconsValue.entrySet()) {
            String name = expectIconName(entry.getKey());
            if (definitions.containsKey(name)) {
                throw new IllegalArgumentException("Duplicate icon name: " + name);
            }
            Map<?, ?> icon = expectMap(entry.getValue(), "icon '" + name + "'");
            rejectTransforms(icon, "icon '" + name + "'");
            String body = bodyValue(icon.get("body"), name);
            ViewBox geometry = geometryFrom(icon, packGeometry, "icon '" + name + "'");
            definitions.put(name, new IconDefinition(body, geometry.left(), geometry.top(),
                    geometry.width(), geometry.height()));
        }

        Object aliasesValue = root.get("aliases");
        if (aliasesValue != null) {
            Map<?, ?> aliases = expectMap(aliasesValue, "aliases");
            Map<String, String> aliasParents = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : aliases.entrySet()) {
                String name = expectIconName(entry.getKey());
                Map<?, ?> alias = expectMap(entry.getValue(), "alias '" + name + "'");
                Object parentValue = alias.get("parent");
                if (!(parentValue instanceof String parent) || parent.isEmpty()) {
                    throw new IllegalArgumentException("Icon alias '" + name + "' must have a parent");
                }
                rejectTransforms(alias, "icon alias '" + name + "'");
                if (definitions.containsKey(name) || aliasParents.containsKey(name)) {
                    throw new IllegalArgumentException("Duplicate icon name: " + name);
                }
                aliasParents.put(name, parent);
            }
            Map<String, IconDefinition> resolved = new LinkedHashMap<>(definitions);
            for (String aliasName : aliasParents.keySet()) {
                if (resolved.containsKey(aliasName)) {
                    continue;
                }
                List<String> chain = new ArrayList<>();
                Set<String> seen = new LinkedHashSet<>();
                String current = aliasName;
                while (!resolved.containsKey(current)) {
                    if (!aliasParents.containsKey(current)) {
                        throw new IllegalArgumentException("Unknown icon alias parent: " + current);
                    }
                    if (!seen.add(current)) {
                        throw new IllegalArgumentException("Circular icon alias: " + aliasName);
                    }
                    chain.add(current);
                    current = aliasParents.get(current);
                }
                IconDefinition target = resolved.get(current);
                for (String alias : chain) {
                    resolved.put(alias, target);
                }
            }
            definitions = resolved;
        }
        return new IconPack(prefix, definitions);
    }

    private static ViewBox geometryFrom(Map<?, ?> map, ViewBox defaults, String what) {
        ViewBox geometry = defaults;
        if (map.containsKey("viewBox") && map.get("viewBox") != null) {
            geometry = parseViewBox(map.get("viewBox"), what + " viewBox");
        }
        double left = coordinateValue(map.get("left"), what + " left", geometry.left());
        double top = coordinateValue(map.get("top"), what + " top", geometry.top());
        double width = dimensionValue(map.get("width"), what + " width", geometry.width());
        double height = dimensionValue(map.get("height"), what + " height", geometry.height());
        return new ViewBox(left, top, width, height);
    }

    private static ViewBox parseViewBox(Object value, String what) {
        double left;
        double top;
        double width;
        double height;
        if (value instanceof String text) {
            String trimmed = text.trim();
            String[] parts = trimmed.isEmpty() ? new String[0] : trimmed.split("[\\s,]+");
            if (parts.length != 4) {
                throw new IllegalArgumentException("Invalid icon pack JSON: " + what
                        + " must contain four numbers");
            }
            left = parseViewBoxNumber(parts[0], what);
            top = parseViewBoxNumber(parts[1], what);
            width = parseViewBoxNumber(parts[2], what);
            height = parseViewBoxNumber(parts[3], what);
        } else if (value instanceof List<?> list) {
            if (list.size() != 4) {
                throw new IllegalArgumentException("Invalid icon pack JSON: " + what
                        + " must contain four numbers");
            }
            left = viewBoxArrayNumber(list.get(0), what);
            top = viewBoxArrayNumber(list.get(1), what);
            width = viewBoxArrayNumber(list.get(2), what);
            height = viewBoxArrayNumber(list.get(3), what);
        } else {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what
                    + " must be a string or an array of four numbers");
        }
        validateCoordinate(left, what);
        validateCoordinate(top, what);
        validateDimension(width, what);
        validateDimension(height, what);
        return new ViewBox(left, top, width, height);
    }

    private static double parseViewBoxNumber(String text, String what) {
        try {
            double value = Double.parseDouble(text);
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " contains a non-finite number");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " contains an invalid number");
        }
    }

    private static double viewBoxArrayNumber(Object value, String what) {
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " must contain numbers");
        }
        double result = number.doubleValue();
        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " contains a non-finite number");
        }
        return result;
    }

    private static void rejectTransforms(Map<?, ?> map, String what) {
        Object rotate = map.get("rotate");
        if (rotate != null && (!(rotate instanceof Number number)
                || !Double.isFinite(number.doubleValue()) || number.doubleValue() != 0.0)) {
            throw new IllegalArgumentException("Unsupported icon transform 'rotate' for " + what);
        }
        Object hFlip = map.get("hFlip");
        if (hFlip != null && !Boolean.FALSE.equals(hFlip)) {
            throw new IllegalArgumentException("Unsupported icon transform 'hFlip' for " + what);
        }
        Object vFlip = map.get("vFlip");
        if (vFlip != null && !Boolean.FALSE.equals(vFlip)) {
            throw new IllegalArgumentException("Unsupported icon transform 'vFlip' for " + what);
        }
    }

    private static String bodyValue(Object value, String name) {
        if (!(value instanceof String body) || body.trim().isEmpty()) {
            throw new IllegalArgumentException("Icon '" + name + "' body must be a non-empty string");
        }
        if (body.length() > Limits.MAX_ICON_BODY_CHARS) {
            throw new IllegalArgumentException("Icon '" + name + "' body exceeds maximum length of "
                    + Limits.MAX_ICON_BODY_CHARS + " characters");
        }
        return body;
    }

    private static Map<?, ?> expectMap(Object value, String what) {
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " must be an object");
        }
        return map;
    }

    private static double dimensionValue(Object value, String what, double defaultValue) {
        double result = numberValue(value, what, defaultValue);
        validateDimension(result, what);
        return result;
    }

    private static double coordinateValue(Object value, String what, double defaultValue) {
        double result = numberValue(value, what, defaultValue);
        validateCoordinate(result, what);
        return result;
    }

    private static double numberValue(Object value, String what, double defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " must be a number");
        }
        double result = number.doubleValue();
        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " must be finite");
        }
        return result;
    }

    private static void validateDimension(double value, String what) {
        if (!Double.isFinite(value) || value < MIN_DIMENSION || value > MAX_DIMENSION) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what
                    + " must be a positive finite number");
        }
    }

    private static void validateCoordinate(double value, String what) {
        if (!Double.isFinite(value) || Math.abs(value) > MAX_DIMENSION) {
            throw new IllegalArgumentException("Invalid icon pack JSON: " + what + " is out of range");
        }
    }

    private static String expectIconName(Object key) {
        if (!(key instanceof String name) || !isValidIconName(name)) {
            throw new IllegalArgumentException("Invalid icon name: " + key);
        }
        return name;
    }

    private record ViewBox(double left, double top, double width, double height) {
    }

    private static final class JsonParser {
        private final String text;
        private int pos;

        JsonParser(String text) {
            this.text = text;
        }

        Object parseDocument() {
            skipWhitespace();
            Object value = parseValue(0);
            skipWhitespace();
            if (pos != text.length()) {
                throw error("Unexpected trailing characters");
            }
            return value;
        }

        private Object parseValue(int depth) {
            if (depth > Limits.MAX_ICON_PACK_JSON_DEPTH) {
                throw error("JSON nesting is too deep");
            }
            skipWhitespace();
            if (pos >= text.length()) {
                throw error("Unexpected end of JSON");
            }
            char c = text.charAt(pos);
            return switch (c) {
                case '{' -> parseObject(depth + 1);
                case '[' -> parseArray(depth + 1);
                case '"' -> parseString();
                case 't' -> {
                    expectLiteral("true");
                    yield Boolean.TRUE;
                }
                case 'f' -> {
                    expectLiteral("false");
                    yield Boolean.FALSE;
                }
                case 'n' -> {
                    expectLiteral("null");
                    yield null;
                }
                default -> {
                    if (c == '-' || isDigit(c)) {
                        yield parseNumber();
                    }
                    throw error("Unexpected character '" + c + "'");
                }
            };
        }

        private Map<String, Object> parseObject(int depth) {
            if (depth > Limits.MAX_ICON_PACK_JSON_DEPTH) {
                throw error("JSON nesting is too deep");
            }
            pos++;
            Map<String, Object> result = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return result;
            }
            while (true) {
                skipWhitespace();
                if (!peek('"')) {
                    throw error("Expected object key");
                }
                String key = parseString();
                skipWhitespace();
                if (!peek(':')) {
                    throw error("Expected ':'");
                }
                pos++;
                Object value = parseValue(depth);
                result.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                if (peek('}')) {
                    pos++;
                    return result;
                }
                throw error("Expected ',' or '}'");
            }
        }

        private List<Object> parseArray(int depth) {
            if (depth > Limits.MAX_ICON_PACK_JSON_DEPTH) {
                throw error("JSON nesting is too deep");
            }
            pos++;
            List<Object> result = new ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return result;
            }
            while (true) {
                result.add(parseValue(depth));
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                if (peek(']')) {
                    pos++;
                    return result;
                }
                throw error("Expected ',' or ']'");
            }
        }

        private String parseString() {
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c < 0x20) {
                    throw error("Unescaped control character in string");
                }
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                if (pos >= text.length()) {
                    throw error("Unterminated escape sequence");
                }
                char escape = text.charAt(pos++);
                switch (escape) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 > text.length()) {
                            throw error("Incomplete unicode escape");
                        }
                        int code = 0;
                        for (int i = 0; i < 4; i++) {
                            int digit = hexDigit(text.charAt(pos + i));
                            if (digit < 0) {
                                throw error("Invalid unicode escape");
                            }
                            code = (code << 4) | digit;
                        }
                        sb.append((char) code);
                        pos += 4;
                    }
                    default -> throw error("Invalid escape sequence '\\" + escape + "'");
                }
            }
            throw error("Unterminated string");
        }

        private Double parseNumber() {
            int start = pos;
            if (peek('-')) {
                pos++;
            }
            if (pos >= text.length()) {
                throw error("Invalid number");
            }
            if (text.charAt(pos) == '0') {
                pos++;
            } else if (text.charAt(pos) >= '1' && text.charAt(pos) <= '9') {
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
            } else {
                throw error("Invalid number");
            }
            if (pos < text.length() && text.charAt(pos) == '.') {
                pos++;
                int fracStart = pos;
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
                if (pos == fracStart) {
                    throw error("Invalid number fraction");
                }
            }
            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                int expStart = pos;
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
                if (pos == expStart) {
                    throw error("Invalid number exponent");
                }
            }
            double value;
            try {
                value = Double.parseDouble(text.substring(start, pos));
            } catch (NumberFormatException e) {
                throw error("Invalid number");
            }
            if (!Double.isFinite(value)) {
                throw error("Number must be finite");
            }
            return value;
        }

        private void expectLiteral(String literal) {
            if (!text.startsWith(literal, pos)) {
                throw error("Expected '" + literal + "'");
            }
            pos += literal.length();
        }

        private boolean peek(char c) {
            return pos < text.length() && text.charAt(pos) == c;
        }

        private void skipWhitespace() {
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static int hexDigit(char c) {
            if (c >= '0' && c <= '9') {
                return c - '0';
            }
            if (c >= 'a' && c <= 'f') {
                return c - 'a' + 10;
            }
            if (c >= 'A' && c <= 'F') {
                return c - 'A' + 10;
            }
            return -1;
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException("Invalid icon pack JSON at position " + pos + ": " + message);
        }
    }
}
