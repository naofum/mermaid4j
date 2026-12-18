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
 * Architecture 図のサービスまたはジャンクション。
 */
public final class ArchitectureNode {

    /** ノード種別。 */
    public enum Kind {
        SERVICE,
        JUNCTION
    }

    private final String id;
    private final Kind kind;
    private final ArchitectureIconSpec icon;
    private final String title;
    private final String parentGroupId;
    private final int line;
    private final int column;

    ArchitectureNode(String id, Kind kind, ArchitectureIconSpec icon, String title, String parentGroupId,
                     int line, int column) {
        this.id = id;
        this.kind = kind;
        this.icon = icon;
        this.title = title;
        this.parentGroupId = parentGroupId;
        this.line = line;
        this.column = column;
    }

    public String id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isService() {
        return kind == Kind.SERVICE;
    }

    /** ジャンクションは null。 */
    public ArchitectureIconSpec icon() {
        return icon;
    }

    /** 未指定時は ID。ジャンクションは null。 */
    public String title() {
        return title;
    }

    /** 直属の親グループ ID（トップレベルは null）。 */
    public String parentGroupId() {
        return parentGroupId;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
