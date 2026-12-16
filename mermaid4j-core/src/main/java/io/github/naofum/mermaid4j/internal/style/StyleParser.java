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
package io.github.naofum.mermaid4j.internal.style;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.ColorParser;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code fill:#f9f,stroke:#333} 形式のスタイル指定を安全な許可リストで解析する。
 */
public final class StyleParser {

    private StyleParser() {
    }

    /** ノード用スタイルとして解析する。 */
    public static StyleOverrides parse(String properties, int line, int column, List<RenderWarning> warnings) {
        return parse(properties, false, line, column, warnings);
    }

    /**
     * スタイル指定を解析する。
     *
     * @param properties カンマ区切りのプロパティ
     * @param edge       true ならエッジ用のプロパティだけを許可する
     * @param line       行番号
     * @param column     列番号
     * @param warnings   警告の追加先
     * @return 解析結果（空のこともある）
     */
    public static StyleOverrides parse(String properties, boolean edge, int line, int column,
                                       List<RenderWarning> warnings) {
        StyleOverrides result = new StyleOverrides();
        if (properties == null || properties.isBlank()) {
            return result;
        }
        for (String part : splitTopLevel(properties)) {
            String piece = part.trim();
            if (piece.isEmpty()) {
                continue;
            }
            int colon = piece.indexOf(':');
            if (colon <= 0) {
                warn(warnings, line, column, "Invalid style property: " + piece);
                continue;
            }
            String key = piece.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = piece.substring(colon + 1).trim();
            if (value.isEmpty()) {
                warn(warnings, line, column, "Empty value for style property: " + key);
                continue;
            }
            applyProperty(result, key, value, edge, line, column, warnings);
        }
        return result;
    }

    private static void applyProperty(StyleOverrides out, String key, String value, boolean edge,
                                      int line, int column, List<RenderWarning> warnings) {
        boolean allowedForEdge = key.equals("stroke") || key.equals("stroke-width") || key.equals("stroke-dasharray")
                || key.equals("opacity") || key.equals("stroke-opacity") || key.equals("color");
        if (edge && !allowedForEdge) {
            warn(warnings, line, column, "Unsupported style property for edges: " + key);
            return;
        }
        switch (key) {
            case "fill" -> {
                Rgba color = parseColor(value, key, line, column, warnings);
                if (color != null) {
                    out.setFill(color);
                }
            }
            case "stroke" -> {
                Rgba color = parseColor(value, key, line, column, warnings);
                if (color != null) {
                    out.setStroke(color);
                }
            }
            case "color" -> {
                Rgba color = parseColor(value, key, line, column, warnings);
                if (color != null) {
                    out.setColor(color);
                }
            }
            case "stroke-width" -> {
                Double number = parseNumber(stripPx(value), 0.0, 1000.0);
                if (number == null) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setStrokeWidth(number);
                }
            }
            case "font-size" -> {
                Double number = parseNumber(stripPx(value), 1.0, 512.0);
                if (number == null) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setFontSize(number);
                }
            }
            case "font-weight" -> {
                Boolean bold = parseFontWeight(value);
                if (bold == null) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setBold(bold);
                }
            }
            case "font-style" -> {
                String v = value.toLowerCase(Locale.ROOT);
                if (v.equals("normal")) {
                    out.setItalic(false);
                } else if (v.equals("italic") || v.equals("oblique")) {
                    out.setItalic(true);
                } else {
                    invalidValue(warnings, line, column, key, value);
                }
            }
            case "opacity" -> {
                Double number = parseNumber(value, 0.0, 1.0);
                if (number == null) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setOpacity(number);
                }
            }
            case "fill-opacity" -> {
                Double number = parseNumber(value, 0.0, 1.0);
                if (number == null) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setFillOpacity(number);
                }
            }
            case "stroke-opacity" -> {
                Double number = parseNumber(value, 0.0, 1.0);
                if (number == null) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setStrokeOpacity(number);
                }
            }
            case "stroke-dasharray" -> {
                if (value.equalsIgnoreCase("none")) {
                    out.setDashArray(List.of());
                    break;
                }
                String[] tokens = value.split("[,\\s]+");
                List<Double> dashes = new ArrayList<>();
                boolean ok = true;
                for (String token : tokens) {
                    if (token.isEmpty()) {
                        continue;
                    }
                    Double n = parseNumber(stripPx(token), 0.0, 1000.0);
                    if (n == null) {
                        ok = false;
                        break;
                    }
                    dashes.add(n);
                }
                if (!ok || dashes.isEmpty()) {
                    invalidValue(warnings, line, column, key, value);
                } else {
                    out.setDashArray(List.copyOf(dashes));
                }
            }
            default -> warn(warnings, line, column, "Unsupported style property: " + key);
        }
    }

    private static Rgba parseColor(String value, String key, int line, int column, List<RenderWarning> warnings) {
        try {
            return ColorParser.parse(value);
        } catch (IllegalArgumentException e) {
            invalidValue(warnings, line, column, key, value);
            return null;
        }
    }

    private static void invalidValue(List<RenderWarning> warnings, int line, int column, String key, String value) {
        warn(warnings, line, column, "Invalid value for style property " + key + ": " + value);
    }

    private static void warn(List<RenderWarning> warnings, int line, int column, String message) {
        if (warnings != null) {
            warnings.add(new RenderWarning(WarningCodes.STYLE_UNSUPPORTED, line, column, message));
        }
    }

    private static String stripPx(String value) {
        String v = value.trim();
        if (v.toLowerCase(Locale.ROOT).endsWith("px")) {
            return v.substring(0, v.length() - 2).trim();
        }
        return v;
    }

    private static Double parseNumber(String value, double min, double max) {
        try {
            double d = Double.parseDouble(value.trim());
            if (!Double.isFinite(d) || d < min || d > max) {
                return null;
            }
            return d;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Boolean parseFontWeight(String value) {
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.equals("normal")) {
            return Boolean.FALSE;
        }
        if (v.equals("bold")) {
            return Boolean.TRUE;
        }
        if (v.equals("bolder")) {
            return Boolean.TRUE;
        }
        if (v.equals("lighter")) {
            return Boolean.FALSE;
        }
        try {
            int n = Integer.parseInt(v);
            if (n >= 100 && n <= 900) {
                return n >= 600;
            }
        } catch (NumberFormatException ignored) {
            // fallthrough
        }
        return null;
    }

    /** 括弧内とエスケープされたカンマを区切りにしない分割。 */
    static List<String> splitTopLevel(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length() && text.charAt(i + 1) == ',') {
                current.append(',');
                i++;
            } else if (c == '(') {
                depth++;
                current.append(c);
            } else if (c == ')') {
                if (depth > 0) {
                    depth--;
                }
                current.append(c);
            } else if (c == ',' && depth == 0) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts;
    }
}
