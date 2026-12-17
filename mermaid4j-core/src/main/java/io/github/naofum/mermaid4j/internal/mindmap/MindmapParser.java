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
package io.github.naofum.mermaid4j.internal.mindmap;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * mindmap のパーサー。
 */
public final class MindmapParser {

    private MindmapParser() {
    }

    private record ShapeOpen(MindmapShape shape, String open, String close) {
    }

    private record Quoted(String value, int end) {
    }

    private record ParsedNode(String explicitId, String label, MindmapShape shape) {
    }

    /**
     * 入力を解析する。
     */
    public static MindmapModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Mindmap has no nodes");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("mindmap")) {
            throw new InternalParseException(header.number(), 1, "Expected 'mindmap'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after mindmap: " + toks[1]);
        }

        List<MindmapNode> nodes = new ArrayList<>();
        List<Integer> depths = new ArrayList<>();
        Map<String, Integer> explicitIds = new HashMap<>();
        Set<String> usedIds = new HashSet<>();
        List<int[]> stack = new ArrayList<>();
        int rootIndex = -1;
        int rootIndent = -1;

        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            int leading = 0;
            int indent = 0;
            while (leading < raw.length()) {
                char c = raw.charAt(leading);
                if (c == ' ') {
                    indent++;
                } else if (c == '\t') {
                    indent += 4;
                } else {
                    break;
                }
                leading++;
            }
            String content = raw.substring(leading).strip();
            if (content.isEmpty()) {
                continue;
            }
            int column = raw.codePointCount(0, leading) + 1;
            if (content.startsWith("::icon")) {
                throw new InternalParseException(line.number(), column,
                        "Unsupported syntax: mindmap icons are not supported");
            }
            if (content.startsWith(":::")) {
                throw new InternalParseException(line.number(), column,
                        "Unsupported syntax: mindmap classes are not supported");
            }
            if (content.startsWith("::")) {
                throw new InternalParseException(line.number(), column,
                        "Unsupported syntax: mindmap directives are not supported");
            }
            if (nodes.size() >= Limits.MAX_MINDMAP_NODES) {
                throw new MermaidRenderException("Mindmap exceeds maximum node count of "
                        + Limits.MAX_MINDMAP_NODES);
            }
            ParsedNode parsed = parseNode(content, line.number(), column);
            int index = nodes.size();
            String id;
            if (parsed.explicitId() != null) {
                if (explicitIds.containsKey(parsed.explicitId())) {
                    throw new InternalParseException(line.number(), column,
                            "Duplicate mindmap node id: " + parsed.explicitId());
                }
                id = parsed.explicitId();
                explicitIds.put(id, index);
                usedIds.add(id);
            } else {
                id = "__mm_auto_" + index;
                while (usedIds.contains(id)) {
                    id = "_" + id;
                }
                usedIds.add(id);
            }
            MindmapNode node = new MindmapNode(index, id, parsed.label(), parsed.shape(), line.number(), column);
            if (nodes.isEmpty()) {
                rootIndex = index;
                rootIndent = indent;
                nodes.add(node);
                depths.add(0);
                stack.add(new int[] {index, indent});
                continue;
            }
            if (indent <= rootIndent) {
                throw new InternalParseException(line.number(), column, "Mindmap must have a single root node");
            }
            while (stack.size() > 1 && stack.get(stack.size() - 1)[1] >= indent) {
                stack.remove(stack.size() - 1);
            }
            int parentIndex = stack.get(stack.size() - 1)[0];
            int depth = depths.get(parentIndex) + 1;
            if (depth > Limits.MAX_MINDMAP_DEPTH) {
                throw new MermaidRenderException("Mindmap exceeds maximum depth of "
                        + Limits.MAX_MINDMAP_DEPTH);
            }
            node.setParentIndex(parentIndex);
            nodes.get(parentIndex).addChild(index);
            nodes.add(node);
            depths.add(depth);
            stack.add(new int[] {index, indent});
        }
        if (nodes.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Mindmap has no nodes");
        }
        return new MindmapModel(rootIndex, nodes);
    }

    private static ParsedNode parseNode(String content, int line, int col) {
        int idEnd = scanIdEnd(content);
        ShapeOpen shapeOpen = null;
        if (idEnd > 0 && idEnd < content.length()) {
            shapeOpen = shapeAt(content, idEnd, line, col);
        }
        if (idEnd > 0 && shapeOpen != null) {
            String explicitId = content.substring(0, idEnd);
            String label = parseShapeLabel(content, idEnd, shapeOpen, line, col);
            rejectMarkdown(label, line, col);
            return new ParsedNode(explicitId, label, shapeOpen.shape());
        }
        String label = content.trim();
        if (label.startsWith("\"") && label.length() >= 4 && label.endsWith("\"")) {
            String inner = label.substring(1, label.length() - 1);
            if (inner.length() >= 2 && inner.startsWith("`") && inner.endsWith("`")) {
                throw new InternalParseException(line, col, "Unsupported syntax: markdown strings are not supported");
            }
        }
        if (label.length() >= 2 && label.startsWith("`") && label.endsWith("`")) {
            throw new InternalParseException(line, col, "Unsupported syntax: markdown strings are not supported");
        }
        return new ParsedNode(null, label, MindmapShape.ROUND);
    }

    private static void rejectMarkdown(String label, int line, int col) {
        if (label.length() >= 2 && label.startsWith("`") && label.endsWith("`")) {
            throw new InternalParseException(line, col, "Unsupported syntax: markdown strings are not supported");
        }
    }

    private static ShapeOpen shapeAt(String content, int pos, int line, int col) {
        if (content.startsWith("((", pos)) {
            return new ShapeOpen(MindmapShape.CIRCLE, "((", "))");
        }
        if (content.startsWith("(", pos)) {
            return new ShapeOpen(MindmapShape.ROUND, "(", ")");
        }
        if (content.startsWith("{{", pos)) {
            return new ShapeOpen(MindmapShape.HEXAGON, "{{", "}}");
        }
        if (content.startsWith("[", pos)) {
            return new ShapeOpen(MindmapShape.RECT, "[", "]");
        }
        if (content.startsWith("))", pos)) {
            return new ShapeOpen(MindmapShape.BANG, "))", "((");
        }
        if (content.startsWith(")", pos)) {
            return new ShapeOpen(MindmapShape.CLOUD, ")", "(");
        }
        char c = content.charAt(pos);
        if (c == '{') {
            throw new InternalParseException(line, col, "Invalid mindmap shape");
        }
        return null;
    }

    private static String parseShapeLabel(String content, int idEnd, ShapeOpen shapeOpen, int line, int col) {
        int openStart = idEnd;
        int p = openStart + shapeOpen.open().length();
        int lead = skipWs(content, p);
        String label;
        if (lead < content.length() && content.charAt(lead) == '"') {
            Quoted q = parseQuoted(content, lead, line, col);
            label = q.value();
            p = skipWs(content, q.end());
            if (!content.startsWith(shapeOpen.close(), p)) {
                throw new InternalParseException(line, col,
                        "Unterminated mindmap node label: expected closing delimiter");
            }
            p += shapeOpen.close().length();
        } else {
            int close = content.indexOf(shapeOpen.close(), p);
            if (close < 0) {
                throw new InternalParseException(line, col,
                        "Unterminated mindmap node label: expected closing delimiter");
            }
            label = content.substring(p, close).trim();
            p = close + shapeOpen.close().length();
        }
        int after = skipWs(content, p);
        if (after < content.length()) {
            throw new InternalParseException(line, col,
                    "Unexpected text after mindmap node: " + content.substring(after));
        }
        if (label.isEmpty()) {
            throw new InternalParseException(line, col, "Mindmap node label is empty");
        }
        return label;
    }

    private static Quoted parseQuoted(String content, int quotePos, int line, int col) {
        StringBuilder sb = new StringBuilder();
        int i = quotePos + 1;
        while (i < content.length()) {
            char c = content.charAt(i);
            if (c == '\\' && i + 1 < content.length()) {
                char next = content.charAt(i + 1);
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
        throw new InternalParseException(line, col, "Unterminated quoted mindmap node label");
    }

    private static int skipWs(String s, int from) {
        int i = from;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int scanIdEnd(String s) {
        if (s.isEmpty() || !isIdStart(s.charAt(0))) {
            return 0;
        }
        int i = 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (isIdPart(c)) {
                i++;
            } else if ((c == '-' || c == '.') && i + 1 < s.length() && isIdStart(s.charAt(i + 1))) {
                i++;
            } else {
                break;
            }
        }
        return i;
    }

    private static boolean isIdStart(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                || c == '_' || c >= 0x80;
    }

    private static boolean isIdPart(char c) {
        return isIdStart(c);
    }
}
