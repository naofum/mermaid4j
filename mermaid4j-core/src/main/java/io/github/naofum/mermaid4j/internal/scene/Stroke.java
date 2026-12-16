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

import io.github.naofum.mermaid4j.internal.color.Rgba;

import java.util.List;

/**
 * 線のスタイル。
 *
 * @param color   色
 * @param opacity 追加の不透明度（0〜1）
 * @param width   線幅
 * @param dash    破線パターン（空なら実線）
 * @param cap     線端
 * @param join    線結合
 */
public record Stroke(Rgba color, double opacity, double width, List<Double> dash, LineCap cap, LineJoin join) {

    public Stroke {
        if (color == null) {
            throw new NullPointerException("color");
        }
        if (!Double.isFinite(opacity)) {
            opacity = 1.0;
        }
        opacity = Math.max(0.0, Math.min(1.0, opacity));
        if (!Double.isFinite(width) || width < 0) {
            throw new IllegalArgumentException("Invalid stroke width: " + width);
        }
        dash = dash == null ? List.of() : List.copyOf(dash);
        cap = cap == null ? LineCap.BUTT : cap;
        join = join == null ? LineJoin.MITER : join;
    }

    public static Stroke of(Rgba color, double width) {
        return new Stroke(color, 1.0, width, List.of(), LineCap.ROUND, LineJoin.ROUND);
    }

    public static Stroke of(Rgba color, double width, List<Double> dash) {
        return new Stroke(color, 1.0, width, dash, LineCap.ROUND, LineJoin.ROUND);
    }

    public double effectiveAlpha() {
        return Math.max(0.0, Math.min(1.0, color.alpha() * opacity));
    }

    public Stroke withWidth(double newWidth) {
        return new Stroke(color, opacity, newWidth, dash, cap, join);
    }

    public Stroke withOpacity(double newOpacity) {
        return new Stroke(color, newOpacity, width, dash, cap, join);
    }

    public Stroke withColor(Rgba newColor) {
        return new Stroke(newColor, opacity, width, dash, cap, join);
    }

    public Stroke withDash(List<Double> newDash) {
        return new Stroke(color, opacity, width, newDash, cap, join);
    }
}
