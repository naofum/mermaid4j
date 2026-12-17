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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * マインドマップのノード。パーサーが構築し、確定後に読み取り専用として扱う。
 */
public final class MindmapNode {

    private final int index;
    private final String id;
    private final String label;
    private final MindmapShape shape;
    private final int line;
    private final int column;
    private int parentIndex = -1;
    private final List<Integer> children = new ArrayList<>();

    MindmapNode(int index, String id, String label, MindmapShape shape, int line, int column) {
        this.index = index;
        this.id = id;
        this.label = label;
        this.shape = shape;
        this.line = line;
        this.column = column;
    }

    public int index() {
        return index;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public MindmapShape shape() {
        return shape;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    /** 親ノードのインデックス（ルートは -1）。 */
    public int parentIndex() {
        return parentIndex;
    }

    /** 子ノードのインデックス（宣言順）。 */
    public List<Integer> children() {
        return Collections.unmodifiableList(children);
    }

    void setParentIndex(int parentIndex) {
        this.parentIndex = parentIndex;
    }

    void addChild(int childIndex) {
        children.add(childIndex);
    }
}
