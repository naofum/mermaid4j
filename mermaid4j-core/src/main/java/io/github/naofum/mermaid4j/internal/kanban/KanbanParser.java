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
package io.github.naofum.mermaid4j.internal.kanban;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Kanban 図のパーサー。
 */
public final class KanbanParser {

    private KanbanParser() {
    }

    private static final class ColumnBuilder {
        final String id;
        final String title;
        final int line;
        final int column;
        final List<KanbanTask> tasks = new ArrayList<>();

        ColumnBuilder(String id, String title, int line, int column) {
            this.id = id;
            this.title = title;
            this.line = line;
            this.column = column;
        }
    }

    /**
     * 入力を解析する。
     */
    public static KanbanModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'kanban' or 'kanban-beta'");
        }
        SourceLine header = lines.get(headerIdx);
        parseHeader(header);
        List<ColumnBuilder> columns = new ArrayList<>();
        ColumnBuilder current = null;
        int columnIndent = -1;
        int taskIndent = -1;
        int taskCount = 0;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            int leading = leadingWhitespace(raw);
            String content = stripInlineComment(raw.substring(leading)).trim();
            if (content.isEmpty()) {
                continue;
            }
            int lineNo = line.number();
            int startCol = raw.codePointCount(0, leading) + 1;
            String keyword = unsupportedKeyword(content);
            if (!keyword.isEmpty()) {
                throw new InternalParseException(lineNo, startCol,
                        "Unsupported syntax: kanban " + keyword + " is not supported");
            }
            int indent = indentWidth(raw, leading);
            if (columnIndent < 0) {
                columnIndent = indent;
            } else if (indent < columnIndent) {
                throw new InternalParseException(lineNo, startCol, "Invalid kanban indentation");
            }
            if (indent == columnIndent) {
                ColumnBuilder builder = parseColumn(content, lineNo, startCol);
                if (columns.size() >= Limits.MAX_KANBAN_COLUMNS) {
                    throw new MermaidRenderException("Kanban diagram exceeds maximum column count of "
                            + Limits.MAX_KANBAN_COLUMNS);
                }
                columns.add(builder);
                current = builder;
                continue;
            }
            if (taskIndent < 0) {
                taskIndent = indent;
            } else if (indent != taskIndent) {
                throw new InternalParseException(lineNo, startCol, "Invalid kanban indentation");
            }
            if (current == null) {
                throw new InternalParseException(lineNo, startCol, "Kanban task appears before a column");
            }
            if (taskCount >= Limits.MAX_KANBAN_TASKS) {
                throw new MermaidRenderException("Kanban diagram exceeds maximum task count of "
                        + Limits.MAX_KANBAN_TASKS);
            }
            current.tasks.add(parseTask(content, lineNo, startCol));
            taskCount++;
        }
        if (columns.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Kanban diagram has no columns");
        }
        List<KanbanColumn> result = new ArrayList<>(columns.size());
        for (ColumnBuilder builder : columns) {
            result.add(new KanbanColumn(builder.id, builder.title, builder.tasks, builder.line, builder.column));
        }
        return new KanbanModel(result);
    }

    private static void parseHeader(SourceLine header) {
        String text = header.text().trim();
        while (text.endsWith(";")) {
            text = text.substring(0, text.length() - 1).trim();
        }
        String[] tokens = text.isEmpty() ? new String[0] : text.split("\\s+");
        if (tokens.length == 0 || !(tokens[0].equalsIgnoreCase("kanban")
                || tokens[0].equalsIgnoreCase("kanban-beta"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'kanban' or 'kanban-beta'");
        }
        if (tokens.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + tokens[0] + ": " + tokens[1]);
        }
    }

    private static ColumnBuilder parseColumn(String content, int line, int col) {
        String id = null;
        String title;
        int open = content.indexOf('[');
        if (open < 0) {
            if (content.contains("@{") || content.contains("]")) {
                throw new InternalParseException(line, col, "Invalid kanban column: " + content);
            }
            title = content;
        } else if (open == 0) {
            int close = content.indexOf(']', 1);
            if (close < 0) {
                throw new InternalParseException(line, col, "Unterminated kanban column title");
            }
            String after = content.substring(close + 1).trim();
            if (after.startsWith("@{")) {
                throw new InternalParseException(line, col, "Kanban column cannot have metadata");
            }
            if (!after.isEmpty()) {
                throw new InternalParseException(line, col,
                        "Unexpected text after kanban column title: " + after);
            }
            title = content.substring(1, close);
        } else {
            String prefix = content.substring(0, open).trim();
            if (!prefix.isEmpty()) {
                validateId(prefix, "column", line, col);
            }
            int close = content.indexOf(']', open + 1);
            if (close < 0) {
                throw new InternalParseException(line, col, "Unterminated kanban column title");
            }
            String after = content.substring(close + 1).trim();
            if (after.startsWith("@{")) {
                throw new InternalParseException(line, col, "Kanban column cannot have metadata");
            }
            if (!after.isEmpty()) {
                throw new InternalParseException(line, col,
                        "Unexpected text after kanban column title: " + after);
            }
            id = prefix.isEmpty() ? null : prefix;
            title = content.substring(open + 1, close);
        }
        if (title.trim().isEmpty()) {
            throw new InternalParseException(line, col, "Kanban column title is empty");
        }
        return new ColumnBuilder(id, title, line, col);
    }

    private static KanbanTask parseTask(String content, int line, int col) {
        int open = content.indexOf('[');
        if (open < 0) {
            throw new InternalParseException(line, col, "Kanban task title must be enclosed in []");
        }
        String prefix = content.substring(0, open).trim();
        if (!prefix.isEmpty()) {
            validateId(prefix, "task", line, col);
        }
        int close = content.indexOf(']', open + 1);
        if (close < 0) {
            throw new InternalParseException(line, col, "Unterminated kanban task title");
        }
        String title = content.substring(open + 1, close);
        if (title.trim().isEmpty()) {
            throw new InternalParseException(line, col, "Kanban task title is empty");
        }
        String after = content.substring(close + 1).trim();
        List<KanbanMetadata> metadata = List.of();
        if (!after.isEmpty()) {
            if (!after.startsWith("@{")) {
                throw new InternalParseException(line, col,
                        "Unexpected text after kanban task title: " + after);
            }
            int closeBrace = findMetadataClose(after, line, col);
            String tail = after.substring(closeBrace + 1).trim();
            if (!tail.isEmpty()) {
                throw new InternalParseException(line, col,
                        "Unexpected text after kanban metadata: " + tail);
            }
            metadata = parseMetadata(after.substring(2, closeBrace).trim(), line, col);
        }
        return new KanbanTask(prefix.isEmpty() ? null : prefix, title, metadata, line, col);
    }

    private static int findMetadataClose(String text, int line, int col) {
        boolean inQuote = false;
        char quote = 0;
        for (int i = 2; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuote) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == quote) {
                    inQuote = false;
                }
            } else if (c == '\'' || c == '"') {
                inQuote = true;
                quote = c;
            } else if (c == '}') {
                return i;
            }
        }
        if (inQuote) {
            throw new InternalParseException(line, col, "Unterminated quoted string in kanban metadata");
        }
        throw new InternalParseException(line, col, "Unterminated kanban metadata");
    }

    private static List<KanbanMetadata> parseMetadata(String inside, int line, int col) {
        if (inside.isEmpty()) {
            throw new InternalParseException(line, col, "Kanban metadata is empty");
        }
        List<String> parts = splitMetadata(inside, line, col);
        List<KanbanMetadata> result = new ArrayList<>();
        Set<String> keys = new LinkedHashSet<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                throw new InternalParseException(line, col, "Kanban metadata entry is empty");
            }
            int colon = findColon(trimmed, line, col);
            if (colon < 0) {
                throw new InternalParseException(line, col, "Kanban metadata requires key: value");
            }
            String key = trimmed.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String rawValue = trimmed.substring(colon + 1).trim();
            if (key.isEmpty()) {
                throw new InternalParseException(line, col, "Kanban metadata key is missing");
            }
            if (!(key.equals("assigned") || key.equals("ticket") || key.equals("priority"))) {
                throw new InternalParseException(line, col, "Unsupported kanban metadata key: " + key);
            }
            if (!keys.add(key)) {
                throw new InternalParseException(line, col, "Duplicate kanban metadata key: " + key);
            }
            if (rawValue.isEmpty()) {
                throw new InternalParseException(line, col, "Kanban metadata value is missing");
            }
            String value = parseMetadataValue(rawValue, line, col);
            if (value.isEmpty()) {
                throw new InternalParseException(line, col, "Kanban metadata value is empty");
            }
            if (key.equals("priority")) {
                String canonical = canonicalPriority(value);
                if (canonical == null) {
                    throw new InternalParseException(line, col,
                            "Kanban priority must be Very High, High, Low, or Very Low: " + value);
                }
                value = canonical;
            }
            result.add(new KanbanMetadata(key, value));
        }
        return result;
    }

    private static List<String> splitMetadata(String text, int line, int col) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuote = false;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuote) {
                current.append(c);
                if (c == '\\' && i + 1 < text.length()) {
                    current.append(text.charAt(++i));
                } else if (c == quote) {
                    inQuote = false;
                }
            } else if (c == '\'' || c == '"') {
                inQuote = true;
                quote = c;
                current.append(c);
            } else if (c == ',') {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuote) {
            throw new InternalParseException(line, col, "Unterminated quoted string in kanban metadata");
        }
        parts.add(current.toString());
        return parts;
    }

    private static int findColon(String text, int line, int col) {
        boolean inQuote = false;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuote) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == quote) {
                    inQuote = false;
                }
            } else if (c == '\'' || c == '"') {
                inQuote = true;
                quote = c;
            } else if (c == ':') {
                return i;
            }
        }
        if (inQuote) {
            throw new InternalParseException(line, col, "Unterminated quoted string in kanban metadata");
        }
        return -1;
    }

    private static String parseMetadataValue(String raw, int line, int col) {
        char first = raw.charAt(0);
        if (first != '\'' && first != '"') {
            return raw;
        }
        char quote = first;
        StringBuilder sb = new StringBuilder();
        int i = 1;
        while (i < raw.length()) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 1 < raw.length()) {
                char next = raw.charAt(i + 1);
                if (next == quote || next == '\\') {
                    sb.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == quote) {
                String rest = raw.substring(i + 1).trim();
                if (!rest.isEmpty()) {
                    throw new InternalParseException(line, col,
                            "Unexpected text after kanban metadata value: " + rest);
                }
                return sb.toString();
            }
            sb.append(c);
            i++;
        }
        throw new InternalParseException(line, col, "Unterminated quoted kanban metadata value");
    }

    private static String canonicalPriority(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "very high" -> "Very High";
            case "high" -> "High";
            case "low" -> "Low";
            case "very low" -> "Very Low";
            default -> null;
        };
    }

    private static void validateId(String id, String what, int line, int col) {
        if (id.isEmpty()) {
            throw new InternalParseException(line, col, "Kanban " + what + " ID is empty");
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (Character.isWhitespace(c) || c == '[' || c == ']' || c == '{' || c == '}'
                    || c == '@' || c == ',' || c == ':') {
                throw new InternalParseException(line, col, "Invalid kanban " + what + " ID: " + id);
            }
        }
    }

    private static String unsupportedKeyword(String content) {
        if (content.startsWith("[")) {
            return "";
        }
        int end = 0;
        while (end < content.length() && !Character.isWhitespace(content.charAt(end))
                && content.charAt(end) != ':') {
            end++;
        }
        String token = content.substring(0, end).toLowerCase(Locale.ROOT);
        return switch (token) {
            case "style", "classdef", "class", "click", "acctitle", "accdescr" -> token;
            default -> "";
        };
    }

    private static String stripInlineComment(String text) {
        boolean inBrackets = false;
        boolean inQuote = false;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuote) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == quote) {
                    inQuote = false;
                }
            } else if (inBrackets) {
                if (c == ']') {
                    inBrackets = false;
                }
            } else if (c == '[') {
                inBrackets = true;
            } else if (c == '\'' || c == '"') {
                inQuote = true;
                quote = c;
            } else if (c == '%' && i + 1 < text.length() && text.charAt(i + 1) == '%') {
                return text.substring(0, i);
            }
        }
        return text;
    }

    private static int leadingWhitespace(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int indentWidth(String raw, int leading) {
        int width = 0;
        for (int i = 0; i < leading; i++) {
            width += raw.charAt(i) == '\t' ? 4 : 1;
        }
        return width;
    }
}
