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
package io.github.naofum.mermaid4j.internal.classdiagram;

import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * クラス図の確定モデル。
 */
public final class ClassModel {

    private final LayoutDirection direction;
    private final List<ClassDef> classes;
    private final List<ClassRelation> relations;
    private final Map<String, ClassDef> byId;

    ClassModel(LayoutDirection direction, List<ClassDef> classes, List<ClassRelation> relations) {
        this.direction = direction;
        this.classes = List.copyOf(classes);
        this.relations = List.copyOf(relations);
        Map<String, ClassDef> map = new LinkedHashMap<>();
        for (ClassDef c : this.classes) {
            map.put(c.id(), c);
        }
        this.byId = Map.copyOf(map);
    }

    public LayoutDirection direction() {
        return direction;
    }

    public List<ClassDef> classes() {
        return classes;
    }

    public List<ClassRelation> relations() {
        return relations;
    }

    public ClassDef classDef(String id) {
        return byId.get(id);
    }
}
