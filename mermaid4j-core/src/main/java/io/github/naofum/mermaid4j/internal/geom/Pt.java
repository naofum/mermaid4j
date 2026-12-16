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
package io.github.naofum.mermaid4j.internal.geom;

/**
 * 2 次元の点。
 *
 * @param x x 座標
 * @param y y 座標
 */
public record Pt(double x, double y) {

    public Pt {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Non-finite point");
        }
    }

    public Pt plus(double dx, double dy) {
        return new Pt(x + dx, y + dy);
    }

    public Pt minus(Pt other) {
        return new Pt(x - other.x, y - other.y);
    }

    public Pt scale(double s) {
        return new Pt(x * s, y * s);
    }

    public double distanceTo(Pt other) {
        return Math.hypot(x - other.x, y - other.y);
    }
}
