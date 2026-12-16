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
package io.github.naofum.mermaid4j.internal.pie;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * pie のパーサー。
 */
public final class PieParser {

    private PieParser() {
    }

    /**
     * 入力を解析する。
     */
    public static PieModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Pie chart has no data");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] first = splitFirstWord(ht);
        if (first == null || !first[0].equalsIgnoreCase("pie")) {
            throw new InternalParseException(header.number(), 1, "Expected 'pie'");
        }
        boolean showData = false;
        String title = null;
        String rest = first[1].trim();
        while (!rest.isEmpty()) {
            String[] parts = splitFirstWord(rest);
            String word = parts[0];
            String after = parts[1].trim();
            if (word.equalsIgnoreCase("showData")) {
                showData = true;
                rest = after;
            } else if (word.equalsIgnoreCase("title")) {
                String t = after;
                if (t.startsWith(":")) {
                    t = t.substring(1).trim();
                }
                title = t.isEmpty() ? null : t;
                rest = "";
            } else {
                throw new InternalParseException(header.number(), 1, "Unexpected token after pie: " + word);
            }
        }
        List<PieSlice> slices = new ArrayList<>();
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            SourceLine line = lines.get(i);
            ctx.checkDeadline();
            String raw = line.text();
            String text = raw.trim();
            if (text.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            if (isKeyword(text, "title") || text.toLowerCase(Locale.ROOT).startsWith("title:")) {
                String t = text.toLowerCase(Locale.ROOT).startsWith("title:")
                        ? text.substring(6).trim()
                        : text.substring(5).trim();
                if (t.startsWith(":")) {
                    t = t.substring(1).trim();
                }
                title = t.isEmpty() ? null : t;
            } else if (isKeyword(text, "showData")) {
                String after = text.substring("showData".length()).trim();
                if (!after.isEmpty()) {
                    throw new InternalParseException(line.number(), col, "Unexpected token after showData: " + after);
                }
                showData = true;
            } else {
                slices.add(parseSlice(text, line.number(), col));
                if (slices.size() > Limits.MAX_PIE_SLICES) {
                    throw new MermaidRenderException("Pie chart exceeds maximum slice count of " + Limits.MAX_PIE_SLICES);
                }
            }
        }
        if (slices.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Pie chart has no data");
        }
        return new PieModel(title, showData, slices);
    }

    private static PieSlice parseSlice(String text, int line, int col) {
        if (!text.startsWith("\"")) {
            throw new InternalParseException(line, col, "Pie data must be a quoted label followed by ':' and a positive number");
        }
        StringBuilder label = new StringBuilder();
        int i = 1;
        boolean closed = false;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length() && (text.charAt(i + 1) == '"' || text.charAt(i + 1) == '\\')) {
                label.append(text.charAt(i + 1));
                i += 2;
                continue;
            }
            if (c == '"') {
                closed = true;
                i++;
                break;
            }
            label.append(c);
            i++;
        }
        if (!closed) {
            throw new InternalParseException(line, col, "Unterminated pie label");
        }
        String after = text.substring(i).trim();
        if (!after.startsWith(":")) {
            throw new InternalParseException(line, col, "Expected ':' after pie label");
        }
        String valueText = after.substring(1).trim();
        if (valueText.isEmpty()) {
            throw new InternalParseException(line, col, "Pie value is missing");
        }
        double value;
        try {
            value = Double.parseDouble(valueText);
        } catch (NumberFormatException e) {
            throw new InternalParseException(line, col, "Invalid pie value: " + valueText);
        }
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new InternalParseException(line, col, "Pie value must be a positive finite number: " + valueText);
        }
        return new PieSlice(label.toString(), value, line, col);
    }

    private static String[] splitFirstWord(String text) {
        String t = text.trim();
        if (t.isEmpty()) {
            return null;
        }
        int i = 0;
        while (i < t.length() && !Character.isWhitespace(t.charAt(i))) {
            i++;
        }
        return new String[] {t.substring(0, i), t.substring(i)};
    }

    private static boolean isKeyword(String text, String keyword) {
        if (text.equalsIgnoreCase(keyword)) {
            return true;
        }
        if (text.length() <= keyword.length() || !text.regionMatches(true, 0, keyword, 0, keyword.length())) {
            return false;
        }
        return Character.isWhitespace(text.charAt(keyword.length())) || text.charAt(keyword.length()) == ':';
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }
}
