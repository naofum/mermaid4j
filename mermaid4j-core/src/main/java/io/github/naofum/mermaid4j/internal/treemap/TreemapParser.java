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
package io.github.naofum.mermaid4j.internal.treemap;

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
 * Treemap 図のパーサー。
 */
public final class TreemapParser {

    private TreemapParser() {
    }

    private record Quoted(String value, int end) {
    }

    private static final class Builder {
        final String label;
        final int line;
        final int column;
        final Double value;
        final int indent;
        final List<Builder> children = new ArrayList<>();

        Builder(String label, int line, int column, Double value, int indent) {
            this.label = label;
            this.line = line;
            this.column = column;
            this.value = value;
            this.indent = indent;
        }
    }

    /**
     * 入力を解析する。
     */
    public static TreemapModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'treemap' or 'treemap-beta'");
        }
        SourceLine header = lines.get(headerIdx);
        String headerText = header.text().trim();
        while (headerText.endsWith(";")) {
            headerText = headerText.substring(0, headerText.length() - 1).trim();
        }
        String[] headerTokens = headerText.isEmpty() ? new String[0] : headerText.split("\\s+");
        if (headerTokens.length == 0 || !(headerTokens[0].equalsIgnoreCase("treemap")
                || headerTokens[0].equalsIgnoreCase("treemap-beta"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'treemap' or 'treemap-beta'");
        }
        if (headerTokens.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + headerTokens[0] + ": " + headerTokens[1]);
        }
        List<Builder> roots = new ArrayList<>();
        List<Builder> stack = new ArrayList<>();
        int topLevelIndent = -1;
        int nodeCount = 0;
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
            int lineNo = line.number();
            int column = raw.codePointCount(0, leading) + 1;
            if (content.startsWith(":::") || startsKeyword(content, "classdef") || startsKeyword(content, "style")) {
                throw new InternalParseException(lineNo, column,
                        "Unsupported syntax: treemap styling is not supported");
            }
            if (content.charAt(0) != '"') {
                throw new InternalParseException(lineNo, column,
                        "Invalid treemap node: expected a quoted label");
            }
            Quoted quoted = parseQuoted(content, lineNo, column);
            if (quoted.value().isEmpty()) {
                throw new InternalParseException(lineNo, column, "Treemap label is empty");
            }
            String rest = content.substring(quoted.end()).trim();
            if (rest.startsWith(":::")) {
                throw new InternalParseException(lineNo, column,
                        "Unsupported syntax: treemap styling is not supported");
            }
            Double value = null;
            if (!rest.isEmpty()) {
                if (!rest.startsWith(":")) {
                    throw new InternalParseException(lineNo, column,
                            "Unexpected text after treemap label: " + rest);
                }
                String valueText = rest.substring(1).trim();
                if (valueText.isEmpty()) {
                    throw new InternalParseException(lineNo, column, "Treemap value is missing");
                }
                if (valueText.contains(":::")) {
                    throw new InternalParseException(lineNo, column,
                            "Unsupported syntax: treemap styling is not supported");
                }
                double parsed;
                try {
                    parsed = Double.parseDouble(valueText);
                } catch (NumberFormatException e) {
                    throw new InternalParseException(lineNo, column,
                            "Invalid treemap value: " + valueText);
                }
                if (!Double.isFinite(parsed) || parsed <= 0.0) {
                    throw new InternalParseException(lineNo, column,
                            "Treemap value must be a positive finite number: " + valueText);
                }
                value = parsed;
            }
            if (nodeCount >= Limits.MAX_TREEMAP_NODES) {
                throw new MermaidRenderException("Treemap diagram exceeds maximum node count of "
                        + Limits.MAX_TREEMAP_NODES);
            }
            nodeCount++;
            Builder nb = new Builder(quoted.value(), lineNo, column, value, indent);
            if (roots.isEmpty()) {
                topLevelIndent = indent;
                roots.add(nb);
                stack.add(nb);
                continue;
            }
            while (!stack.isEmpty() && stack.get(stack.size() - 1).indent >= indent) {
                stack.remove(stack.size() - 1);
            }
            if (stack.isEmpty()) {
                if (indent != topLevelIndent) {
                    throw new InternalParseException(lineNo, column, "Invalid treemap indentation");
                }
                roots.add(nb);
                stack.add(nb);
                continue;
            }
            Builder parent = stack.get(stack.size() - 1);
            if (parent.value != null) {
                throw new InternalParseException(lineNo, column, "Treemap leaf cannot have children");
            }
            int depth = stack.size() + 1;
            if (depth > Limits.MAX_TREEMAP_DEPTH) {
                throw new MermaidRenderException("Treemap diagram exceeds maximum depth of "
                        + Limits.MAX_TREEMAP_DEPTH);
            }
            parent.children.add(nb);
            stack.add(nb);
        }
        if (roots.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Treemap has no nodes");
        }
        List<TreemapNode> rootNodes = new ArrayList<>(roots.size());
        for (Builder root : roots) {
            rootNodes.add(build(root));
        }
        return new TreemapModel(rootNodes);
    }

    private static TreemapNode build(Builder builder) {
        if (builder.value == null && builder.children.isEmpty()) {
            throw new InternalParseException(builder.line, builder.column, "Treemap section has no children");
        }
        List<TreemapNode> children = new ArrayList<>(builder.children.size());
        for (Builder child : builder.children) {
            children.add(build(child));
        }
        return new TreemapNode(builder.label, builder.line, builder.column, builder.value, children);
    }

    private static Quoted parseQuoted(String text, int line, int col) {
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
        throw new InternalParseException(line, col, "Unterminated quoted treemap label");
    }

    private static boolean startsKeyword(String content, String keyword) {
        if (!content.regionMatches(true, 0, keyword, 0, keyword.length())) {
            return false;
        }
        if (content.length() == keyword.length()) {
            return true;
        }
        char c = content.charAt(keyword.length());
        return Character.isWhitespace(c) || c == ':';
    }
}
