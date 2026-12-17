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

import java.util.List;

/**
 * Architecture 図の確定モデル。
 */
public final class ArchitectureModel {

    private final List<ArchitectureGroup> groups;
    private final List<ArchitectureNode> nodes;
    private final List<ArchitectureEdge> edges;

    ArchitectureModel(List<ArchitectureGroup> groups, List<ArchitectureNode> nodes,
                      List<ArchitectureEdge> edges) {
        this.groups = List.copyOf(groups);
        this.nodes = List.copyOf(nodes);
        this.edges = List.copyOf(edges);
    }

    /** グループ（宣言順）。 */
    public List<ArchitectureGroup> groups() {
        return groups;
    }

    /** サービス・ジャンクション（宣言順）。 */
    public List<ArchitectureNode> nodes() {
        return nodes;
    }

    /** 辺（宣言順）。 */
    public List<ArchitectureEdge> edges() {
        return edges;
    }
}
