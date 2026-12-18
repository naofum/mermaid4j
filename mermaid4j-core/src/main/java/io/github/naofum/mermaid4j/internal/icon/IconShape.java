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
package io.github.naofum.mermaid4j.internal.icon;

import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;

import java.util.List;

/**
 * 変換済みのアイコン図形。
 */
record IconShape(Path path, IconPaint fill, double fillOpacity, IconPaint stroke, double strokeOpacity,
                 double strokeWidth, LineCap lineCap, LineJoin lineJoin, List<Double> dash) {

    IconShape {
        if (path == null) {
            throw new NullPointerException("path");
        }
        fill = fill == null ? IconPaint.none() : fill;
        stroke = stroke == null ? IconPaint.none() : stroke;
        fillOpacity = clamp(fillOpacity);
        strokeOpacity = clamp(strokeOpacity);
        if (!Double.isFinite(strokeWidth) || strokeWidth < 0.0) {
            throw new IllegalArgumentException("Invalid stroke width: " + strokeWidth);
        }
        lineCap = lineCap == null ? LineCap.BUTT : lineCap;
        lineJoin = lineJoin == null ? LineJoin.MITER : lineJoin;
        dash = dash == null ? List.of() : List.copyOf(dash);
    }

    private static double clamp(double value) {
        if (!Double.isFinite(value)) {
            return value > 0.0 ? 1.0 : 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }
}
