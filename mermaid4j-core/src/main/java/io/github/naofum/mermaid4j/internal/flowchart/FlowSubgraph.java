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
package io.github.naofum.mermaid4j.internal.flowchart;

import java.util.ArrayList;
import java.util.List;

/**
 * フローチャートのサブグラフ。パーサーが構築し、確定後に読み取り専用として扱う。
 */
public final class FlowSubgraph {

    private final String id;
    private final String title;
    private final int index;
    private final int line;
    private final int column;
    private final String parentId;
    private Direction direction;
    private final List<String> classes = new ArrayList<>();

    FlowSubgraph(String id, String title, int index, int line, int column, String parentId) {
        this.id = id;
        this.title = title;
        this.index = index;
        this.line = line;
        this.column = column;
        this.parentId = parentId;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public int index() {
        return index;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    /** 親サブグラフ ID（トップレベルは null）。 */
    public String parentId() {
        return parentId;
    }

    /** サブグラフ内で指定した方向（未指定は null）。 */
    public Direction direction() {
        return direction;
    }

    public List<String> classes() {
        return classes;
    }

    void setDirection(Direction direction) {
        this.direction = direction;
    }

    void addClass(String className) {
        classes.add(className);
    }
}
