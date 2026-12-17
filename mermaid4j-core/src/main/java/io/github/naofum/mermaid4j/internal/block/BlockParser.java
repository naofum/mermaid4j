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
package io.github.naofum.mermaid4j.internal.block;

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
 * Block 図のパーサー。
 */
public final class BlockParser {

    private BlockParser() {
    }

    private record Quoted(String value, int end) {
    }

    private record ShapeResult(BlockShape shape, String label, int end) {
    }

    private record PendingLink(String source, String target, String label, BlockLink.Kind kind,
                               int line, int column) {
    }

    private static final class Builder {
        final BlockItem.Kind kind;
        final String id;
        final String label;
        final BlockShape shape;
        final int width;
        final int line;
        final int column;
        Integer declaredColumns;
        final List<Builder> children = new ArrayList<>();

        private Builder(BlockItem.Kind kind, String id, String label, BlockShape shape, int width,
                        int line, int column) {
            this.kind = kind;
            this.id = id;
            this.label = label;
            this.shape = shape;
            this.width = width;
            this.line = line;
            this.column = column;
        }

        static Builder root() {
            return new Builder(null, null, null, null, 0, 0, 0);
        }

        static Builder leaf(String id, String label, BlockShape shape, int width, int line, int column) {
            return new Builder(BlockItem.Kind.LEAF, id, label, shape, width, line, column);
        }

        static Builder composite(String id, int width, int line, int column) {
            return new Builder(BlockItem.Kind.COMPOSITE, id, null, null, width, line, column);
        }

        static Builder space(int width, int line, int column) {
            return new Builder(BlockItem.Kind.SPACE, null, null, null, width, line, column);
        }
    }

    /**
     * 入力を解析する。
     */
    public static BlockModel parse(PreprocessedSource source, RenderContext ctx) {
        return new Parser(source, ctx).parse();
    }

    private static final class Parser {
        private final PreprocessedSource source;
        private final RenderContext ctx;
        private final List<SourceLine> lines;
        private final Builder root = Builder.root();
        private final List<Builder> stack = new ArrayList<>();
        private final Map<String, Builder> ids = new LinkedHashMap<>();
        private final List<PendingLink> pendingLinks = new ArrayList<>();
        private int blockCount;

        Parser(PreprocessedSource source, RenderContext ctx) {
            this.source = source;
            this.ctx = ctx;
            this.lines = source.lines();
            this.stack.add(root);
        }

        BlockModel parse() {
            int headerIdx = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (!lines.get(i).text().trim().isEmpty()) {
                    headerIdx = i;
                    break;
                }
            }
            if (headerIdx < 0) {
                throw new InternalParseException(1, 1, "Expected 'block' or 'block-beta'");
            }
            SourceLine header = lines.get(headerIdx);
            parseHeader(header);
            for (int i = headerIdx + 1; i < lines.size(); i++) {
                ctx.checkDeadline();
                SourceLine line = lines.get(i);
                String raw = line.text();
                int leading = leadingWhitespace(raw);
                String trimmed = raw.substring(leading).trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                int startCol = raw.codePointCount(0, leading) + 1;
                parseStatement(trimmed, line.number(), startCol);
            }
            if (stack.size() > 1) {
                Builder unclosed = stack.get(stack.size() - 1);
                throw new InternalParseException(unclosed.line, unclosed.column, "Unterminated block: missing end");
            }
            if (blockCount == 0) {
                throw new InternalParseException(header.number(), 1, "Block diagram has no blocks");
            }
            int rootColumns = validateScope(root);
            Map<String, BlockItem> lookup = new LinkedHashMap<>();
            List<BlockItem> items = buildItems(root, lookup);
            List<BlockLink> links = new ArrayList<>(pendingLinks.size());
            for (PendingLink pending : pendingLinks) {
                if (pending.source.equals(pending.target)) {
                    throw new InternalParseException(pending.line, pending.column,
                            "Block link cannot connect a block to itself: " + pending.source);
                }
                if (!lookup.containsKey(pending.source)) {
                    throw unknownEndpoint(pending.source, pending.line, pending.column);
                }
                if (!lookup.containsKey(pending.target)) {
                    throw unknownEndpoint(pending.target, pending.line, pending.column);
                }
                links.add(new BlockLink(pending.source, pending.target, pending.label, pending.kind,
                        pending.line, pending.column));
            }
            return new BlockModel(items, rootColumns, links);
        }

        private void parseHeader(SourceLine header) {
            String text = header.text().trim();
            while (text.endsWith(";")) {
                text = text.substring(0, text.length() - 1).trim();
            }
            String[] tokens = text.isEmpty() ? new String[0] : text.split("\\s+");
            if (tokens.length == 0 || !(tokens[0].equalsIgnoreCase("block")
                    || tokens[0].equalsIgnoreCase("block-beta"))) {
                throw new InternalParseException(header.number(), 1, "Expected 'block' or 'block-beta'");
            }
            if (tokens.length > 1) {
                throw new InternalParseException(header.number(), 1,
                        "Unexpected token after " + tokens[0] + ": " + tokens[1]);
            }
        }

        private void parseStatement(String trimmed, int line, int column) {
            String first = firstToken(trimmed);
            String lowerFirst = first.toLowerCase(Locale.ROOT);
            if (lowerFirst.equals("columns")) {
                parseColumns(trimmed, line, column);
                return;
            }
            if (lowerFirst.equals("style") || lowerFirst.equals("classdef") || lowerFirst.equals("class")) {
                throw new InternalParseException(line, column,
                        "Unsupported syntax: block styling is not supported");
            }
            if (lowerFirst.equals("end")) {
                parseEnd(trimmed, line, column);
                return;
            }
            if (lowerFirst.equals("block") || lowerFirst.startsWith("block:")) {
                parseComposite(trimmed, line, column);
                return;
            }
            int op = findLinkOperator(trimmed);
            if (op >= 0) {
                parseRelation(trimmed, op, line, column);
                return;
            }
            parseLeafLine(trimmed, line, column);
        }

        private void parseColumns(String trimmed, int line, int column) {
            String rest = trimmed.substring("columns".length()).trim();
            if (rest.isEmpty()) {
                throw new InternalParseException(line, column, "columns requires a value");
            }
            if (firstWhitespace(rest) >= 0) {
                throw new InternalParseException(line, column, "Unexpected token after columns: " + rest);
            }
            if (!isDigits(rest)) {
                throw new InternalParseException(line, column, "Invalid block columns: " + rest);
            }
            int parsed;
            try {
                parsed = Integer.parseInt(rest);
            } catch (NumberFormatException e) {
                throw new InternalParseException(line, column, "Invalid block columns: " + rest);
            }
            if (parsed < 1) {
                throw new InternalParseException(line, column, "Block columns must be positive");
            }
            if (parsed > Limits.MAX_BLOCK_COLUMNS) {
                throw new MermaidRenderException("Block diagram exceeds maximum column count of "
                        + Limits.MAX_BLOCK_COLUMNS);
            }
            current().declaredColumns = parsed;
        }

        private void parseEnd(String trimmed, int line, int column) {
            if (!trimmed.equalsIgnoreCase("end")) {
                String rest = trimmed.substring("end".length()).trim();
                throw new InternalParseException(line, column, "Unexpected token after end: " + rest);
            }
            if (stack.size() == 1) {
                throw new InternalParseException(line, column, "Unexpected end without matching block");
            }
            stack.remove(stack.size() - 1);
        }

        private void parseComposite(String trimmed, int line, int column) {
            String rest = trimmed.substring("block".length()).trim();
            String id = null;
            int width = 1;
            if (!rest.isEmpty()) {
                if (!rest.startsWith(":")) {
                    throw new InternalParseException(line, column, "Unexpected token after block: " + rest);
                }
                String spec = rest.substring(1);
                if (spec.isEmpty()) {
                    throw new InternalParseException(line, column, "Composite block ID is empty");
                }
                String[] parts = spec.split(":", -1);
                if (parts.length > 2) {
                    throw new InternalParseException(line, column, "Invalid composite block: " + trimmed);
                }
                id = parts[0];
                validateId(id, "composite block", line, column);
                if (id.equalsIgnoreCase("space")) {
                    throw new InternalParseException(line, column, "Block ID cannot be 'space'");
                }
                if (parts.length == 2) {
                    width = parseWidthToken(parts[1], line, column);
                }
            }
            int depth = stack.size();
            if (depth > Limits.MAX_BLOCK_DEPTH) {
                throw new MermaidRenderException("Block diagram exceeds maximum nest depth of "
                        + Limits.MAX_BLOCK_DEPTH);
            }
            if (blockCount >= Limits.MAX_BLOCK_COUNT) {
                throw new MermaidRenderException("Block diagram exceeds maximum block count of "
                        + Limits.MAX_BLOCK_COUNT);
            }
            if (id != null) {
                if (ids.containsKey(id)) {
                    throw new InternalParseException(line, column, "Duplicate block ID: " + id);
                }
            }
            Builder builder = Builder.composite(id, width, line, column);
            current().children.add(builder);
            if (id != null) {
                ids.put(id, builder);
            }
            blockCount++;
            stack.add(builder);
        }

        private void parseLeafLine(String trimmed, int line, int startColumn) {
            int len = trimmed.length();
            int i = 0;
            boolean consumedAny = false;
            while (i < len) {
                while (i < len && Character.isWhitespace(trimmed.charAt(i))) {
                    i++;
                }
                if (i >= len) {
                    break;
                }
                int itemStart = i;
                int itemCol = startColumn + trimmed.codePointCount(0, i);
                while (i < len && !Character.isWhitespace(trimmed.charAt(i)) && !isIdDelimiter(trimmed.charAt(i))) {
                    i++;
                }
                String id = trimmed.substring(itemStart, i);
                if (id.isEmpty()) {
                    throw new InternalParseException(line, itemCol,
                            "Invalid block item: " + trimmed.substring(itemStart));
                }
                if (id.equalsIgnoreCase("space")) {
                    if (i < len && trimmed.charAt(i) == ':') {
                        i++;
                        int widthStart = i;
                        while (i < len && !Character.isWhitespace(trimmed.charAt(i))) {
                            i++;
                        }
                        String token = trimmed.substring(widthStart, i);
                        int width = parseWidthToken(token, line, itemCol);
                        current().children.add(Builder.space(width, line, itemCol));
                    } else if (i >= len || Character.isWhitespace(trimmed.charAt(i))) {
                        current().children.add(Builder.space(1, line, itemCol));
                    } else {
                        throw new InternalParseException(line, itemCol,
                                "Invalid space block: " + trimmed.substring(itemStart));
                    }
                    consumedAny = true;
                    continue;
                }
                validateId(id, "block", line, itemCol);
                String label = id;
                BlockShape shape = BlockShape.RECT;
                if (i < len) {
                    char c = trimmed.charAt(i);
                    if (c == '<') {
                        if (i + 1 < len && trimmed.charAt(i + 1) == '[') {
                            throw new InternalParseException(line, itemCol,
                                    "Unsupported syntax: block arrows are not supported");
                        }
                        throw new InternalParseException(line, itemCol,
                                "Invalid block shape: " + trimmed.substring(itemStart));
                    }
                    if (isShapeStart(c)) {
                        ShapeResult result = parseShape(trimmed, i, line, itemCol);
                        shape = result.shape;
                        label = result.label;
                        i = result.end;
                    }
                }
                int width = 1;
                if (i < len && trimmed.charAt(i) == ':') {
                    i++;
                    int widthStart = i;
                    while (i < len && !Character.isWhitespace(trimmed.charAt(i))) {
                        i++;
                    }
                    String token = trimmed.substring(widthStart, i);
                    width = parseWidthToken(token, line, itemCol);
                }
                if (i < len && !Character.isWhitespace(trimmed.charAt(i))) {
                    throw new InternalParseException(line, itemCol,
                            "Unexpected text after block item: " + trimmed.substring(itemStart));
                }
                if (ids.containsKey(id)) {
                    throw new InternalParseException(line, itemCol, "Duplicate block ID: " + id);
                }
                if (blockCount >= Limits.MAX_BLOCK_COUNT) {
                    throw new MermaidRenderException("Block diagram exceeds maximum block count of "
                            + Limits.MAX_BLOCK_COUNT);
                }
                Builder leaf = Builder.leaf(id, label, shape, width, line, itemCol);
                current().children.add(leaf);
                ids.put(id, leaf);
                blockCount++;
                consumedAny = true;
            }
            if (!consumedAny) {
                throw new InternalParseException(line, startColumn, "Invalid block statement: " + trimmed);
            }
        }

        private ShapeResult parseShape(String text, int open, int line, int column) {
            char c = text.charAt(open);
            if (c == '>') {
                int quote = open + 1;
                Quoted q = requireQuoted(text, quote, line, column);
                if (q.end >= text.length() || text.charAt(q.end) != ']') {
                    throw new InternalParseException(line, column, "Invalid asymmetric block shape");
                }
                return new ShapeResult(BlockShape.ASYMMETRIC, requireLabel(q, line, column), q.end + 1);
            }
            if (c == '{') {
                if (text.startsWith("{{", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (!text.startsWith("}}", q.end)) {
                        throw new InternalParseException(line, column, "Invalid hexagon block shape");
                    }
                    return new ShapeResult(BlockShape.HEXAGON, requireLabel(q, line, column), q.end + 2);
                }
                Quoted q = requireQuoted(text, open + 1, line, column);
                if (q.end >= text.length() || text.charAt(q.end) != '}') {
                    throw new InternalParseException(line, column, "Invalid diamond block shape");
                }
                return new ShapeResult(BlockShape.DIAMOND, requireLabel(q, line, column), q.end + 1);
            }
            if (c == '(') {
                if (text.startsWith("(((", open)) {
                    Quoted q = requireQuoted(text, open + 3, line, column);
                    if (!text.startsWith(")))", q.end)) {
                        throw new InternalParseException(line, column, "Invalid double-circle block shape");
                    }
                    return new ShapeResult(BlockShape.DOUBLE_CIRCLE, requireLabel(q, line, column), q.end + 3);
                }
                if (text.startsWith("((", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (!text.startsWith("))", q.end)) {
                        throw new InternalParseException(line, column, "Invalid circle block shape");
                    }
                    return new ShapeResult(BlockShape.CIRCLE, requireLabel(q, line, column), q.end + 2);
                }
                if (text.startsWith("([", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (!text.startsWith("])", q.end)) {
                        throw new InternalParseException(line, column, "Invalid stadium block shape");
                    }
                    return new ShapeResult(BlockShape.STADIUM, requireLabel(q, line, column), q.end + 2);
                }
                Quoted q = requireQuoted(text, open + 1, line, column);
                if (q.end >= text.length() || text.charAt(q.end) != ')') {
                    throw new InternalParseException(line, column, "Invalid rounded block shape");
                }
                return new ShapeResult(BlockShape.ROUND, requireLabel(q, line, column), q.end + 1);
            }
            if (c == '[') {
                if (text.startsWith("[[", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (!text.startsWith("]]", q.end)) {
                        throw new InternalParseException(line, column, "Invalid subroutine block shape");
                    }
                    return new ShapeResult(BlockShape.SUBROUTINE, requireLabel(q, line, column), q.end + 2);
                }
                if (text.startsWith("[(", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (!text.startsWith(")]", q.end)) {
                        throw new InternalParseException(line, column, "Invalid cylinder block shape");
                    }
                    return new ShapeResult(BlockShape.CYLINDER, requireLabel(q, line, column), q.end + 2);
                }
                if (text.startsWith("[/", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (text.startsWith("/]", q.end)) {
                        return new ShapeResult(BlockShape.PARALLELOGRAM_RIGHT,
                                requireLabel(q, line, column), q.end + 2);
                    }
                    if (text.startsWith("\\]", q.end)) {
                        throw new InternalParseException(line, column,
                                "Unsupported syntax: trapezoid shape is not supported");
                    }
                    throw new InternalParseException(line, column, "Invalid parallelogram block shape");
                }
                if (text.startsWith("[\\", open)) {
                    Quoted q = requireQuoted(text, open + 2, line, column);
                    if (text.startsWith("\\]", q.end)) {
                        return new ShapeResult(BlockShape.PARALLELOGRAM_LEFT,
                                requireLabel(q, line, column), q.end + 2);
                    }
                    if (text.startsWith("/]", q.end)) {
                        throw new InternalParseException(line, column,
                                "Unsupported syntax: trapezoid shape is not supported");
                    }
                    throw new InternalParseException(line, column, "Invalid parallelogram block shape");
                }
                Quoted q = requireQuoted(text, open + 1, line, column);
                if (q.end >= text.length() || text.charAt(q.end) != ']') {
                    throw new InternalParseException(line, column, "Invalid rectangle block shape");
                }
                return new ShapeResult(BlockShape.RECT, requireLabel(q, line, column), q.end + 1);
            }
            throw new InternalParseException(line, column, "Invalid block shape");
        }

        private Quoted requireQuoted(String text, int quotePos, int line, int column) {
            if (quotePos >= text.length() || text.charAt(quotePos) != '"') {
                throw new InternalParseException(line, column, "Block shape label must be quoted");
            }
            return parseQuoted(text, quotePos, line, column);
        }

        private String requireLabel(Quoted q, int line, int column) {
            if (q.value.isEmpty()) {
                throw new InternalParseException(line, column, "Block label is empty");
            }
            return q.value;
        }

        private Quoted parseQuoted(String text, int quotePos, int line, int column) {
            StringBuilder sb = new StringBuilder();
            int i = quotePos + 1;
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
            throw new InternalParseException(line, column, "Unterminated quoted block label");
        }

        private void parseRelation(String trimmed, int op, int line, int column) {
            String sourceId = trimmed.substring(0, op).trim();
            if (sourceId.isEmpty()) {
                throw new InternalParseException(line, column, "Block link source is missing");
            }
            validateId(sourceId, "link source", line, column);
            String after = trimmed.substring(op + 2);
            BlockLink.Kind kind;
            String label = null;
            String targetText;
            if (after.startsWith(">")) {
                kind = BlockLink.Kind.ARROW;
                targetText = after.substring(1).trim();
            } else if (after.startsWith("-")) {
                kind = BlockLink.Kind.LINE;
                targetText = after.substring(1).trim();
            } else {
                int j = 0;
                while (j < after.length() && Character.isWhitespace(after.charAt(j))) {
                    j++;
                }
                if (j >= after.length() || after.charAt(j) != '"') {
                    throw new InternalParseException(line, column,
                            "Unsupported syntax: block link label must be quoted");
                }
                Quoted q = parseQuoted(after, j, line, column);
                if (q.value.isEmpty()) {
                    throw new InternalParseException(line, column, "Block link label is empty");
                }
                int k = q.end;
                while (k < after.length() && Character.isWhitespace(after.charAt(k))) {
                    k++;
                }
                if (after.startsWith("---", k)) {
                    throw new InternalParseException(line, column,
                            "Unsupported syntax: labeled line links are not supported");
                }
                if (!after.startsWith("-->", k)) {
                    throw new InternalParseException(line, column, "Block labeled link must end with -->");
                }
                kind = BlockLink.Kind.ARROW;
                label = q.value;
                targetText = after.substring(k + 3).trim();
            }
            if (targetText.isEmpty()) {
                throw new InternalParseException(line, column, "Block link target is missing");
            }
            validateId(targetText, "link target", line, column);
            if (sourceId.equals(targetText)) {
                throw new InternalParseException(line, column,
                        "Block link cannot connect a block to itself: " + sourceId);
            }
            if (pendingLinks.size() >= Limits.MAX_BLOCK_LINKS) {
                throw new MermaidRenderException("Block diagram exceeds maximum link count of "
                        + Limits.MAX_BLOCK_LINKS);
            }
            pendingLinks.add(new PendingLink(sourceId, targetText, label, kind, line, column));
        }

        private InternalParseException unknownEndpoint(String id, int line, int column) {
            if (id.equalsIgnoreCase("space")) {
                return new InternalParseException(line, column, "Block link cannot reference space");
            }
            return new InternalParseException(line, column, "Unknown block ID: " + id);
        }

        private int parseWidthToken(String token, int line, int column) {
            if (token.isEmpty()) {
                throw new InternalParseException(line, column, "Block width is missing");
            }
            if (!isDigits(token)) {
                throw new InternalParseException(line, column, "Invalid block width: " + token);
            }
            int width;
            try {
                width = Integer.parseInt(token);
            } catch (NumberFormatException e) {
                throw new InternalParseException(line, column, "Invalid block width: " + token);
            }
            if (width < 1) {
                throw new InternalParseException(line, column, "Block width must be positive");
            }
            if (width > Limits.MAX_BLOCK_COLUMNS) {
                throw new MermaidRenderException("Block width exceeds maximum of "
                        + Limits.MAX_BLOCK_COLUMNS);
            }
            return width;
        }

        private int validateScope(Builder scope) {
            int columns;
            if (scope.declaredColumns != null) {
                columns = scope.declaredColumns;
            } else {
                long sum = 0;
                for (Builder child : scope.children) {
                    sum += child.width;
                }
                columns = sum > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) sum;
            }
            for (Builder child : scope.children) {
                if (child.width > columns) {
                    throw new InternalParseException(child.line, child.column,
                            "Block width " + child.width + " exceeds columns " + columns);
                }
                if (child.kind == BlockItem.Kind.COMPOSITE) {
                    validateScope(child);
                }
            }
            return columns;
        }

        private List<BlockItem> buildItems(Builder scope, Map<String, BlockItem> lookup) {
            List<BlockItem> items = new ArrayList<>(scope.children.size());
            for (Builder child : scope.children) {
                ctx.checkDeadline();
                BlockItem item;
                if (child.kind == BlockItem.Kind.LEAF) {
                    item = BlockItem.leaf(child.id, child.label, child.shape, child.width, child.line, child.column);
                } else if (child.kind == BlockItem.Kind.SPACE) {
                    item = BlockItem.space(child.width, child.line, child.column);
                } else {
                    int childColumns;
                    if (child.declaredColumns != null) {
                        childColumns = child.declaredColumns;
                    } else {
                        long sum = 0;
                        for (Builder grandchild : child.children) {
                            sum += grandchild.width;
                        }
                        childColumns = sum > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) sum;
                    }
                    List<BlockItem> children = buildItems(child, lookup);
                    item = BlockItem.composite(child.id, child.width, childColumns, children,
                            child.line, child.column);
                }
                items.add(item);
                if (item.id() != null) {
                    lookup.put(item.id(), item);
                }
            }
            return items;
        }

        private Builder current() {
            return stack.get(stack.size() - 1);
        }
    }

    private static int leadingWhitespace(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int firstWhitespace(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    private static String firstToken(String text) {
        int ws = firstWhitespace(text);
        return ws < 0 ? text : text.substring(0, ws);
    }

    private static boolean isDigits(String text) {
        if (text.isEmpty()) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    private static boolean isShapeStart(char c) {
        return c == '[' || c == '(' || c == '{' || c == '>';
    }

    private static boolean isIdDelimiter(char c) {
        return c == '[' || c == ']' || c == '(' || c == ')' || c == '{' || c == '}'
                || c == '>' || c == ':' || c == ',' || c == '"' || c == '<' || c == ';';
    }

    private static void validateId(String id, String what, int line, int column) {
        if (id.isEmpty()) {
            throw new InternalParseException(line, column, "Block " + what + " ID is empty");
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (Character.isWhitespace(c) || isIdDelimiter(c)) {
                throw new InternalParseException(line, column, "Invalid block " + what + " ID: " + id);
            }
        }
    }

    private static int findLinkOperator(String text) {
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == '-' && i + 1 < text.length() && text.charAt(i + 1) == '-') {
                return i;
            }
        }
        return -1;
    }
}
