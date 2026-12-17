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

/**
 * Block 図の関係（矢印・線・ラベル付き矢印）。
 */
public final class BlockLink {

    /** リンクの種類。 */
    public enum Kind {
        ARROW,
        LINE
    }

    private final String sourceId;
    private final String targetId;
    private final String label;
    private final Kind kind;
    private final int line;
    private final int column;

    BlockLink(String sourceId, String targetId, String label, Kind kind, int line, int column) {
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.label = label;
        this.kind = kind;
        this.line = line;
        this.column = column;
    }

    public String sourceId() {
        return sourceId;
    }

    public String targetId() {
        return targetId;
    }

    /** ラベル（未指定なら null）。 */
    public String label() {
        return label;
    }

    public Kind kind() {
        return kind;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
