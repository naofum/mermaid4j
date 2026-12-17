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
package io.github.naofum.mermaid4j.internal.sankey;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sankey 図のパーサー。
 */
public final class SankeyParser {

    private SankeyParser() {
    }

    private record PendingLink(int source, int target, double value, int line, int column) {
    }

    /**
     * 入力を解析する。
     */
    public static SankeyModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'sankey' or 'sankey-beta'");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !(toks[0].equalsIgnoreCase("sankey")
                || toks[0].equalsIgnoreCase("sankey-beta"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'sankey' or 'sankey-beta'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + toks[0] + ": " + toks[1]);
        }
        Map<String, Integer> nodeIndex = new LinkedHashMap<>();
        List<String> nodeNames = new ArrayList<>();
        List<Integer> nodeLines = new ArrayList<>();
        List<Integer> nodeCols = new ArrayList<>();
        List<PendingLink> pending = new ArrayList<>();
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine first = lines.get(i);
            String raw = first.text();
            if (raw.trim().isEmpty()) {
                continue;
            }
            int lineNo = first.number();
            int col = firstColumn(raw);
            StringBuilder record = new StringBuilder(raw);
            int end = i;
            while (hasOddQuoteCount(record)) {
                if (end + 1 >= lines.size()) {
                    throw new InternalParseException(lineNo, col, "Unterminated quoted Sankey field");
                }
                end++;
                record.append('\n').append(lines.get(end).text());
            }
            i = end;
            List<String> fields = parseCsvRecord(record.toString(), lineNo, col);
            if (fields.size() != 3) {
                throw new InternalParseException(lineNo, col,
                        "Sankey row must have exactly 3 fields: source, target, value");
            }
            String sourceName = fields.get(0).trim();
            String targetName = fields.get(1).trim();
            String valueText = fields.get(2).trim();
            if (sourceName.isEmpty()) {
                throw new InternalParseException(lineNo, col, "Sankey source node name is empty");
            }
            if (targetName.isEmpty()) {
                throw new InternalParseException(lineNo, col, "Sankey target node name is empty");
            }
            if (valueText.isEmpty()) {
                throw new InternalParseException(lineNo, col, "Sankey value is missing");
            }
            double value;
            try {
                value = Double.parseDouble(valueText);
            } catch (NumberFormatException e) {
                throw new InternalParseException(lineNo, col, "Invalid Sankey value: " + valueText);
            }
            if (!Double.isFinite(value) || value <= 0.0) {
                throw new InternalParseException(lineNo, col,
                        "Sankey value must be a positive finite number: " + valueText);
            }
            if (sourceName.equals(targetName)) {
                throw new InternalParseException(lineNo, col,
                        "Sankey link cannot connect a node to itself: " + sourceName);
            }
            int sourceIdx = nodeIndex(sourceName, nodeIndex, nodeNames, nodeLines, nodeCols, lineNo, col);
            int targetIdx = nodeIndex(targetName, nodeIndex, nodeNames, nodeLines, nodeCols, lineNo, col);
            if (pending.size() >= Limits.MAX_SANKEY_LINKS) {
                throw new MermaidRenderException("Sankey diagram exceeds maximum link count of "
                        + Limits.MAX_SANKEY_LINKS);
            }
            pending.add(new PendingLink(sourceIdx, targetIdx, value, lineNo, col));
        }
        if (pending.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Sankey diagram has no links");
        }
        int n = nodeNames.size();
        List<List<Integer>> outgoing = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            outgoing.add(new ArrayList<>());
        }
        int[] indegree = new int[n];
        for (int i = 0; i < pending.size(); i++) {
            PendingLink link = pending.get(i);
            outgoing.get(link.source).add(i);
            indegree[link.target]++;
        }
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            if (indegree[i] == 0) {
                queue.add(i);
            }
        }
        int[] layers = new int[n];
        int processed = 0;
        while (!queue.isEmpty()) {
            int u = queue.poll();
            processed++;
            for (int linkIdx : outgoing.get(u)) {
                PendingLink link = pending.get(linkIdx);
                layers[link.target] = Math.max(layers[link.target], layers[u] + 1);
                if (--indegree[link.target] == 0) {
                    queue.add(link.target);
                }
            }
        }
        if (processed != n) {
            PendingLink cycleLink = pending.get(0);
            for (PendingLink link : pending) {
                if (indegree[link.source] > 0 && indegree[link.target] > 0) {
                    cycleLink = link;
                    break;
                }
            }
            throw new InternalParseException(cycleLink.line, cycleLink.column,
                    "Sankey diagram contains a cycle");
        }
        List<SankeyNode> nodes = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            nodes.add(new SankeyNode(nodeNames.get(i), i, layers[i], nodeLines.get(i), nodeCols.get(i)));
        }
        List<SankeyLink> links = new ArrayList<>(pending.size());
        for (PendingLink link : pending) {
            links.add(new SankeyLink(nodeNames.get(link.source), nodeNames.get(link.target),
                    link.value, link.line, link.column));
        }
        return new SankeyModel(nodes, links);
    }

    private static int nodeIndex(String name, Map<String, Integer> nodeIndex, List<String> names,
                                 List<Integer> lines, List<Integer> cols, int line, int col) {
        Integer existing = nodeIndex.get(name);
        if (existing != null) {
            return existing;
        }
        if (nodeIndex.size() >= Limits.MAX_SANKEY_NODES) {
            throw new MermaidRenderException("Sankey diagram exceeds maximum node count of "
                    + Limits.MAX_SANKEY_NODES);
        }
        int idx = names.size();
        nodeIndex.put(name, idx);
        names.add(name);
        lines.add(line);
        cols.add(col);
        return idx;
    }

    private static boolean hasOddQuoteCount(CharSequence text) {
        int quotes = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '"') {
                quotes++;
            }
        }
        return (quotes & 1) != 0;
    }

    private static List<String> parseCsvRecord(String raw, int line, int col) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean closed = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < raw.length() && raw.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                        closed = true;
                    }
                } else {
                    field.append(c);
                }
                continue;
            }
            if (closed) {
                if (c == ',') {
                    fields.add(field.toString());
                    field.setLength(0);
                    closed = false;
                } else if (!Character.isWhitespace(c)) {
                    throw new InternalParseException(line, col,
                            "Unexpected character after closing quote in Sankey field");
                }
                continue;
            }
            if (c == '"') {
                if (!field.toString().trim().isEmpty()) {
                    throw new InternalParseException(line, col, "Unexpected quote in unquoted Sankey field");
                }
                field.setLength(0);
                inQuotes = true;
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        if (inQuotes) {
            throw new InternalParseException(line, col, "Unterminated quoted Sankey field");
        }
        fields.add(field.toString());
        return fields;
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }
}
