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

/**
 * 楕円・円。
 */
public record EllipseNode(double cx, double cy, double rx, double ry, Fill fill, Stroke stroke) implements SceneNode {

    public EllipseNode {
        if (!Double.isFinite(cx) || !Double.isFinite(cy) || !Double.isFinite(rx) || !Double.isFinite(ry)
                || rx < 0 || ry < 0) {
            throw new IllegalArgumentException("Invalid ellipse");
        }
    }
}
