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
package io.github.naofum.mermaid4j.internal.classdiagram;

/**
 * クラス間の関係。
 *
 * @param index            宣言順（0 始まり）
 * @param left             左クラス ID
 * @param right            右クラス ID
 * @param leftMarker       左端点のマーカー
 * @param rightMarker      右端点のマーカー
 * @param dashed           破線なら true
 * @param leftMultiplicity 左の多重度（生の文字列、なければ null）
 * @param rightMultiplicity 右の多重度（生の文字列、なければ null）
 * @param label            ラベル（生の文字列、なければ null）
 * @param line             行
 * @param column           列
 */
public record ClassRelation(int index, String left, String right, ClassMarker leftMarker, ClassMarker rightMarker,
                            boolean dashed, String leftMultiplicity, String rightMultiplicity, String label,
                            int line, int column) {
}
