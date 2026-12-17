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
package io.github.naofum.mermaid4j.internal.quadrant;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.ColorParser;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * quadrantChart のパーサー。
 */
public final class QuadrantParser {

    private QuadrantParser() {
    }

    private record Axis(QuadrantText first, QuadrantText second) {
    }

    /**
     * 入力を解析する。
     */
    public static QuadrantModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'quadrantChart'");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("quadrantChart")) {
            throw new InternalParseException(header.number(), 1, "Expected 'quadrantChart'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after quadrantChart: " + toks[1]);
        }
        List<RenderWarning> warnings = ctx.warnings();
        String title = null;
        QuadrantText xLeft = null;
        QuadrantText xRight = null;
        QuadrantText yBottom = null;
        QuadrantText yTop = null;
        QuadrantText[] quadrants = new QuadrantText[4];
        List<QuadrantPoint> points = new ArrayList<>();
        Map<String, QuadrantPointStyle> classDefs = new LinkedHashMap<>();
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.startsWith("title:") || isKeywordOrStarts(trimmed, "title")) {
                String rest = lower.startsWith("title:")
                        ? trimmed.substring(6).trim()
                        : trimmed.substring(5).trim();
                if (rest.startsWith(":")) {
                    rest = rest.substring(1).trim();
                }
                title = rest;
                continue;
            }
            if (isKeywordOrStarts(lower, "x-axis")) {
                Axis axis = parseAxis(trimmed.substring("x-axis".length()).trim(), "x-axis", line.number(), col);
                xLeft = axis.first();
                xRight = axis.second();
                continue;
            }
            if (isKeywordOrStarts(lower, "y-axis")) {
                Axis axis = parseAxis(trimmed.substring("y-axis".length()).trim(), "y-axis", line.number(), col);
                yBottom = axis.first();
                yTop = axis.second();
                continue;
            }
            if (lower.startsWith("quadrant-")) {
                if (trimmed.length() <= "quadrant-".length()
                        || trimmed.charAt("quadrant-".length()) < '1'
                        || trimmed.charAt("quadrant-".length()) > '4'
                        || (trimmed.length() > "quadrant-".length() + 1
                        && !Character.isWhitespace(trimmed.charAt("quadrant-".length() + 1)))) {
                    throw new InternalParseException(line.number(), col,
                            "Quadrant must be quadrant-1 to quadrant-4: " + firstWord(trimmed));
                }
                int index = trimmed.charAt("quadrant-".length()) - '1';
                String text = trimmed.length() > "quadrant-".length() + 1
                        ? trimmed.substring("quadrant-".length() + 1).trim()
                        : "";
                if (text.isEmpty()) {
                    throw new InternalParseException(line.number(), col, "Quadrant label is empty");
                }
                quadrants[index] = new QuadrantText(text, line.number(), col);
                continue;
            }
            if (isKeywordOrStarts(lower, "classDef")) {
                String rest = trimmed.substring("classDef".length()).trim();
                if (rest.isEmpty()) {
                    throw new InternalParseException(line.number(), col, "classDef requires a class name");
                }
                int sp = firstWhitespace(rest);
                String name = sp < 0 ? rest : rest.substring(0, sp);
                String styleText = sp < 0 ? "" : rest.substring(sp + 1).trim();
                if (!classDefs.containsKey(name) && classDefs.size() >= Limits.MAX_QUADRANT_CLASSES) {
                    throw new MermaidRenderException("QuadrantChart exceeds maximum class definition count of "
                            + Limits.MAX_QUADRANT_CLASSES);
                }
                classDefs.put(name, parseStyleList(styleText, line.number(), col, warnings));
                continue;
            }
            if (points.size() >= Limits.MAX_QUADRANT_POINTS) {
                throw new MermaidRenderException("QuadrantChart exceeds maximum point count of "
                        + Limits.MAX_QUADRANT_POINTS);
            }
            points.add(parsePoint(trimmed, line.number(), col, warnings));
        }
        for (QuadrantPoint point : points) {
            if (point.className() != null && !classDefs.containsKey(point.className())) {
                warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, point.line(), point.column(),
                        "Unknown class ignored: " + point.className()));
            }
        }
        return new QuadrantModel(title, xLeft, xRight, yBottom, yTop,
                quadrants[0], quadrants[1], quadrants[2], quadrants[3], points, classDefs);
    }

    private static Axis parseAxis(String rest, String name, int line, int col) {
        if (rest.isEmpty()) {
            throw new InternalParseException(line, col, name + " requires a label");
        }
        int arrow = findArrowOutsideQuotes(rest);
        if (arrow < 0) {
            String only = parseAxisLabel(rest, line, col);
            if (only.isEmpty()) {
                throw new InternalParseException(line, col, name + " requires a label");
            }
            return new Axis(new QuadrantText(only, line, col), null);
        }
        String left = parseAxisLabel(rest.substring(0, arrow), line, col);
        String right = parseAxisLabel(rest.substring(arrow + 3), line, col);
        if (left.isEmpty()) {
            throw new InternalParseException(line, col, name + " requires a label before '-->'");
        }
        if (right.isEmpty()) {
            throw new InternalParseException(line, col, name + " requires a label after '-->'");
        }
        return new Axis(new QuadrantText(left, line, col), new QuadrantText(right, line, col));
    }

    private static int findArrowOutsideQuotes(String text) {
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
                continue;
            }
            if (c == '"') {
                inQuotes = true;
            } else if (text.startsWith("-->", i)) {
                return i;
            }
        }
        return -1;
    }

    private static String parseAxisLabel(String raw, int line, int col) {
        String s = raw.trim();
        if (s.isEmpty()) {
            return "";
        }
        if (s.charAt(0) != '"') {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        int i = 1;
        boolean closed = false;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                if (next == '"' || next == '\\') {
                    sb.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == '"') {
                i++;
                closed = true;
                break;
            }
            sb.append(c);
            i++;
        }
        if (!closed) {
            throw new InternalParseException(line, col, "Unterminated quoted axis label");
        }
        String trailing = s.substring(i).trim();
        if (!trailing.isEmpty()) {
            throw new InternalParseException(line, col,
                    "Unexpected text after quoted axis label: " + trailing);
        }
        return sb.toString();
    }

    private static QuadrantPoint parsePoint(String text, int line, int col, List<RenderWarning> warnings) {
        int firstColon = text.indexOf(':');
        if (firstColon < 0) {
            throw new InternalParseException(line, col, "Point requires ': [x, y]'");
        }
        String label;
        String className = null;
        String rest;
        if (text.startsWith(":::", firstColon)) {
            int sep = text.indexOf(':', firstColon + 3);
            if (sep < 0) {
                throw new InternalParseException(line, col, "Point requires ': [x, y]'");
            }
            label = text.substring(0, firstColon).trim();
            className = text.substring(firstColon + 3, sep).trim();
            if (className.isEmpty() || firstWhitespace(className) >= 0) {
                throw new InternalParseException(line, col,
                        "Point class name must be non-empty and contain no whitespace");
            }
            rest = text.substring(sep + 1).trim();
        } else {
            label = text.substring(0, firstColon).trim();
            rest = text.substring(firstColon + 1).trim();
        }
        if (label.isEmpty()) {
            throw new InternalParseException(line, col, "Point label is empty");
        }
        if (!rest.startsWith("[")) {
            throw new InternalParseException(line, col, "Point coordinates must be '[x, y]'");
        }
        int close = rest.indexOf(']');
        if (close < 0) {
            throw new InternalParseException(line, col, "Point coordinates must be '[x, y]'");
        }
        String coords = rest.substring(1, close);
        String after = rest.substring(close + 1).trim();
        String[] parts = coords.split(",", -1);
        if (parts.length != 2) {
            throw new InternalParseException(line, col, "Point coordinates must be '[x, y]'");
        }
        double x = parseCoordinate(parts[0].trim(), "x", line, col);
        double y = parseCoordinate(parts[1].trim(), "y", line, col);
        QuadrantPointStyle direct = parseStyleList(after, line, col, warnings);
        return new QuadrantPoint(label, x, y, className, direct, line, col);
    }

    private static double parseCoordinate(String token, String axis, int line, int col) {
        if (token.isEmpty()) {
            throw new InternalParseException(line, col, "Point " + axis + " is missing");
        }
        double value;
        try {
            value = Double.parseDouble(token);
        } catch (NumberFormatException e) {
            throw new InternalParseException(line, col,
                    "Point " + axis + " must be a number between 0 and 1: " + token);
        }
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            throw new InternalParseException(line, col,
                    "Point " + axis + " must be between 0 and 1: " + token);
        }
        return value;
    }

    private static QuadrantPointStyle parseStyleList(String properties, int line, int col,
                                                     List<RenderWarning> warnings) {
        if (properties == null || properties.isBlank()) {
            return QuadrantPointStyle.EMPTY;
        }
        StyleBuilder builder = new StyleBuilder();
        for (String part : splitStyleList(properties)) {
            String piece = part.trim();
            if (piece.isEmpty()) {
                warn(warnings, line, col, "Empty point style property ignored");
                continue;
            }
            int colon = piece.indexOf(':');
            if (colon <= 0) {
                warn(warnings, line, col, "Invalid point style property: " + piece);
                continue;
            }
            String key = piece.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = piece.substring(colon + 1).trim();
            if (value.isEmpty()) {
                warn(warnings, line, col, "Empty value for point style property: " + key);
                continue;
            }
            switch (key) {
                case "color" -> {
                    Rgba color = parseColor(value, key, line, col, warnings);
                    if (color != null) {
                        builder.fill = color;
                    }
                }
                case "stroke-color" -> {
                    Rgba color = parseColor(value, key, line, col, warnings);
                    if (color != null) {
                        builder.strokeColor = color;
                    }
                }
                case "radius" -> {
                    Double radius = parseNumber(stripPx(value), 1.0, 200.0);
                    if (radius == null) {
                        invalidValue(warnings, line, col, key, value);
                    } else {
                        builder.radius = radius;
                    }
                }
                case "stroke-width" -> {
                    Double width = parseNumber(stripPx(value), 0.0, 100.0);
                    if (width == null) {
                        invalidValue(warnings, line, col, key, value);
                    } else {
                        builder.strokeWidth = width;
                    }
                }
                default -> warn(warnings, line, col, "Unsupported point style property: " + key);
            }
        }
        return builder.build();
    }

    private static List<String> splitStyleList(String properties) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < properties.length(); i++) {
            char c = properties.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')' && depth > 0) {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(properties.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(properties.substring(start));
        return parts;
    }

    private static Rgba parseColor(String value, String key, int line, int col, List<RenderWarning> warnings) {
        try {
            return ColorParser.parse(value);
        } catch (IllegalArgumentException e) {
            invalidValue(warnings, line, col, key, value);
            return null;
        }
    }

    private static Double parseNumber(String value, double min, double max) {
        if (value.isEmpty()) {
            return null;
        }
        try {
            double d = Double.parseDouble(value);
            return Double.isFinite(d) && d >= min && d <= max ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String stripPx(String value) {
        String s = value.trim();
        if (s.toLowerCase(Locale.ROOT).endsWith("px")) {
            s = s.substring(0, s.length() - 2).trim();
        }
        return s;
    }

    private static void invalidValue(List<RenderWarning> warnings, int line, int col, String key, String value) {
        warn(warnings, line, col, "Invalid value for point style property " + key + ": " + value);
    }

    private static void warn(List<RenderWarning> warnings, int line, int col, String message) {
        if (warnings != null) {
            warnings.add(new RenderWarning(WarningCodes.STYLE_UNSUPPORTED, line, col, message));
        }
    }

    private static final class StyleBuilder {
        Rgba fill;
        Double radius;
        Rgba strokeColor;
        Double strokeWidth;

        QuadrantPointStyle build() {
            if (fill == null && radius == null && strokeColor == null && strokeWidth == null) {
                return QuadrantPointStyle.EMPTY;
            }
            return new QuadrantPointStyle(fill, radius, strokeColor, strokeWidth);
        }
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }

    private static int firstWhitespace(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }

    private static boolean isKeywordOrStarts(String text, String keyword) {
        if (!text.regionMatches(true, 0, keyword, 0, keyword.length())) {
            return false;
        }
        if (text.length() == keyword.length()) {
            return true;
        }
        return Character.isWhitespace(text.charAt(keyword.length()));
    }
}
