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
package io.github.naofum.mermaid4j.internal.xychart;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.List;

/**
 * XY Chart のパーサー。
 */
public final class XychartParser {

    private XychartParser() {
    }

    private record ParsedText(String value, String rest) {
    }

    private record AxisRange(XychartText title, double min, double max) {
    }

    private record Quoted(String value, int end) {
    }

    /**
     * 入力を解析する。
     */
    public static XychartModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'xychart' or 'xychart-beta'");
        }
        SourceLine header = lines.get(headerIdx);
        String headerText = header.text().trim();
        while (headerText.endsWith(";")) {
            headerText = headerText.substring(0, headerText.length() - 1).trim();
        }
        String[] headerTokens = headerText.isEmpty() ? new String[0] : headerText.split("\\s+");
        if (headerTokens.length == 0 || !(headerTokens[0].equalsIgnoreCase("xychart")
                || headerTokens[0].equalsIgnoreCase("xychart-beta"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'xychart' or 'xychart-beta'");
        }
        if (headerTokens.length > 2) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + headerTokens[0] + ": " + headerTokens[2]);
        }
        boolean horizontal = false;
        if (headerTokens.length == 2) {
            if (headerTokens[1].equalsIgnoreCase("horizontal")) {
                horizontal = true;
            } else if (!headerTokens[1].equalsIgnoreCase("vertical")) {
                throw new InternalParseException(header.number(), 1,
                        "Unsupported XY chart orientation: " + headerTokens[1]);
            }
        }
        XychartText title = null;
        boolean hasXAxis = false;
        boolean hasYAxis = false;
        boolean xNumeric = false;
        XychartText xTitle = null;
        List<XychartText> categories = new ArrayList<>();
        double xMin = 0.0;
        double xMax = 0.0;
        XychartText yTitle = null;
        boolean yExplicit = false;
        double yMin = 0.0;
        double yMax = 0.0;
        List<XychartPlot> plots = new ArrayList<>();
        int totalPoints = 0;
        int expectedCount = -1;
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
            String keyword = (split < 0 ? trimmed : trimmed.substring(0, split)).toLowerCase(java.util.Locale.ROOT);
            String rest = split < 0 ? "" : trimmed.substring(split + 1).trim();
            switch (keyword) {
                case "title" -> title = parseWholeText(rest, lineNo, col, "title", true);
                case "x-axis" -> {
                    if (hasXAxis) {
                        throw new InternalParseException(lineNo, col, "Duplicate x-axis");
                    }
                    hasXAxis = true;
                    if (rest.isEmpty()) {
                        throw new InternalParseException(lineNo, col,
                                "x-axis requires [categories] or min --> max");
                    }
                    int bracket = indexOfOutsideQuotes(rest, '[', 0);
                    if (bracket >= 0) {
                        int close = matchingBracket(rest, bracket, lineNo, col);
                        if (!rest.substring(close + 1).trim().isEmpty()) {
                            throw new InternalParseException(lineNo, col,
                                    "Unexpected text after x-axis categories: "
                                            + rest.substring(close + 1).trim());
                        }
                        String prefix = rest.substring(0, bracket).trim();
                        if (!prefix.isEmpty()) {
                            ParsedText prefixText = parseLeadingText(prefix, lineNo, col, "x-axis title");
                            if (!prefixText.rest().isEmpty()) {
                                throw new InternalParseException(lineNo, col,
                                        "Unexpected token in x-axis title: " + prefixText.rest());
                            }
                            if (prefixText.value().isEmpty()) {
                                throw new InternalParseException(lineNo, col, "x-axis title is empty");
                            }
                            xTitle = new XychartText(prefixText.value(), lineNo, col);
                        }
                        String inside = rest.substring(bracket + 1, close);
                        if (inside.trim().isEmpty()) {
                            throw new InternalParseException(lineNo, col,
                                    "x-axis requires at least one category");
                        }
                        for (String part : splitOutsideQuotes(inside, ',', lineNo, col)) {
                            String trimmedPart = part.trim();
                            if (trimmedPart.isEmpty()) {
                                throw new InternalParseException(lineNo, col, "x-axis category is empty");
                            }
                            ParsedText cat = parseLeadingText(trimmedPart, lineNo, col, "x-axis category");
                            if (!cat.rest().isEmpty()) {
                                throw new InternalParseException(lineNo, col,
                                        "Text with spaces must be quoted: " + trimmedPart);
                            }
                            if (cat.value().isEmpty()) {
                                throw new InternalParseException(lineNo, col, "x-axis category is empty");
                            }
                            if (categories.size() >= Limits.MAX_XYCHART_CATEGORIES) {
                                throw new MermaidRenderException(
                                        "XY chart exceeds maximum category count of "
                                                + Limits.MAX_XYCHART_CATEGORIES);
                            }
                            categories.add(new XychartText(cat.value(), lineNo, col));
                        }
                        xNumeric = false;
                    } else {
                        AxisRange range = parseRange(rest, lineNo, col, "x-axis");
                        xTitle = range.title();
                        xMin = range.min();
                        xMax = range.max();
                        xNumeric = true;
                    }
                }
                case "y-axis" -> {
                    if (hasYAxis) {
                        throw new InternalParseException(lineNo, col, "Duplicate y-axis");
                    }
                    hasYAxis = true;
                    if (rest.isEmpty()) {
                        throw new InternalParseException(lineNo, col,
                                "y-axis requires a title or min --> max");
                    }
                    if (findArrow(rest) >= 0) {
                        AxisRange range = parseRange(rest, lineNo, col, "y-axis");
                        yTitle = range.title();
                        yMin = range.min();
                        yMax = range.max();
                        yExplicit = true;
                    } else {
                        XychartText text = parseWholeText(rest, lineNo, col, "y-axis title", false);
                        if (text.text().isEmpty()) {
                            throw new InternalParseException(lineNo, col, "y-axis title is empty");
                        }
                        yTitle = text;
                    }
                }
                case "bar", "line" -> {
                    if (plots.size() >= Limits.MAX_XYCHART_SERIES) {
                        throw new MermaidRenderException("XY chart exceeds maximum series count of "
                                + Limits.MAX_XYCHART_SERIES);
                    }
                    XychartPlotKind kind = keyword.equals("bar") ? XychartPlotKind.BAR : XychartPlotKind.LINE;
                    XychartPlot plot = parsePlot(kind, rest, lineNo, col);
                    if (expectedCount < 0) {
                        expectedCount = plot.values().size();
                    } else if (expectedCount != plot.values().size()) {
                        throw new InternalParseException(lineNo, col,
                                "XY chart plots must have the same number of values");
                    }
                    totalPoints += plot.values().size();
                    if (totalPoints > Limits.MAX_XYCHART_POINTS) {
                        throw new MermaidRenderException("XY chart exceeds maximum data point count of "
                                + Limits.MAX_XYCHART_POINTS);
                    }
                    plots.add(plot);
                }
                default -> throw new InternalParseException(lineNo, col,
                        "Unknown XY chart statement: " + keyword);
            }
        }
        if (plots.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "XY chart has no plots");
        }
        int count = plots.get(0).values().size();
        if (!xNumeric && categories.isEmpty()) {
            if (count > Limits.MAX_XYCHART_CATEGORIES) {
                throw new MermaidRenderException("XY chart exceeds maximum category count of "
                        + Limits.MAX_XYCHART_CATEGORIES);
            }
            for (int i = 0; i < count; i++) {
                categories.add(new XychartText(Integer.toString(i + 1), header.number(), 1));
            }
        }
        if (!xNumeric && categories.size() != count) {
            XychartPlot firstPlot = plots.get(0);
            throw new InternalParseException(firstPlot.line(), firstPlot.column(),
                    "XY chart value count (" + count + ") does not match x-axis category count ("
                            + categories.size() + ")");
        }
        if (!yExplicit) {
            double dataMin = Double.POSITIVE_INFINITY;
            double dataMax = Double.NEGATIVE_INFINITY;
            for (XychartPlot plot : plots) {
                for (double value : plot.values()) {
                    dataMin = Math.min(dataMin, value);
                    dataMax = Math.max(dataMax, value);
                }
            }
            yMin = Math.min(0.0, dataMin);
            yMax = Math.max(0.0, dataMax);
            if (yMin == yMax) {
                yMax = yMin + 1.0;
            }
        }
        return new XychartModel(horizontal, title, xTitle, xNumeric, categories, xMin, xMax, yTitle,
                yMin, yMax, plots);
    }

    private static XychartPlot parsePlot(XychartPlotKind kind, String rest, int line, int col) {
        String keyword = kind == XychartPlotKind.BAR ? "bar" : "line";
        if (rest.isEmpty()) {
            throw new InternalParseException(line, col, keyword + " requires [values]");
        }
        int bracket = indexOfOutsideQuotes(rest, '[', 0);
        if (bracket < 0) {
            throw new InternalParseException(line, col, keyword + " requires [values]");
        }
        int close = matchingBracket(rest, bracket, line, col);
        if (!rest.substring(close + 1).trim().isEmpty()) {
            throw new InternalParseException(line, col,
                    "Unexpected text after " + keyword + " values: " + rest.substring(close + 1).trim());
        }
        XychartText name = null;
        String prefix = rest.substring(0, bracket).trim();
        if (!prefix.isEmpty()) {
            ParsedText prefixText = parseLeadingText(prefix, line, col, "series name");
            if (!prefixText.rest().isEmpty()) {
                throw new InternalParseException(line, col,
                        "Unexpected token in series name: " + prefixText.rest());
            }
            if (prefixText.value().isEmpty()) {
                throw new InternalParseException(line, col, "XY chart series name is empty");
            }
            name = new XychartText(prefixText.value(), line, col);
        }
        String inside = rest.substring(bracket + 1, close);
        if (inside.trim().isEmpty()) {
            throw new InternalParseException(line, col, "XY chart value list is empty");
        }
        List<Double> values = new ArrayList<>();
        for (String part : splitOutsideQuotes(inside, ',', line, col)) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                throw new InternalParseException(line, col, "XY chart value is empty");
            }
            if (trimmed.indexOf('"') >= 0) {
                if (looksLikePointLabel(trimmed)) {
                    throw new InternalParseException(line, col,
                            "Unsupported syntax: per-point labels in XY chart are not supported");
                }
                throw new InternalParseException(line, col,
                        "XY chart value must be a finite number: " + trimmed);
            }
            double value;
            try {
                value = Double.parseDouble(trimmed);
            } catch (NumberFormatException e) {
                throw new InternalParseException(line, col,
                        "Invalid XY chart value: " + trimmed);
            }
            if (!Double.isFinite(value)) {
                throw new InternalParseException(line, col,
                        "XY chart value must be a finite number: " + trimmed);
            }
            values.add(value);
        }
        return new XychartPlot(kind, name, values, line, col);
    }

    private static boolean looksLikePointLabel(String text) {
        int i = skipNumber(text);
        return i > 0 && i < text.length() && Character.isWhitespace(text.charAt(i));
    }

    private static int skipNumber(String text) {
        int i = 0;
        if (i < text.length() && (text.charAt(i) == '+' || text.charAt(i) == '-')) {
            i++;
        }
        boolean digits = false;
        while (i < text.length() && Character.isDigit(text.charAt(i))) {
            i++;
            digits = true;
        }
        if (i < text.length() && text.charAt(i) == '.') {
            i++;
            while (i < text.length() && Character.isDigit(text.charAt(i))) {
                i++;
                digits = true;
            }
        }
        if (!digits) {
            return -1;
        }
        if (i < text.length() && (text.charAt(i) == 'e' || text.charAt(i) == 'E')) {
            int save = i;
            i++;
            if (i < text.length() && (text.charAt(i) == '+' || text.charAt(i) == '-')) {
                i++;
            }
            int expStart = i;
            while (i < text.length() && Character.isDigit(text.charAt(i))) {
                i++;
            }
            if (i == expStart) {
                i = save;
            }
        }
        return i;
    }

    private static AxisRange parseRange(String text, int line, int col, String what) {
        int arrow = findArrow(text);
        if (arrow < 0) {
            throw new InternalParseException(line, col,
                    "Expected '" + what + " ... --> ...'");
        }
        String left = text.substring(0, arrow).trim();
        String right = text.substring(arrow + 3).trim();
        if (left.isEmpty()) {
            throw new InternalParseException(line, col, what + " minimum is missing");
        }
        if (right.isEmpty()) {
            throw new InternalParseException(line, col, what + " maximum is missing");
        }
        if (right.indexOf('"') >= 0) {
            throw new InternalParseException(line, col, what + " maximum must be a number: " + right);
        }
        double max = parseNumber(right, line, col, what + " maximum");
        XychartText title = null;
        double min;
        Double whole = tryNumber(left);
        if (whole != null) {
            if (!Double.isFinite(whole)) {
                throw new InternalParseException(line, col, what + " minimum must be finite: " + left);
            }
            min = whole;
        } else {
            ParsedText parsed = parseLeadingText(left, line, col, what + " title");
            if (parsed.value().isEmpty()) {
                throw new InternalParseException(line, col, what + " title is empty");
            }
            if (parsed.rest().isEmpty()) {
                throw new InternalParseException(line, col, what + " minimum is missing");
            }
            title = new XychartText(parsed.value(), line, col);
            min = parseNumber(parsed.rest(), line, col, what + " minimum");
        }
        if (!(min < max)) {
            throw new InternalParseException(line, col,
                    what + " minimum must be less than maximum");
        }
        return new AxisRange(title, min, max);
    }

    private static double parseNumber(String token, int line, int col, String what) {
        if (token.indexOf('"') >= 0) {
            throw new InternalParseException(line, col, what + " must be a number: " + token);
        }
        Double value = tryNumber(token);
        if (value == null) {
            throw new InternalParseException(line, col, "Invalid " + what + ": " + token);
        }
        if (!Double.isFinite(value)) {
            throw new InternalParseException(line, col, what + " must be finite: " + token);
        }
        return value;
    }

    private static Double tryNumber(String token) {
        try {
            return Double.parseDouble(token);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static XychartText parseWholeText(String text, int line, int col, String what,
                                              boolean allowEmpty) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            if (allowEmpty) {
                return new XychartText("", line, col);
            }
            throw new InternalParseException(line, col, what + " is empty");
        }
        ParsedText parsed = parseLeadingText(trimmed, line, col, what);
        if (!parsed.rest().isEmpty()) {
            throw new InternalParseException(line, col,
                    "Text with spaces must be quoted: " + trimmed);
        }
        if (!allowEmpty && parsed.value().isEmpty()) {
            throw new InternalParseException(line, col, what + " is empty");
        }
        return new XychartText(parsed.value(), line, col);
    }

    private static ParsedText parseLeadingText(String text, int line, int col, String what) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return new ParsedText("", "");
        }
        if (trimmed.charAt(0) == '"') {
            Quoted quoted = parseQuoted(trimmed, line, col, what);
            return new ParsedText(quoted.value(), trimmed.substring(quoted.end()).trim());
        }
        int i = 0;
        while (i < trimmed.length() && !Character.isWhitespace(trimmed.charAt(i))) {
            i++;
        }
        return new ParsedText(trimmed.substring(0, i), trimmed.substring(i).trim());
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
        throw new InternalParseException(line, col, "Unterminated quoted " + what);
    }

    private static int matchingBracket(String text, int open, int line, int col) {
        boolean inQuotes = false;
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
            } else if (c == ']' && i > open) {
                return i;
            }
        }
        throw new InternalParseException(line, col, "Unterminated [ ... ] list");
    }

    private static List<String> splitOutsideQuotes(String text, char separator, int line, int col) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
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
            } else if (c == separator) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new InternalParseException(line, col, "Unterminated quoted XY chart text");
        }
        parts.add(current.toString());
        return parts;
    }

    private static int findArrow(String text) {
        return indexOfOutsideQuotes(text, "-->", 0);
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

    private static int indexOfOutsideQuotes(String text, String needle, int start) {
        boolean inQuotes = false;
        for (int i = start; i <= text.length() - needle.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (text.startsWith(needle, i)) {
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
