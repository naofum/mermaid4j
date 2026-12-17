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
package io.github.naofum.mermaid4j.internal.flowchart;

import io.github.naofum.mermaid4j.internal.style.StyleOverrides;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * フローチャートの確定モデル。
 */
public final class FlowchartModel {

    private final Direction direction;
    private final List<FlowNode> nodes;
    private final List<FlowEdge> edges;
    private final List<FlowSubgraph> subgraphs;
    private final Map<String, StyleOverrides> classDefs;
    private final Map<String, List<String>> nodeClasses;
    private final Map<String, StyleOverrides> nodeInlineStyles;
    private final Map<String, List<String>> subgraphClasses;
    private final Map<String, StyleOverrides> subgraphInlineStyles;
    private final Map<String, List<String>> edgeClasses;
    private final Map<Integer, StyleOverrides> edgeInlineStyles;
    private final StyleOverrides defaultLinkStyle;
    private final Map<Integer, StyleOverrides> linkStyles;
    private final String accTitle;
    private final String accDescr;

    FlowchartModel(Direction direction, List<FlowNode> nodes, List<FlowEdge> edges, List<FlowSubgraph> subgraphs,
                   Map<String, StyleOverrides> classDefs, Map<String, List<String>> nodeClasses,
                   Map<String, StyleOverrides> nodeInlineStyles, Map<String, List<String>> subgraphClasses,
                   Map<String, StyleOverrides> subgraphInlineStyles, Map<String, List<String>> edgeClasses,
                   Map<Integer, StyleOverrides> edgeInlineStyles, StyleOverrides defaultLinkStyle,
                   Map<Integer, StyleOverrides> linkStyles, String accTitle, String accDescr) {
        this.direction = direction;
        this.nodes = List.copyOf(nodes);
        this.edges = List.copyOf(edges);
        this.subgraphs = List.copyOf(subgraphs);
        this.classDefs = copyOverridesMap(classDefs);
        this.nodeClasses = copyClassesMap(nodeClasses);
        this.nodeInlineStyles = copyOverridesMap(nodeInlineStyles);
        this.subgraphClasses = copyClassesMap(subgraphClasses);
        this.subgraphInlineStyles = copyOverridesMap(subgraphInlineStyles);
        this.edgeClasses = copyClassesMap(edgeClasses);
        Map<Integer, StyleOverrides> edgeInline = new LinkedHashMap<>();
        for (Map.Entry<Integer, StyleOverrides> e : edgeInlineStyles.entrySet()) {
            edgeInline.put(e.getKey(), e.getValue().copy());
        }
        this.edgeInlineStyles = Collections.unmodifiableMap(edgeInline);
        this.defaultLinkStyle = defaultLinkStyle == null ? null : defaultLinkStyle.copy();
        Map<Integer, StyleOverrides> links = new LinkedHashMap<>();
        for (Map.Entry<Integer, StyleOverrides> e : linkStyles.entrySet()) {
            links.put(e.getKey(), e.getValue().copy());
        }
        this.linkStyles = Collections.unmodifiableMap(links);
        this.accTitle = accTitle;
        this.accDescr = accDescr;
    }

    private static Map<String, StyleOverrides> copyOverridesMap(Map<String, StyleOverrides> source) {
        Map<String, StyleOverrides> copy = new LinkedHashMap<>();
        for (Map.Entry<String, StyleOverrides> e : source.entrySet()) {
            copy.put(e.getKey(), e.getValue().copy());
        }
        return Collections.unmodifiableMap(copy);
    }

    private static Map<String, List<String>> copyClassesMap(Map<String, List<String>> source) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : source.entrySet()) {
            copy.put(e.getKey(), List.copyOf(e.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    public Direction direction() {
        return direction;
    }

    public List<FlowNode> nodes() {
        return nodes;
    }

    public List<FlowEdge> edges() {
        return edges;
    }

    public List<FlowSubgraph> subgraphs() {
        return subgraphs;
    }

    public Map<String, StyleOverrides> classDefs() {
        return classDefs;
    }

    public Map<String, List<String>> nodeClasses() {
        return nodeClasses;
    }

    public Map<String, StyleOverrides> nodeInlineStyles() {
        return nodeInlineStyles;
    }

    public StyleOverrides defaultLinkStyle() {
        return defaultLinkStyle;
    }

    public Map<Integer, StyleOverrides> linkStyles() {
        return linkStyles;
    }

    public String accTitle() {
        return accTitle;
    }

    public String accDescr() {
        return accDescr;
    }

    public FlowNode node(String id) {
        for (FlowNode n : nodes) {
            if (n.id().equals(id)) {
                return n;
            }
        }
        return null;
    }

    public FlowSubgraph subgraph(String id) {
        for (FlowSubgraph s : subgraphs) {
            if (s.id().equals(id)) {
                return s;
            }
        }
        return null;
    }

    /** すべてのノードに適用するスタイル解決結果。 */
    public StyleOverrides resolveNodeOverrides(FlowNode node) {
        StyleOverrides resolved = new StyleOverrides();
        applyClassOverrides(resolved, nodeClasses.getOrDefault(node.id(), List.of()));
        StyleOverrides inline = nodeInlineStyles.get(node.id());
        if (inline != null) {
            resolved.applyFrom(inline);
        }
        return resolved;
    }

    /** サブグラフに適用するスタイル解決結果。 */
    public StyleOverrides resolveSubgraphOverrides(FlowSubgraph subgraph) {
        StyleOverrides resolved = new StyleOverrides();
        applyClassOverrides(resolved, subgraphClasses.getOrDefault(subgraph.id(), List.of()));
        StyleOverrides inline = subgraphInlineStyles.get(subgraph.id());
        if (inline != null) {
            resolved.applyFrom(inline);
        }
        return resolved;
    }

    /** エッジに適用するスタイル解決結果。 */
    public StyleOverrides resolveEdgeOverrides(int edgeIndex) {
        StyleOverrides resolved = new StyleOverrides();
        if (defaultLinkStyle != null) {
            resolved.applyFrom(defaultLinkStyle);
        }
        if (edgeIndex >= 0 && edgeIndex < edges.size()) {
            String edgeId = edges.get(edgeIndex).id();
            if (edgeId != null) {
                applyClassOverrides(resolved, edgeClasses.getOrDefault(edgeId, List.of()));
            }
        }
        StyleOverrides inline = edgeInlineStyles.get(edgeIndex);
        if (inline != null) {
            resolved.applyFrom(inline);
        }
        StyleOverrides specific = linkStyles.get(edgeIndex);
        if (specific != null) {
            resolved.applyFrom(specific);
        }
        return resolved;
    }

    private void applyClassOverrides(StyleOverrides resolved, List<String> classes) {
        for (String cls : classes) {
            StyleOverrides cd = classDefs.get(cls);
            if (cd != null) {
                resolved.applyFrom(cd);
            }
        }
    }

    List<FlowNode> mutableNodes() {
        return new ArrayList<>(nodes);
    }
}
