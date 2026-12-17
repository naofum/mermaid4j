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

import java.util.List;

/**
 * マインドマップの確定モデル。
 */
public final class MindmapModel {

    private final int rootIndex;
    private final List<MindmapNode> nodes;

    MindmapModel(int rootIndex, List<MindmapNode> nodes) {
        this.rootIndex = rootIndex;
        this.nodes = List.copyOf(nodes);
    }

    public int rootIndex() {
        return rootIndex;
    }

    public List<MindmapNode> nodes() {
        return nodes;
    }

    public MindmapNode node(int index) {
        return nodes.get(index);
    }

    public MindmapNode root() {
        return nodes.get(rootIndex);
    }
}
