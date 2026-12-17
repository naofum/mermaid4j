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
package io.github.naofum.mermaid4j.internal.radar;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Radar 図のパーサー。
 */
public final class RadarParser {

    private RadarParser() {
    }

    private record Quoted(String value, int end) {
    }

    private record PendingCurve(String id, RadarText label, List<Double> ordered, Map<String, Double> keyed,
                                int line, int column) {
    }

    /**
     * 入力を解析する。
     */
    public static RadarModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'radar' or 'radar-beta'");
        }
        SourceLine header = lines.get(headerIdx);
        String headerText = header.text().trim();
        while (headerText.endsWith(";")) {
            headerText = headerText.substring(0, headerText.length() - 1).trim();
        }
        String[] headerTokens = headerText.isEmpty() ? new String[0] : headerText.split("\\s+");
        if (headerTokens.length == 0 || !(headerTokens[0].equalsIgnoreCase("radar")
                || headerTokens[0].equalsIgnoreCase("radar-beta"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'radar' or 'radar-beta'");
        }
        if (headerTokens.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + headerTokens[0] + ": " + headerTokens[1]);
        }
        RadarText title = null;
        List<RadarAxis> axes = new ArrayList<>();
        Map<String, Integer> axisIds = new LinkedHashMap<>();
        List<PendingCurve> pendingCurves = new ArrayList<>();
        Map<String, Integer> curveIds = new LinkedHashMap<>();
        boolean showLegend = true;
        RadarGraticule graticule = RadarGraticule.CIRCLE;
        int ticks = 5;
        Double minOption = null;
        Double maxOption = null;
        int minLine = 0;
        int minCol = 0;
        int maxLine = 0;
        int maxCol = 0;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int lineNo = line.number();
            int col = firstColumn(raw);
            int split = firstWhitespace(trimmed);
            String keyword = (split < 0 ? trimmed : trimmed.substring(0, split)).toLowerCase(Locale.ROOT);
            String rest = split < 0 ? "" : trimmed.substring(split + 1).trim();
            switch (keyword) {
                case "title" -> title = parseTitle(rest, lineNo, col);
                case "axis" -> parseAxes(rest, lineNo, col, axes, axisIds);
                case "curve" -> parseCurves(rest, lineNo, col, pendingCurves, curveIds);
                case "showlegend" -> showLegend = parseBoolean(singleToken(rest, keyword, lineNo, col),
                        "showLegend", lineNo, col);
                case "min" -> {
                    minOption = parseNumber(singleToken(rest, keyword, lineNo, col), lineNo, col,
                            "Radar min");
                    minLine = lineNo;
                    minCol = col;
                }
                case "max" -> {
                    maxOption = parseNumber(singleToken(rest, keyword, lineNo, col), lineNo, col,
                            "Radar max");
                    maxLine = lineNo;
                    maxCol = col;
                }
                case "graticule" -> {
                    String value = singleToken(rest, keyword, lineNo, col);
                    if (value.equalsIgnoreCase("circle")) {
                        graticule = RadarGraticule.CIRCLE;
                    } else if (value.equalsIgnoreCase("polygon")) {
                        graticule = RadarGraticule.POLYGON;
                    } else {
                        throw new InternalParseException(lineNo, col,
                                "Radar graticule must be circle or polygon: " + value);
                    }
                }
                case "ticks" -> {
                    String value = singleToken(rest, keyword, lineNo, col);
                    int parsed;
                    try {
                        parsed = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        throw new InternalParseException(lineNo, col, "Invalid radar ticks: " + value);
                    }
                    if (parsed < 1) {
                        throw new InternalParseException(lineNo, col, "Radar ticks must be positive");
                    }
                    if (parsed > Limits.MAX_RADAR_TICKS) {
                        throw new MermaidRenderException("Radar diagram exceeds maximum tick count of "
                                + Limits.MAX_RADAR_TICKS);
                    }
                    ticks = parsed;
                }
                default -> throw new InternalParseException(lineNo, col,
                        "Unknown Radar statement: " + keyword);
            }
        }
        if (axes.size() < 3) {
            throw new InternalParseException(header.number(), 1,
                    "Radar diagram requires at least 3 axes");
        }
        if (pendingCurves.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Radar diagram has no curves");
        }
        List<RadarCurve> curves = new ArrayList<>();
        for (PendingCurve pending : pendingCurves) {
            List<Double> values = resolveValues(pending, axes, axisIds);
            curves.add(new RadarCurve(pending.id, pending.label, values, pending.line, pending.column));
        }
        double min = minOption != null ? minOption : 0.0;
        double max;
        if (maxOption != null) {
            max = maxOption;
            if (!(min < max)) {
                throw new InternalParseException(maxLine, maxCol, "Radar min must be less than max");
            }
        } else {
            double dataMax = Double.NEGATIVE_INFINITY;
            for (RadarCurve curve : curves) {
                for (double value : curve.values()) {
                    dataMax = Math.max(dataMax, value);
                }
            }
            max = dataMax > min ? dataMax : min + 1.0;
        }
        if (minOption != null && maxOption == null && minLine > 0 && !(min < max)) {
            throw new InternalParseException(minLine, minCol, "Radar min must be less than max");
        }
        return new RadarModel(title, axes, curves, showLegend, min, max, graticule, ticks);
    }

    private static List<Double> resolveValues(PendingCurve curve, List<RadarAxis> axes,
                                              Map<String, Integer> axisIds) {
        if (curve.ordered != null) {
            if (curve.ordered.size() != axes.size()) {
                throw new InternalParseException(curve.line, curve.column,
                        "Radar curve value count (" + curve.ordered.size()
                                + ") does not match axis count (" + axes.size() + ")");
            }
            return curve.ordered;
        }
        for (String key : curve.keyed.keySet()) {
            if (!axisIds.containsKey(key)) {
                throw new InternalParseException(curve.line, curve.column,
                        "Unknown radar axis: " + key);
            }
        }
        List<Double> values = new ArrayList<>(axes.size());
        for (RadarAxis axis : axes) {
            Double value = curve.keyed.get(axis.id());
            if (value == null) {
                throw new InternalParseException(curve.line, curve.column,
                        "Radar curve is missing axis: " + axis.id());
            }
            values.add(value);
        }
        return values;
    }

    private static void parseAxes(String rest, int line, int col, List<RadarAxis> axes,
                                  Map<String, Integer> axisIds) {
        if (rest.isEmpty()) {
            throw new InternalParseException(line, col, "axis requires at least one definition");
        }
        for (String part : splitTopLevel(rest, ',', line, col)) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                throw new InternalParseException(line, col, "Radar axis definition is empty");
            }
            String id;
            RadarText label = null;
            int bracket = indexOfOutsideQuotes(trimmed, '[', 0);
            if (bracket >= 0) {
                int close = matchingClose(trimmed, bracket, '[', ']', line, col);
                if (!trimmed.substring(close + 1).trim().isEmpty()) {
                    throw new InternalParseException(line, col,
                            "Unexpected text after radar axis label: " + trimmed.substring(close + 1).trim());
                }
                id = trimmed.substring(0, bracket).trim();
                String inner = trimmed.substring(bracket + 1, close).trim();
                if (inner.isEmpty()) {
                    throw new InternalParseException(line, col, "Radar axis label is empty");
                }
                String labelText = parseLabel(inner, line, col, "axis label");
                if (labelText.isEmpty()) {
                    throw new InternalParseException(line, col, "Radar axis label is empty");
                }
                label = new RadarText(labelText, line, col);
            } else {
                id = trimmed;
            }
            validateId(id, "axis", line, col);
            if (axisIds.containsKey(id)) {
                throw new InternalParseException(line, col, "Duplicate radar axis: " + id);
            }
            if (axes.size() >= Limits.MAX_RADAR_AXES) {
                throw new MermaidRenderException("Radar diagram exceeds maximum axis count of "
                        + Limits.MAX_RADAR_AXES);
            }
            axisIds.put(id, axes.size());
            axes.add(new RadarAxis(id, label, line, col));
        }
    }

    private static void parseCurves(String rest, int line, int col, List<PendingCurve> curves,
                                    Map<String, Integer> curveIds) {
        if (rest.isEmpty()) {
            throw new InternalParseException(line, col, "curve requires at least one definition");
        }
        for (String part : splitTopLevel(rest, ',', line, col)) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                throw new InternalParseException(line, col, "Radar curve definition is empty");
            }
            int[] pos = {0};
            String id = readId(trimmed, pos);
            if (id.isEmpty()) {
                throw new InternalParseException(line, col, "Radar curve ID is missing");
            }
            validateId(id, "curve", line, col);
            skipSpaces(trimmed, pos);
            RadarText label = null;
            if (pos[0] < trimmed.length() && trimmed.charAt(pos[0]) == '[') {
                int close = matchingClose(trimmed, pos[0], '[', ']', line, col);
                String inner = trimmed.substring(pos[0] + 1, close).trim();
                if (inner.isEmpty()) {
                    throw new InternalParseException(line, col, "Radar curve label is empty");
                }
                String labelText = parseLabel(inner, line, col, "curve label");
                if (labelText.isEmpty()) {
                    throw new InternalParseException(line, col, "Radar curve label is empty");
                }
                label = new RadarText(labelText, line, col);
                pos[0] = close + 1;
                skipSpaces(trimmed, pos);
            }
            if (pos[0] >= trimmed.length() || trimmed.charAt(pos[0]) != '{') {
                throw new InternalParseException(line, col, "Radar curve requires { values }");
            }
            int close = matchingClose(trimmed, pos[0], '{', '}', line, col);
            if (!trimmed.substring(close + 1).trim().isEmpty()) {
                throw new InternalParseException(line, col,
                        "Unexpected text after radar curve values: " + trimmed.substring(close + 1).trim());
            }
            String inside = trimmed.substring(pos[0] + 1, close).trim();
            if (inside.isEmpty()) {
                throw new InternalParseException(line, col, "Radar curve value list is empty");
            }
            List<String> rawParts = splitTopLevel(inside, ',', line, col);
            boolean anyColon = false;
            boolean anyNoColon = false;
            for (String valuePart : rawParts) {
                if (indexOfOutsideQuotes(valuePart, ':', 0) >= 0) {
                    anyColon = true;
                } else {
                    anyNoColon = true;
                }
            }
            if (anyColon && anyNoColon) {
                throw new InternalParseException(line, col,
                        "Radar curve values must be all numbers or all axis:value pairs");
            }
            List<Double> ordered = null;
            Map<String, Double> keyed = null;
            if (anyColon) {
                keyed = new LinkedHashMap<>();
                for (String valuePart : rawParts) {
                    int colon = indexOfOutsideQuotes(valuePart, ':', 0);
                    String key = valuePart.substring(0, colon).trim();
                    String valueText = valuePart.substring(colon + 1).trim();
                    if (key.isEmpty()) {
                        throw new InternalParseException(line, col, "Radar axis ID is missing in curve value");
                    }
                    validateId(key, "axis", line, col);
                    if (valueText.isEmpty()) {
                        throw new InternalParseException(line, col, "Radar curve value is missing");
                    }
                    if (keyed.containsKey(key)) {
                        throw new InternalParseException(line, col, "Duplicate radar axis in curve: " + key);
                    }
                    keyed.put(key, parseNumber(valueText, line, col, "Radar curve value"));
                }
            } else {
                ordered = new ArrayList<>();
                for (String valuePart : rawParts) {
                    String valueText = valuePart.trim();
                    if (valueText.isEmpty()) {
                        throw new InternalParseException(line, col, "Radar curve value is empty");
                    }
                    ordered.add(parseNumber(valueText, line, col, "Radar curve value"));
                }
            }
            if (curveIds.containsKey(id)) {
                throw new InternalParseException(line, col, "Duplicate radar curve: " + id);
            }
            if (curves.size() >= Limits.MAX_RADAR_CURVES) {
                throw new MermaidRenderException("Radar diagram exceeds maximum curve count of "
                        + Limits.MAX_RADAR_CURVES);
            }
            curveIds.put(id, curves.size());
            curves.add(new PendingCurve(id, label, ordered, keyed, line, col));
        }
    }

    private static RadarText parseTitle(String rest, int line, int col) {
        String trimmed = rest.trim();
        if (trimmed.isEmpty()) {
            return new RadarText("", line, col);
        }
        if (trimmed.charAt(0) == '"') {
            Quoted quoted = parseQuoted(trimmed, line, col, "title");
            if (!trimmed.substring(quoted.end()).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Unexpected text after quoted Radar title");
            }
            return new RadarText(quoted.value(), line, col);
        }
        return new RadarText(trimmed, line, col);
    }

    private static String parseLabel(String inner, int line, int col, String what) {
        if (inner.charAt(0) == '"') {
            Quoted quoted = parseQuoted(inner, line, col, what);
            if (!inner.substring(quoted.end()).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Unexpected text after quoted Radar " + what);
            }
            return quoted.value();
        }
        return inner;
    }

    private static Quoted parseQuoted(String text, int line, int col, String what) {
        StringBuilder sb = new StringBuilder();
        int i = 1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (next == '"' || next == '\\') {
                    sb.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == '"') {
                return new Quoted(sb.toString(), i + 1);
            }
            sb.append(c);
            i++;
        }
        throw new InternalParseException(line, col, "Unterminated quoted Radar " + what);
    }

    private static List<String> splitTopLevel(String text, char separator, int line, int col) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        int bracketDepth = 0;
        int braceDepth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                current.append(c);
                if (c == '\\' && i + 1 < text.length()) {
                    current.append(text.charAt(i + 1));
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
                current.append(c);
            } else if (c == '[') {
                bracketDepth++;
                current.append(c);
            } else if (c == ']') {
                bracketDepth = Math.max(0, bracketDepth - 1);
                current.append(c);
            } else if (c == '{') {
                braceDepth++;
                current.append(c);
            } else if (c == '}') {
                braceDepth = Math.max(0, braceDepth - 1);
                current.append(c);
            } else if (c == separator && bracketDepth == 0 && braceDepth == 0) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new InternalParseException(line, col, "Unterminated quoted Radar text");
        }
        parts.add(current.toString());
        return parts;
    }

    private static int matchingClose(String text, int open, char openChar, char closeChar, int line, int col) {
        boolean inQuotes = false;
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == openChar) {
                depth++;
            } else if (c == closeChar) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        throw new InternalParseException(line, col, "Unterminated " + openChar + " ... " + closeChar + " in Radar");
    }

    private static String readId(String text, int[] pos) {
        int start = pos[0];
        while (pos[0] < text.length()) {
            char c = text.charAt(pos[0]);
            if (Character.isWhitespace(c) || c == '[' || c == '{' || c == ':' || c == ',' || c == '"'
                    || c == '}' || c == ']') {
                break;
            }
            pos[0]++;
        }
        return text.substring(start, pos[0]);
    }

    private static void skipSpaces(String text, int[] pos) {
        while (pos[0] < text.length() && Character.isWhitespace(text.charAt(pos[0]))) {
            pos[0]++;
        }
    }

    private static void validateId(String id, String what, int line, int col) {
        if (id.isEmpty()) {
            throw new InternalParseException(line, col, "Radar " + what + " ID is empty");
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (Character.isWhitespace(c) || c == '[' || c == ']' || c == '{' || c == '}' || c == ':'
                    || c == ',' || c == '"') {
                throw new InternalParseException(line, col, "Invalid radar " + what + " ID: " + id);
            }
        }
    }

    private static String singleToken(String rest, String keyword, int line, int col) {
        if (rest.isEmpty()) {
            throw new InternalParseException(line, col, keyword + " requires a value");
        }
        if (firstWhitespace(rest) >= 0) {
            throw new InternalParseException(line, col, "Unexpected token after " + keyword + ": " + rest);
        }
        return rest;
    }

    private static boolean parseBoolean(String value, String keyword, int line, int col) {
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        throw new InternalParseException(line, col, keyword + " must be true or false: " + value);
    }

    private static double parseNumber(String token, int line, int col, String what) {
        if (token.indexOf('"') >= 0) {
            throw new InternalParseException(line, col, what + " must be a number: " + token);
        }
        double value;
        try {
            value = Double.parseDouble(token);
        } catch (NumberFormatException e) {
            throw new InternalParseException(line, col, "Invalid " + what + ": " + token);
        }
        if (!Double.isFinite(value)) {
            throw new InternalParseException(line, col, what + " must be finite: " + token);
        }
        return value;
    }

    private static int indexOfOutsideQuotes(String text, char needle, int start) {
        boolean inQuotes = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == needle) {
                return i;
            }
        }
        return -1;
    }

    private static int firstWhitespace(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }
}
