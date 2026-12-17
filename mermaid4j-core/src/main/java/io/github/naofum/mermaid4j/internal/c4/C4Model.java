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
package io.github.naofum.mermaid4j.internal.c4;

import java.util.ArrayList;
import java.util.List;

/**
 * C4 図の確定モデル。
 */
public final class C4Model {

    private final C4DiagramKind kind;
    private final String title;
    private final List<C4Item> items;
    private final List<C4Element> elements;
    private final List<C4Boundary> boundaries;
    private final List<C4Relation> relationships;

    C4Model(C4DiagramKind kind, String title, List<C4Item> items, List<C4Relation> relationships) {
        this.kind = kind;
        this.title = title;
        this.items = List.copyOf(items);
        List<C4Element> els = new ArrayList<>();
        List<C4Boundary> bds = new ArrayList<>();
        for (C4Item item : this.items) {
            if (item instanceof C4Element e) {
                els.add(e);
            } else if (item instanceof C4Boundary b) {
                bds.add(b);
            }
        }
        this.elements = List.copyOf(els);
        this.boundaries = List.copyOf(bds);
        this.relationships = List.copyOf(relationships);
    }

    public C4DiagramKind kind() {
        return kind;
    }

    public String title() {
        return title;
    }

    public List<C4Item> items() {
        return items;
    }

    public List<C4Element> elements() {
        return elements;
    }

    public List<C4Boundary> boundaries() {
        return boundaries;
    }

    public List<C4Relation> relationships() {
        return relationships;
    }
}
