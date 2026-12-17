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

import java.util.List;

/**
 * Treemap 図のノード。
 *
 * @param label    ラベル
 * @param line     宣言行
 * @param column   宣言列
 * @param value    葉の値（セクションは null）
 * @param children 子ノード（葉は空）
 */
public record TreemapNode(String label, int line, int column, Double value, List<TreemapNode> children) {

    public TreemapNode {
        children = List.copyOf(children);
    }

    /** 葉なら true。 */
    public boolean leaf() {
        return value != null;
    }

    /** 葉は値、セクションは子の値の合計。 */
    public double totalValue() {
        if (value != null) {
            return value;
        }
        double sum = 0.0;
        for (TreemapNode child : children) {
            sum += child.totalValue();
        }
        return sum;
    }
}
