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
package io.github.naofum.mermaid4j.internal.kanban;

import java.util.List;

/**
 * Kanban 図のタスク。
 */
public final class KanbanTask {

    private final String id;
    private final String title;
    private final List<KanbanMetadata> metadata;
    private final int line;
    private final int column;

    KanbanTask(String id, String title, List<KanbanMetadata> metadata, int line, int column) {
        this.id = id;
        this.title = title;
        this.metadata = List.copyOf(metadata);
        this.line = line;
        this.column = column;
    }

    /** 任意の ID（省略時は null）。 */
    public String id() {
        return id;
    }

    /** 正規化前の説明。 */
    public String title() {
        return title;
    }

    /** メタデータ（宣言順）。 */
    public List<KanbanMetadata> metadata() {
        return metadata;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}
