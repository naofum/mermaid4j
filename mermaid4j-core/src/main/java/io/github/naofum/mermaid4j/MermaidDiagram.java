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
package io.github.naofum.mermaid4j;

import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.raster.PngWriter;
import io.github.naofum.mermaid4j.internal.scene.Scene;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.List;

/**
 * 描画結果。不変かつスレッドセーフである。
 */
public final class MermaidDiagram {

    private final String svg;
    private final int width;
    private final int height;
    private final DiagramType type;
    private final List<RenderWarning> warnings;
    private final Scene scene;
    private final TextMeasurer measurer;

    MermaidDiagram(String svg, int width, int height, DiagramType type, List<RenderWarning> warnings,
                   Scene scene, TextMeasurer measurer) {
        this.svg = svg;
        this.width = width;
        this.height = height;
        this.type = type;
        this.warnings = List.copyOf(warnings);
        this.scene = scene;
        this.measurer = measurer;
    }

    /**
     * 完全な SVG 文書を返す。
     *
     * @return XML 宣言を含む SVG 文字列（末尾は改行）
     */
    public String svg() {
        return svg;
    }

    /**
     * シーンを Java2D でラスタライズして PNG を生成する。呼ぶたびに新しい配列を返す。
     *
     * @param scale 倍率（0.25 以上 4.0 以下の有限値）
     * @return PNG バイト列
     * @throws IllegalArgumentException 倍率が範囲外
     * @throws MermaidRenderException   PNG の寸法が上限を超えた場合や書き出し失敗
     */
    public byte[] png(double scale) {
        if (!Double.isFinite(scale) || scale < Limits.MIN_PNG_SCALE || scale > Limits.MAX_PNG_SCALE) {
            throw new IllegalArgumentException("scale must be between " + Limits.MIN_PNG_SCALE + " and " + Limits.MAX_PNG_SCALE);
        }
        return PngWriter.write(scene, scale, measurer);
    }

    /**
     * 論理幅（CSS px）を返す。SVG の {@code width} 属性と一致する。
     *
     * @return 論理幅
     */
    public int width() {
        return width;
    }

    /**
     * 論理高さ（CSS px）を返す。SVG の {@code height} 属性と一致する。
     *
     * @return 論理高さ
     */
    public int height() {
        return height;
    }

    /**
     * 描画した図の種類を返す。
     *
     * @return 図種
     */
    public DiagramType type() {
        return type;
    }

    /**
     * 描画を止めなかった警告の不変リストを返す。
     *
     * @return 警告（出現順）
     */
    public List<RenderWarning> warnings() {
        return warnings;
    }
}
