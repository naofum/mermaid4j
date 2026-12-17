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

/**
 * QuadrantChart のデータ点。
 *
 * @param label       点ラベル
 * @param x           x 座標（0〜1、右が 1）
 * @param y           y 座標（0〜1、上 1）
 * @param className   適用するクラス名（指定なしは null）
 * @param directStyle 直接スタイル（指定なしは {@link QuadrantPointStyle#EMPTY}）
 * @param line        宣言行
 * @param column      宣言列
 */
public record QuadrantPoint(String label, double x, double y, String className,
                            QuadrantPointStyle directStyle, int line, int column) {

    public QuadrantPoint {
        directStyle = directStyle == null ? QuadrantPointStyle.EMPTY : directStyle;
    }
}
