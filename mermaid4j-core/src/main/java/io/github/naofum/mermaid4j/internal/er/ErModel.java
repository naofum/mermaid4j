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
package io.github.naofum.mermaid4j.internal.er;

import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ER 図の確定モデル。
 */
public final class ErModel {

    private final LayoutDirection direction;
    private final List<ErEntity> entities;
    private final List<ErRelationship> relationships;
    private final Map<String, ErEntity> byId;

    ErModel(LayoutDirection direction, List<ErEntity> entities, List<ErRelationship> relationships) {
        this.direction = direction;
        this.entities = List.copyOf(entities);
        this.relationships = List.copyOf(relationships);
        Map<String, ErEntity> map = new LinkedHashMap<>();
        for (ErEntity entity : this.entities) {
            map.put(entity.id(), entity);
        }
        this.byId = Map.copyOf(map);
    }

    public LayoutDirection direction() {
        return direction;
    }

    public List<ErEntity> entities() {
        return entities;
    }

    public List<ErRelationship> relationships() {
        return relationships;
    }

    public ErEntity entity(String id) {
        return byId.get(id);
    }
}
