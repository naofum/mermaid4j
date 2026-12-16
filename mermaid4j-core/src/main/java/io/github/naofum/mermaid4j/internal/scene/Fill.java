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

/**
 * 塗り。実効アルファは {@code color.alpha() * opacity}。
 *
 * @param color   色
 * @param opacity 追加の不透明度（0〜1）
 */
public record Fill(Rgba color, double opacity) {

    public Fill {
        if (color == null) {
            throw new NullPointerException("color");
        }
        if (!Double.isFinite(opacity)) {
            opacity = 1.0;
        }
        opacity = Math.max(0.0, Math.min(1.0, opacity));
    }

    public static Fill of(Rgba color) {
        return new Fill(color, 1.0);
    }

    public static Fill of(Rgba color, double opacity) {
        return new Fill(color, opacity);
    }

    /** 実際に描画に使うアルファ。 */
    public double effectiveAlpha() {
        return Math.max(0.0, Math.min(1.0, color.alpha() * opacity));
    }
}
