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

import java.util.List;

/**
 * Sankey 図の確定モデル。
 */
public final class SankeyModel {

    private final List<SankeyNode> nodes;
    private final List<SankeyLink> links;

    SankeyModel(List<SankeyNode> nodes, List<SankeyLink> links) {
        this.nodes = List.copyOf(nodes);
        this.links = List.copyOf(links);
    }

    /** 初出順のノード。 */
    public List<SankeyNode> nodes() {
        return nodes;
    }

    /** 宣言順のリンク。 */
    public List<SankeyLink> links() {
        return links;
    }
}
