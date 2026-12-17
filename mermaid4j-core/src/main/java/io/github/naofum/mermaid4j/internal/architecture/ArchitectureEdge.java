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

/**
 * Architecture 図の辺。
 */
public final class ArchitectureEdge {

    private final String sourceId;
    private final String targetId;
    private final ArchitectureSide sourceSide;
    private final ArchitectureSide targetSide;
    private final boolean sourceArrow;
    private final boolean targetArrow;
    private final boolean sourceGroup;
    private final boolean targetGroup;
    private final int line;
    private final int column;

    ArchitectureEdge(String sourceId, String targetId, ArchitectureSide sourceSide, ArchitectureSide targetSide,
                     boolean sourceArrow, boolean targetArrow, boolean sourceGroup, boolean targetGroup,
                     int line, int column) {
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.sourceSide = sourceSide;
        this.targetSide = targetSide;
        this.sourceArrow = sourceArrow;
        this.targetArrow = targetArrow;
        this.sourceGroup = sourceGroup;
        this.targetGroup = targetGroup;
        this.line = line;
        this.column = column;
    }

    public String sourceId() {
        return sourceId;
    }

    public String targetId() {
        return targetId;
    }

    public ArchitectureSide sourceSide() {
        return sourceSide;
    }

    public ArchitectureSide targetSide() {
        return targetSide;
    }

    /** 始点側（`<`）に矢印があるか。 */
    public boolean sourceArrow() {
        return sourceArrow;
    }

    /** 終点側（`>`）に矢印があるか。 */
    public boolean targetArrow() {
        return targetArrow;
    }

    /** 始点に `{group}` が付いているか（直接の親グループ境界を端点にする）。 */
    public boolean sourceGroup() {
        return sourceGroup;
    }

    /** 終点に `{group}` が付いているか。 */
    public boolean targetGroup() {
        return targetGroup;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
