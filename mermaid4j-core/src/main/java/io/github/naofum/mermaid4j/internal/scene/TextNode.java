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

import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.TextBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * 複数行テキスト。行ごとに絶対ベースラインと幅を持つ。
 */
public final class TextNode implements SceneNode {

    /**
     * 1 行分のテキスト。
     *
     * @param text       文字列
     * @param width      計測幅
     * @param baselineY  ベースラインの y 座標
     */
    public record Line(String text, double width, double baselineY) {
        public Line {
            text = text == null ? "" : text;
            if (!Double.isFinite(width) || width < 0 || !Double.isFinite(baselineY)) {
                throw new IllegalArgumentException("Invalid text line");
            }
        }
    }

    private final double anchorX;
    private final Anchor anchor;
    private final List<Line> lines;
    private final String fontFamily;
    private final double fontSize;
    private final boolean bold;
    private final boolean italic;
    private final Fill fill;

    public TextNode(double anchorX, Anchor anchor, List<Line> lines, String fontFamily, double fontSize,
                    boolean bold, boolean italic, Fill fill) {
        if (!Double.isFinite(anchorX) || anchor == null || fontFamily == null || fill == null
                || !Double.isFinite(fontSize) || fontSize <= 0) {
            throw new IllegalArgumentException("Invalid text node");
        }
        this.anchorX = anchorX;
        this.anchor = anchor;
        this.lines = List.copyOf(lines);
        this.fontFamily = fontFamily;
        this.fontSize = fontSize;
        this.bold = bold;
        this.italic = italic;
        this.fill = fill;
    }

    /**
     * 計測済みのテキストブロックから作る。
     *
     * @param anchorX    アンカーの x 座標
     * @param topY       テキストブロックの上端 y 座標
     * @param anchor     水平アンカー
     * @param block      計測結果
     * @param font       フォント指定
     * @param fontFamily SVG に出力する CSS フォントファミリ
     * @param fill       文字の塗り
     * @return テキストノード
     */
    public static TextNode fromBlock(double anchorX, double topY, Anchor anchor, TextBlock block, FontSpec font,
                                     String fontFamily, Fill fill) {
        List<Line> lines = new ArrayList<>(block.lines().size());
        for (int i = 0; i < block.lines().size(); i++) {
            lines.add(new Line(block.lines().get(i), block.metrics().get(i).width(), topY + block.baseline(i)));
        }
        return new TextNode(anchorX, anchor, lines, fontFamily, font.size(), font.bold(), font.italic(), fill);
    }

    public double anchorX() {
        return anchorX;
    }

    public Anchor anchor() {
        return anchor;
    }

    public List<Line> lines() {
        return lines;
    }

    public String fontFamily() {
        return fontFamily;
    }

    public double fontSize() {
        return fontSize;
    }

    public boolean bold() {
        return bold;
    }

    public boolean italic() {
        return italic;
    }

    public Fill fill() {
        return fill;
    }

    public FontSpec fontSpec() {
        return new FontSpec(fontSize, bold, italic);
    }

    /** 行の左端 x 座標。 */
    public double leftX(Line line) {
        return switch (anchor) {
            case START -> anchorX;
            case MIDDLE -> anchorX - line.width() / 2.0;
            case END -> anchorX - line.width();
        };
    }

    /** テキストの左端（全行の最小）。 */
    public double left() {
        double min = Double.POSITIVE_INFINITY;
        for (Line line : lines) {
            min = Math.min(min, leftX(line));
        }
        return min == Double.POSITIVE_INFINITY ? anchorX : min;
    }

    public double right() {
        double max = Double.NEGATIVE_INFINITY;
        for (Line line : lines) {
            max = Math.max(max, leftX(line) + line.width());
        }
        return max == Double.NEGATIVE_INFINITY ? anchorX : max;
    }
}
