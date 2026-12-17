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
package io.github.naofum.mermaid4j.internal.block;

import java.util.List;

/**
 * Block 図の確定モデル。
 */
public final class BlockModel {

    private final List<BlockItem> items;
    private final int columns;
    private final List<BlockLink> links;

    BlockModel(List<BlockItem> items, int columns, List<BlockLink> links) {
        this.items = List.copyOf(items);
        this.columns = columns;
        this.links = List.copyOf(links);
    }

    /** トップレベルの項目（宣言順、space を含む）。 */
    public List<BlockItem> items() {
        return items;
    }

    /** トップレベルスコープの列数。 */
    public int columns() {
        return columns;
    }

    /** 関係（宣言順）。 */
    public List<BlockLink> links() {
        return links;
    }
}
