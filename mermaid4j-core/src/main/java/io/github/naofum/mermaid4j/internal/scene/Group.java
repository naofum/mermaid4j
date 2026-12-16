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
package io.github.naofum.mermaid4j.internal.scene;

import java.util.List;

/**
 * 子要素の並び。{@code assignId} が true のグループには SVG 出力時に ID が付く。
 *
 * @param children 子要素（描画順）
 * @param assignId SVG の id を割り当てるか
 */
public record Group(List<SceneNode> children, boolean assignId) implements SceneNode {

    public Group {
        children = List.copyOf(children);
    }

    public static Group of(SceneNode... nodes) {
        return new Group(List.of(nodes), false);
    }

    public static Group of(List<SceneNode> nodes) {
        return new Group(nodes, false);
    }

    public static Group identified(List<SceneNode> nodes) {
        return new Group(nodes, true);
    }
}
