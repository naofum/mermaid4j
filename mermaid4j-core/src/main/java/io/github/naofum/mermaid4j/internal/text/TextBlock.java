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
package io.github.naofum.mermaid4j.internal.text;

import java.util.ArrayList;
import java.util.List;

/**
 * 複数行テキストの計測結果。行は同じフォントスタイルで、共通のベースライン間隔を持つ。
 *
 * @param lines     行文字列
 * @param metrics   行ごとの計測結果
 * @param width     最大行幅
 * @param height    全体の高さ
 * @param ascent    最大アセント
 * @param descent   最大ディセント
 * @param lineHeight 行送り
 */
public record TextBlock(List<String> lines, List<TextMetrics> metrics, double width, double height,
                        double ascent, double descent, double lineHeight) {

    public TextBlock {
        lines = List.copyOf(lines);
        metrics = List.copyOf(metrics);
    }

    /**
     * 行のリストを計測する。空リストは空行 1 行として扱う。
     */
    public static TextBlock measure(TextMeasurer measurer, FontSpec font, List<String> inputLines) {
        List<String> lines = new ArrayList<>(inputLines == null || inputLines.isEmpty() ? List.of("") : inputLines);
        List<TextMetrics> metrics = new ArrayList<>(lines.size());
        double maxWidth = 0;
        double maxAscent = 0;
        double maxDescent = 0;
        double lineHeight = 0;
        for (String line : lines) {
            TextMetrics m = measurer.measure(font, line);
            metrics.add(m);
            maxWidth = Math.max(maxWidth, m.width());
            maxAscent = Math.max(maxAscent, m.ascent());
            maxDescent = Math.max(maxDescent, m.descent());
            lineHeight = Math.max(lineHeight, m.lineHeight());
        }
        if (lineHeight <= 0) {
            TextMetrics base = measurer.measure(font, "Mg");
            lineHeight = base.lineHeight();
            maxAscent = Math.max(maxAscent, base.ascent());
            maxDescent = Math.max(maxDescent, base.descent());
        }
        double height = maxAscent + maxDescent + lineHeight * (lines.size() - 1);
        return new TextBlock(lines, metrics, maxWidth, height, maxAscent, maxDescent, lineHeight);
    }

    /** i 行目のベースライン（テキスト上端からの距離）。 */
    public double baseline(int index) {
        return ascent + lineHeight * index;
    }
}
