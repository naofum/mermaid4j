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
package io.github.naofum.mermaid4j.internal.architecture;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.icon.IconDefinition;
import io.github.naofum.mermaid4j.internal.icon.IconGraphic;
import io.github.naofum.mermaid4j.internal.icon.IconPack;
import io.github.naofum.mermaid4j.internal.icon.IconParseException;
import io.github.naofum.mermaid4j.internal.icon.IconifyJsonParser;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Architecture 図のパーサー。
 */
public final class ArchitectureParser {

    private ArchitectureParser() {
    }

    private record GroupInfo(ArchitectureGroup group, int depth) {
    }

    private record NodeInfo(ArchitectureNode node) {
    }

    /**
     * 入力を解析する。
     */
    public static ArchitectureModel parse(PreprocessedSource source, RenderContext ctx) {
        return new Parser(source, ctx).parse();
    }

    private static final class Parser {
        private final List<SourceLine> lines;
        private final RenderContext ctx;
        private final Map<String, GroupInfo> groups = new LinkedHashMap<>();
        private final Map<String, NodeInfo> nodes = new LinkedHashMap<>();
        private final List<ArchitectureGroup> groupList = new ArrayList<>();
        private final List<ArchitectureNode> nodeList = new ArrayList<>();
        private final List<ArchitectureEdge> edgeList = new ArrayList<>();

        Parser(PreprocessedSource source, RenderContext ctx) {
            this.lines = source.lines();
            this.ctx = ctx;
        }

        ArchitectureModel parse() {
            int headerIdx = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (!lines.get(i).text().trim().isEmpty()) {
                    headerIdx = i;
                    break;
                }
            }
            if (headerIdx < 0) {
                throw new InternalParseException(1, 1, "Expected 'architecture' or 'architecture-beta'");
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
                int lineNo = line.number();
                int startCol = raw.codePointCount(0, leading) + 1;
                parseStatement(trimmed, lineNo, startCol);
            }
            if (groupList.isEmpty() && nodeList.isEmpty()) {
                throw new InternalParseException(header.number(), 1, "Architecture diagram has no elements");
            }
            return new ArchitectureModel(groupList, nodeList, edgeList);
        }

        private void parseHeader(SourceLine header) {
            String text = header.text().trim();
            while (text.endsWith(";")) {
                text = text.substring(0, text.length() - 1).trim();
            }
            String[] tokens = text.isEmpty() ? new String[0] : text.split("\\s+");
            if (tokens.length == 0 || !(tokens[0].equalsIgnoreCase("architecture")
                    || tokens[0].equalsIgnoreCase("architecture-beta"))) {
                throw new InternalParseException(header.number(), 1,
                        "Expected 'architecture' or 'architecture-beta'");
            }
            if (tokens.length > 1) {
                throw new InternalParseException(header.number(), 1,
                        "Unexpected token after " + tokens[0] + ": " + tokens[1]);
            }
        }

        private void parseStatement(String trimmed, int line, int column) {
            int ws = firstWhitespace(trimmed);
            String keyword = (ws < 0 ? trimmed : trimmed.substring(0, ws)).toLowerCase(Locale.ROOT);
            switch (keyword) {
                case "group" -> parseGroup(trimmed, line, column);
                case "service" -> parseService(trimmed, line, column);
                case "junction" -> parseJunction(trimmed, line, column);
                case "align" -> throw new InternalParseException(line, column,
                        "Unsupported syntax: architecture align is not supported");
                case "style", "classdef", "class" -> throw new InternalParseException(line, column,
                        "Unsupported syntax: architecture styling is not supported");
                default -> parseEdge(trimmed, line, column);
            }
        }

        private void parseGroup(String trimmed, int line, int column) {
            Cursor c = new Cursor(trimmed, "group", line, column, ctx);
            declareEntity(c, line, column, true);
        }

        private void parseService(String trimmed, int line, int column) {
            Cursor c = new Cursor(trimmed, "service", line, column, ctx);
            declareEntity(c, line, column, false);
        }

        private void declareEntity(Cursor c, int line, int column, boolean group) {
            String what = group ? "group" : "service";
            String id = c.readId(what);
            checkDuplicate(id, line, column);
            c.skipSpaces();
            ArchitectureIconSpec icon = null;
            if (!c.eof() && c.peek() == '(') {
                icon = c.readIcon(group ? ArchitectureIcon.CLOUD : ArchitectureIcon.SERVER);
                c.skipSpaces();
            }
            String title = id;
            if (!c.eof() && c.peek() == '[') {
                title = c.readTitle();
                c.skipSpaces();
            }
            String parentId = null;
            int depth = group ? 1 : 0;
            if (c.startsWithWordIgnoreCase("in")) {
                parentId = c.readInParent();
                GroupInfo parent = groups.get(parentId);
                if (parent == null) {
                    throw new InternalParseException(line, column,
                            "Unknown architecture parent group: " + parentId);
                }
                depth = parent.depth() + 1;
                if (group && depth > Limits.MAX_ARCHITECTURE_DEPTH) {
                    throw new MermaidRenderException("Architecture diagram exceeds maximum group nesting depth of "
                            + Limits.MAX_ARCHITECTURE_DEPTH);
                }
            }
            c.skipSpaces();
            if (!c.eof()) {
                throw new InternalParseException(line, column,
                        "Unexpected token after architecture " + what + ": " + c.remaining());
            }
            if (group) {
                if (icon == null) {
                    icon = ArchitectureIconSpec.ofBuiltin(ArchitectureIcon.CLOUD);
                }
                if (groups.size() >= Limits.MAX_ARCHITECTURE_GROUPS) {
                    throw new MermaidRenderException("Architecture diagram exceeds maximum group count of "
                            + Limits.MAX_ARCHITECTURE_GROUPS);
                }
                ArchitectureGroup g = new ArchitectureGroup(id, icon, title, parentId, line, column);
                groups.put(id, new GroupInfo(g, depth));
                groupList.add(g);
            } else {
                if (icon == null) {
                    icon = ArchitectureIconSpec.ofBuiltin(ArchitectureIcon.SERVER);
                }
                if (nodes.size() >= Limits.MAX_ARCHITECTURE_NODES) {
                    throw new MermaidRenderException("Architecture diagram exceeds maximum node count of "
                            + Limits.MAX_ARCHITECTURE_NODES);
                }
                ArchitectureNode n = new ArchitectureNode(id, ArchitectureNode.Kind.SERVICE, icon, title,
                        parentId, line, column);
                nodes.put(id, new NodeInfo(n));
                nodeList.add(n);
            }
        }

        private void parseJunction(String trimmed, int line, int column) {
            Cursor c = new Cursor(trimmed, "junction", line, column, ctx);
            String id = c.readId("junction");
            checkDuplicate(id, line, column);
            c.skipSpaces();
            if (!c.eof() && (c.peek() == '(' || c.peek() == '[')) {
                throw new InternalParseException(line, column,
                        "Architecture junction cannot have an icon or title");
            }
            String parentId = null;
            if (c.startsWithWordIgnoreCase("in")) {
                parentId = c.readInParent();
                if (!groups.containsKey(parentId)) {
                    throw new InternalParseException(line, column,
                            "Unknown architecture parent group: " + parentId);
                }
            }
            c.skipSpaces();
            if (!c.eof()) {
                throw new InternalParseException(line, column,
                        "Unexpected token after architecture junction: " + c.remaining());
            }
            if (nodes.size() >= Limits.MAX_ARCHITECTURE_NODES) {
                throw new MermaidRenderException("Architecture diagram exceeds maximum node count of "
                        + Limits.MAX_ARCHITECTURE_NODES);
            }
            ArchitectureNode n = new ArchitectureNode(id, ArchitectureNode.Kind.JUNCTION, null, null,
                    parentId, line, column);
            nodes.put(id, new NodeInfo(n));
            nodeList.add(n);
        }

        private void parseEdge(String trimmed, int line, int column) {
            Cursor c = new Cursor(trimmed, 0, line, column, ctx);
            String sourceId = c.readId("edge source");
            boolean sourceGroup = false;
            if (!c.eof() && c.peek() == '{') {
                c.consumeGroupModifier();
                sourceGroup = true;
            }
            ArchitectureSide sourceSide = null;
            if (!c.eof() && c.peek() == ':') {
                c.pos++;
                sourceSide = c.readSide();
            }
            if (sourceSide == null) {
                throw new InternalParseException(line, column,
                        "Architecture edge requires a source side (T/B/L/R)");
            }
            c.skipSpaces();
            boolean sourceArrow = false;
            if (!c.eof() && c.peek() == '<') {
                sourceArrow = true;
                c.pos++;
            }
            if (!c.startsWith("--")) {
                throw new InternalParseException(line, column,
                        "Architecture edge requires '--' operator");
            }
            c.pos += 2;
            boolean targetArrow = false;
            if (!c.eof() && c.peek() == '>') {
                targetArrow = true;
                c.pos++;
            }
            c.skipSpaces();
            if (c.eof()) {
                throw new InternalParseException(line, column, "Architecture edge target is missing");
            }
            ArchitectureSide targetSide = c.readSide();
            if (c.eof() || c.peek() != ':') {
                throw new InternalParseException(line, column,
                        "Architecture edge target requires side:ID");
            }
            c.pos++;
            String targetId = c.readId("edge target");
            boolean targetGroup = false;
            if (!c.eof() && c.peek() == '{') {
                c.consumeGroupModifier();
                targetGroup = true;
            }
            c.skipSpaces();
            if (!c.eof()) {
                throw new InternalParseException(line, column,
                        "Unexpected token after architecture edge: " + c.remaining());
            }

            NodeInfo sourceInfo = resolveEndpoint(sourceId, "source", line, column);
            NodeInfo targetInfo = resolveEndpoint(targetId, "target", line, column);
            if (sourceId.equals(targetId)) {
                throw new InternalParseException(line, column,
                        "Architecture edge cannot connect a node to itself: " + sourceId);
            }
            if (sourceGroup) {
                validateGroupEndpoint(sourceInfo.node(), sourceId, line, column);
            }
            if (targetGroup) {
                validateGroupEndpoint(targetInfo.node(), targetId, line, column);
            }
            if (edgeList.size() >= Limits.MAX_ARCHITECTURE_EDGES) {
                throw new MermaidRenderException("Architecture diagram exceeds maximum edge count of "
                        + Limits.MAX_ARCHITECTURE_EDGES);
            }
            edgeList.add(new ArchitectureEdge(sourceId, targetId, sourceSide, targetSide, sourceArrow,
                    targetArrow, sourceGroup, targetGroup, line, column));
        }

        private NodeInfo resolveEndpoint(String id, String role, int line, int column) {
            NodeInfo info = nodes.get(id);
            if (info != null) {
                return info;
            }
            if (groups.containsKey(id)) {
                throw new InternalParseException(line, column,
                        "Architecture edge " + role + " cannot be a group: " + id);
            }
            throw new InternalParseException(line, column,
                    "Unknown architecture node: " + id);
        }

        private void validateGroupEndpoint(ArchitectureNode node, String id, int line, int column) {
            if (!node.isService() || node.parentGroupId() == null) {
                throw new InternalParseException(line, column,
                        "Architecture {group} modifier requires a service inside a group: " + id);
            }
        }

        private void checkDuplicate(String id, int line, int column) {
            if (groups.containsKey(id) || nodes.containsKey(id)) {
                throw new InternalParseException(line, column, "Duplicate architecture ID: " + id);
            }
        }
    }

    private static final class Cursor {
        private final String text;
        private final int line;
        private final int column;
        private final RenderContext ctx;
        private int pos;

        Cursor(String text, int initialPos, int line, int column, RenderContext ctx) {
            this.text = text;
            this.pos = initialPos;
            this.line = line;
            this.column = column;
            this.ctx = ctx;
        }

        Cursor(String text, String keyword, int line, int column, RenderContext ctx) {
            this.text = text;
            this.pos = keyword.length();
            this.line = line;
            this.column = column;
            this.ctx = ctx;
            if (pos >= text.length() || !Character.isWhitespace(text.charAt(pos))) {
                throw fail("Expected whitespace after " + keyword);
            }
            skipSpaces();
        }

        boolean eof() {
            return pos >= text.length();
        }

        char peek() {
            return text.charAt(pos);
        }

        String remaining() {
            return text.substring(pos);
        }

        boolean startsWith(String value) {
            return text.startsWith(value, pos);
        }

        boolean startsWithWordIgnoreCase(String word) {
            if (!text.regionMatches(true, pos, word, 0, word.length())) {
                return false;
            }
            int end = pos + word.length();
            return end >= text.length() || Character.isWhitespace(text.charAt(end));
        }

        void skipSpaces() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }

        String readId(String what) {
            int start = pos;
            while (pos < text.length() && !Character.isWhitespace(text.charAt(pos)) && !isStructural(text.charAt(pos))) {
                pos++;
            }
            String id = text.substring(start, pos);
            if (id.isEmpty()) {
                throw fail("Architecture " + what + " ID is missing");
            }
            return id;
        }

        ArchitectureIconSpec readIcon(ArchitectureIcon defaultIcon) {
            pos++;
            int close = text.indexOf(')', pos);
            if (close < 0) {
                throw fail("Unterminated architecture icon");
            }
            String raw = text.substring(pos, close).trim();
            pos = close + 1;
            if (raw.isEmpty() || firstWhitespace(raw) >= 0) {
                throw fail("Invalid architecture icon: " + raw);
            }
            int colon = raw.indexOf(':');
            if (colon < 0) {
                ArchitectureIcon icon = ArchitectureIcon.fromName(raw);
                if (icon == null) {
                    throw fail("Unsupported architecture icon: " + raw);
                }
                return ArchitectureIconSpec.ofBuiltin(icon);
            }
            if (raw.indexOf(':', colon + 1) >= 0) {
                throw fail("Invalid architecture icon reference: " + raw);
            }
            String prefix = raw.substring(0, colon);
            String name = raw.substring(colon + 1);
            if (!IconifyJsonParser.isValidPrefix(prefix) || !IconifyJsonParser.isValidIconName(name)) {
                throw fail("Invalid architecture icon reference: " + raw);
            }
            String fallbackName = defaultIcon.name().toLowerCase(Locale.ROOT);
            IconPack pack = ctx.iconPacks().get(prefix);
            if (pack == null) {
                ctx.warnings().add(new RenderWarning(WarningCodes.ICON_FALLBACK, line, column,
                        "Unknown architecture icon pack: " + prefix + "; using default " + fallbackName + " icon"));
                return ArchitectureIconSpec.ofBuiltin(defaultIcon);
            }
            IconDefinition definition = pack.icon(name);
            if (definition == null) {
                ctx.warnings().add(new RenderWarning(WarningCodes.ICON_FALLBACK, line, column,
                        "Unknown architecture icon '" + name + "' in icon pack '" + prefix
                                + "'; using default " + fallbackName + " icon"));
                return ArchitectureIconSpec.ofBuiltin(defaultIcon);
            }
            IconGraphic graphic;
            try {
                graphic = definition.graphic();
            } catch (IconParseException e) {
                throw fail("Invalid architecture icon '" + raw + "': " + e.getMessage());
            }
            for (String warning : graphic.warnings()) {
                ctx.warnings().add(new RenderWarning(WarningCodes.ICON_UNSUPPORTED, line, column,
                        "Icon '" + raw + "': " + warning));
            }
            return ArchitectureIconSpec.ofExternal(raw, definition);
        }

        String readTitle() {
            pos++;
            int close = text.indexOf(']', pos);
            if (close < 0) {
                throw fail("Unterminated architecture title");
            }
            String title = text.substring(pos, close);
            pos = close + 1;
            if (title.trim().isEmpty()) {
                throw fail("Architecture title is empty");
            }
            return title;
        }

        String readInParent() {
            pos += 2;
            if (pos < text.length() && !Character.isWhitespace(text.charAt(pos))) {
                throw fail("Expected whitespace after in");
            }
            skipSpaces();
            String parentId = readId("parent group");
            return parentId;
        }

        ArchitectureSide readSide() {
            if (pos >= text.length()) {
                throw fail("Architecture side must be T, B, L, or R");
            }
            ArchitectureSide side = ArchitectureSide.fromChar(text.charAt(pos));
            if (side == null) {
                throw fail("Architecture side must be T, B, L, or R");
            }
            pos++;
            return side;
        }

        void consumeGroupModifier() {
            if (!text.startsWith("{group}", pos)) {
                throw fail("Invalid architecture group modifier: expected {group}");
            }
            pos += "{group}".length();
        }

        InternalParseException fail(String message) {
            return new InternalParseException(line, column, message);
        }

        private static boolean isStructural(char c) {
            return c == '(' || c == ')' || c == '[' || c == ']' || c == '{' || c == '}'
                    || c == ':' || c == '<' || c == '>';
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
}
