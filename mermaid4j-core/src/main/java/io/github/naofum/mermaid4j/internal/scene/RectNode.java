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
 * 矩形（角丸を含む）。
 */
public record RectNode(double x, double y, double width, double height, double rx, double ry,
                       Fill fill, Stroke stroke) implements SceneNode {

    public RectNode {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(width) || !Double.isFinite(height)
                || width < 0 || height < 0) {
            throw new IllegalArgumentException("Invalid rectangle");
        }
        rx = Math.max(0.0, rx);
        ry = Math.max(0.0, ry);
    }

    public static RectNode plain(double x, double y, double width, double height, Fill fill, Stroke stroke) {
        return new RectNode(x, y, width, height, 0.0, 0.0, fill, stroke);
    }

    public static RectNode rounded(double x, double y, double width, double height, double radius,
                                   Fill fill, Stroke stroke) {
        return new RectNode(x, y, width, height, radius, radius, fill, stroke);
    }
}
