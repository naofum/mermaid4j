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
 * Architecture 図のグループ。
 */
public final class ArchitectureGroup {

    private final String id;
    private final ArchitectureIconSpec icon;
    private final String title;
    private final String parentId;
    private final int line;
    private final int column;

    ArchitectureGroup(String id, ArchitectureIconSpec icon, String title, String parentId, int line, int column) {
        this.id = id;
        this.icon = icon;
        this.title = title;
        this.parentId = parentId;
        this.line = line;
        this.column = column;
    }

    public String id() {
        return id;
    }

    public ArchitectureIconSpec icon() {
        return icon;
    }

    /** 未指定時は ID。 */
    public String title() {
        return title;
    }

    /** 親グループ ID（トップレベルは null）。 */
    public String parentId() {
        return parentId;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
