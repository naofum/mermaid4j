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
package io.github.naofum.mermaid4j.internal.preprocess;

import io.github.naofum.mermaid4j.DiagramType;
import io.github.naofum.mermaid4j.UnsupportedDiagramException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 最初の有効行から図種を判定する。
 */
public final class DiagramDetector {

    private static final Pattern KEYWORD = Pattern.compile("^\\s*([A-Za-z][A-Za-z0-9_-]*)");
    private static final Set<String> UNSUPPORTED = Set.of(
            "flowchart-elk", "usecase", "zenuml",
            "eventmodeling", "ishikawa", "wardley", "cynefin", "treeview", "venn-beta");

    private DiagramDetector() {
    }

    /**
     * 図種を判定する。
     */
    public static DiagramType detect(PreprocessedSource source) {
        SourceLine header = firstMeaningfulLine(source);
        if (header == null) {
            throw new InternalParseException(1, 1, "No diagram type found");
        }
        Matcher m = KEYWORD.matcher(header.text());
        if (!m.find()) {
            throw new InternalParseException(header.number(), firstColumn(header.text()),
                    "No diagram type found");
        }
        String keyword = m.group(1);
        String lower = keyword.toLowerCase(Locale.ROOT);
        switch (lower) {
            case "flowchart", "graph":
                return DiagramType.FLOWCHART;
            case "sequencediagram":
                return DiagramType.SEQUENCE;
            case "pie":
                return DiagramType.PIE;
            case "classdiagram", "classdiagram-v2":
                return DiagramType.CLASS;
            case "statediagram", "statediagram-v2":
                return DiagramType.STATE;
            case "erdiagram":
                return DiagramType.ER;
            case "gantt":
                return DiagramType.GANTT;
            case "mindmap":
                return DiagramType.MINDMAP;
            case "journey":
                return DiagramType.JOURNEY;
            case "gitgraph":
                return DiagramType.GITGRAPH;
            case "timeline":
                return DiagramType.TIMELINE;
            case "quadrantchart":
                return DiagramType.QUADRANTCHART;
            case "requirementdiagram":
                return DiagramType.REQUIREMENT;
            case "c4context", "c4container", "c4component", "c4dynamic", "c4deployment":
                return DiagramType.C4;
            case "sankey-beta", "sankey":
                return DiagramType.SANKEY;
            case "xychart-beta", "xychart":
                return DiagramType.XYCHART;
            case "radar-beta", "radar":
                return DiagramType.RADAR;
            case "treemap-beta", "treemap":
                return DiagramType.TREEMAP;
            case "block-beta", "block":
                return DiagramType.BLOCK;
            case "architecture-beta", "architecture":
                return DiagramType.ARCHITECTURE;
            case "packet-beta", "packet":
                return DiagramType.PACKET;
            case "kanban-beta", "kanban":
                return DiagramType.KANBAN;
            default:
                break;
        }
        if (UNSUPPORTED.contains(lower)) {
            throw new UnsupportedDiagramException(keyword);
        }
        throw new InternalParseException(header.number(), firstColumn(header.text()),
                "Unknown diagram type: " + keyword);
    }

    /** 最初の非空行を返す。 */
    public static SourceLine firstMeaningfulLine(PreprocessedSource source) {
        for (SourceLine line : source.lines()) {
            if (!line.text().trim().isEmpty()) {
                return line;
            }
        }
        return null;
    }

    /** 行頭の空白を除いた最初の文字の列（1 始まり）。 */
    public static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }
}
