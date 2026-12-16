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
package io.github.naofum.mermaid4j.internal.color;

/**
 * RGB 色とアルファ（0〜1）。
 *
 * @param r     赤（0〜255）
 * @param g     緑（0〜255）
 * @param b     青（0〜255）
 * @param alpha アルファ（0〜1）
 */
public record Rgba(int r, int g, int b, double alpha) {

    public Rgba {
        if (r < 0 || r > 255 || g < 0 || g > 255 || b < 0 || b > 255) {
            throw new IllegalArgumentException("RGB out of range");
        }
        if (!Double.isFinite(alpha)) {
            alpha = 1.0;
        }
        alpha = Math.max(0.0, Math.min(1.0, alpha));
    }

    public static Rgba of(int r, int g, int b) {
        return new Rgba(r, g, b, 1.0);
    }

    public static Rgba fromHex(String hex) {
        String s = hex.startsWith("#") ? hex.substring(1) : hex;
        int r = Integer.parseInt(s.substring(0, 2), 16);
        int g = Integer.parseInt(s.substring(2, 4), 16);
        int b = Integer.parseInt(s.substring(4, 6), 16);
        return new Rgba(r, g, b, 1.0);
    }

    /** {@code #rrggbb} 形式。 */
    public String hex() {
        return String.format(java.util.Locale.ROOT, "#%02x%02x%02x", r, g, b);
    }

    /** アルファを乗じた新しい色。 */
    public Rgba multiplyAlpha(double factor) {
        return new Rgba(r, g, b, alpha * factor);
    }

    /** 完全不透明の同じ RGB 色。 */
    public Rgba opaque() {
        return new Rgba(r, g, b, 1.0);
    }
}
