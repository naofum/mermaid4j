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
    private final StyleOverrides defaultLinkStyle;
    private final Map<Integer, StyleOverrides> linkStyles;

    FlowchartModel(Direction direction, List<FlowNode> nodes, List<FlowEdge> edges, List<FlowSubgraph> subgraphs,
                   Map<String, StyleOverrides> classDefs, Map<String, List<String>> nodeClasses,
                   Map<String, StyleOverrides> nodeInlineStyles, StyleOverrides defaultLinkStyle,
                   Map<Integer, StyleOverrides> linkStyles) {
        this.direction = direction;
        this.nodes = List.copyOf(nodes);
        this.edges = List.copyOf(edges);
        this.subgraphs = List.copyOf(subgraphs);
        Map<String, StyleOverrides> cds = new LinkedHashMap<>();
        for (Map.Entry<String, StyleOverrides> e : classDefs.entrySet()) {
            cds.put(e.getKey(), e.getValue().copy());
        }
        this.classDefs = Collections.unmodifiableMap(cds);
        Map<String, List<String>> ncs = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : nodeClasses.entrySet()) {
            ncs.put(e.getKey(), List.copyOf(e.getValue()));
        }
        this.nodeClasses = Collections.unmodifiableMap(ncs);
        Map<String, StyleOverrides> inline = new LinkedHashMap<>();
        for (Map.Entry<String, StyleOverrides> e : nodeInlineStyles.entrySet()) {
            inline.put(e.getKey(), e.getValue().copy());
        }
        this.nodeInlineStyles = Collections.unmodifiableMap(inline);
        this.defaultLinkStyle = defaultLinkStyle == null ? null : defaultLinkStyle.copy();
        Map<Integer, StyleOverrides> links = new LinkedHashMap<>();
        for (Map.Entry<Integer, StyleOverrides> e : linkStyles.entrySet()) {
            links.put(e.getKey(), e.getValue().copy());
        }
        this.linkStyles = Collections.unmodifiableMap(links);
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

    public FlowNode node(String id) {
        for (FlowNode n : nodes) {
            if (n.id().equals(id)) {
                return n;
            }
        }
        return null;
    }

    /** すべてのノードに適用するスタイル解決結果。 */
    public StyleOverrides resolveNodeOverrides(FlowNode node) {
        StyleOverrides resolved = new StyleOverrides();
        for (String cls : nodeClasses.getOrDefault(node.id(), List.of())) {
            StyleOverrides cd = classDefs.get(cls);
            if (cd != null) {
                resolved.applyFrom(cd);
            }
        }
        StyleOverrides inline = nodeInlineStyles.get(node.id());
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
        StyleOverrides specific = linkStyles.get(edgeIndex);
        if (specific != null) {
            resolved.applyFrom(specific);
        }
        return resolved;
    }

    List<FlowNode> mutableNodes() {
        return new ArrayList<>(nodes);
    }
}
