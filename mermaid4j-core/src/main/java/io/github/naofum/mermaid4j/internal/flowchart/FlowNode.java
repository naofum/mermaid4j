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
 * フローチャートのノード。パーサーが構築し、確定後に読み取り専用として扱う。
 */
public final class FlowNode {

    private final String id;
    private final int index;
    private final int line;
    private final int column;
    private String label;
    private Shape shape;
    private String subgraphId;
    private final List<String> classes = new ArrayList<>();

    FlowNode(String id, int index, int line, int column, String label, Shape shape, String subgraphId) {
        this.id = id;
        this.index = index;
        this.line = line;
        this.column = column;
        this.label = label;
        this.shape = shape;
        this.subgraphId = subgraphId;
    }

    public String id() {
        return id;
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

    public String label() {
        return label;
    }

    public Shape shape() {
        return shape;
    }

    public String subgraphId() {
        return subgraphId;
    }

    public List<String> classes() {
        return classes;
    }

    void update(String newLabel, Shape newShape) {
        this.label = newLabel;
        this.shape = newShape;
    }

    void addClass(String className) {
        classes.add(className);
    }

    void setSubgraphId(String subgraphId) {
        this.subgraphId = subgraphId;
    }
}
