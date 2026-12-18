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

import io.github.naofum.mermaid4j.internal.color.Rgba;

/**
 * SVG の塗りまたは線の色指定。
 */
record IconPaint(boolean present, boolean currentColor, Rgba color) {

    static IconPaint none() {
        return new IconPaint(false, false, new Rgba(0, 0, 0, 1.0));
    }

    static IconPaint current() {
        return new IconPaint(true, true, new Rgba(0, 0, 0, 1.0));
    }

    static IconPaint solid(Rgba color) {
        if (color == null) {
            throw new NullPointerException("color");
        }
        return new IconPaint(true, false, color);
    }

    Rgba resolve(Rgba accent) {
        if (!present) {
            return null;
        }
        return currentColor ? accent : color;
    }
}
