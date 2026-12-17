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
 * Block 図の 1 項目（葉・複合ブロック・space）。
 */
public final class BlockItem {

    /** 項目の種別。 */
    public enum Kind {
        LEAF,
        COMPOSITE,
        SPACE
    }

    private final Kind kind;
    private final String id;
    private final String label;
    private final BlockShape shape;
    private final int width;
    private final int columns;
    private final List<BlockItem> children;
    private final int line;
    private final int column;

    private BlockItem(Kind kind, String id, String label, BlockShape shape, int width, int columns,
                      List<BlockItem> children, int line, int column) {
        this.kind = kind;
        this.id = id;
        this.label = label;
        this.shape = shape;
        this.width = width;
        this.columns = columns;
        this.children = List.copyOf(children);
        this.line = line;
        this.column = column;
    }

    static BlockItem leaf(String id, String label, BlockShape shape, int width, int line, int column) {
        return new BlockItem(Kind.LEAF, id, label, shape, width, 0, List.of(), line, column);
    }

    static BlockItem composite(String id, int width, int columns, List<BlockItem> children, int line, int column) {
        return new BlockItem(Kind.COMPOSITE, id, null, null, width, columns, children, line, column);
    }

    static BlockItem space(int width, int line, int column) {
        return new BlockItem(Kind.SPACE, null, null, null, width, 0, List.of(), line, column);
    }

    public Kind kind() {
        return kind;
    }

    public boolean isLeaf() {
        return kind == Kind.LEAF;
    }

    public boolean isComposite() {
        return kind == Kind.COMPOSITE;
    }

    public boolean isSpace() {
        return kind == Kind.SPACE;
    }

    /** 葉または ID 付き複合ブロックの ID。space と無名複合ブロックは null。 */
    public String id() {
        return id;
    }

    /** 葉のラベル（未指定なら ID）。それ以外は null。 */
    public String label() {
        return label;
    }

    /** 葉の形状。葉以外は null。 */
    public BlockShape shape() {
        return shape;
    }

    /** 親スコープでの列幅（1〜100）。 */
    public int width() {
        return width;
    }

    /** 複合ブロックの内側スコープの列数。葉・space・空の複合では 0。 */
    public int columns() {
        return columns;
    }

    /** 複合ブロックの子（宣言順）。葉・space では空。 */
    public List<BlockItem> children() {
        return children;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
