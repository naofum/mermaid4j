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
package io.github.naofum.mermaid4j.internal.requirement;

import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;

import java.util.List;

/**
 * 要件図の確定モデル。
 */
public final class RequirementModel {

    private final LayoutDirection direction;
    private final List<RequirementNode> nodes;
    private final List<RequirementRelation> relationships;

    RequirementModel(LayoutDirection direction, List<RequirementNode> nodes, List<RequirementRelation> relationships) {
        this.direction = direction;
        this.nodes = List.copyOf(nodes);
        this.relationships = List.copyOf(relationships);
    }

    public LayoutDirection direction() {
        return direction;
    }

    /** 要件・要素ノード（宣言順）。 */
    public List<RequirementNode> nodes() {
        return nodes;
    }

    public List<RequirementRelation> relationships() {
        return relationships;
    }
}
