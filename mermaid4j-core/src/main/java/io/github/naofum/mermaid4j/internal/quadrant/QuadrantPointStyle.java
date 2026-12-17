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
package io.github.naofum.mermaid4j.internal.quadrant;

import io.github.naofum.mermaid4j.internal.color.Rgba;

/**
 * データ点のスタイル上書き。null のフィールドは未指定を表す。
 */
public final class QuadrantPointStyle {

    public static final QuadrantPointStyle EMPTY = new QuadrantPointStyle(null, null, null, null);

    private final Rgba fill;
    private final Double radius;
    private final Rgba strokeColor;
    private final Double strokeWidth;

    public QuadrantPointStyle(Rgba fill, Double radius, Rgba strokeColor, Double strokeWidth) {
        this.fill = fill;
        this.radius = radius;
        this.strokeColor = strokeColor;
        this.strokeWidth = strokeWidth;
    }

    /** 塗り色（`color` から）。未指定は null。 */
    public Rgba fill() {
        return fill;
    }

    /** 半径。未指定は null。 */
    public Double radius() {
        return radius;
    }

    /** 枠線色（`stroke-color`）。未指定は null。 */
    public Rgba strokeColor() {
        return strokeColor;
    }

    /** 枠線幅（`stroke-width`）。未指定は null。 */
    public Double strokeWidth() {
        return strokeWidth;
    }

    /** overlay で指定されている項目だけを上書きした新しいスタイルを返す。 */
    public QuadrantPointStyle overriddenBy(QuadrantPointStyle overlay) {
        if (overlay == null) {
            return this;
        }
        return new QuadrantPointStyle(
                overlay.fill != null ? overlay.fill : fill,
                overlay.radius != null ? overlay.radius : radius,
                overlay.strokeColor != null ? overlay.strokeColor : strokeColor,
                overlay.strokeWidth != null ? overlay.strokeWidth : strokeWidth);
    }
}
