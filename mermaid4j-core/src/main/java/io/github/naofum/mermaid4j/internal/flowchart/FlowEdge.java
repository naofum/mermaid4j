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
package io.github.naofum.mermaid4j.internal.flowchart;

/**
 * フローチャートのエッジ。
 *
 * @param index     宣言順（0 始まり）
 * @param id        エッジ ID（なければ null）
 * @param from      始点ノードまたはサブグラフ ID
 * @param to        終点ノードまたはサブグラフ ID
 * @param style     線種と印
 * @param minLength 層間の最小長（1〜10）
 * @param label     ラベル（なければ null）
 * @param line      宣言行
 * @param column    宣言列
 */
public record FlowEdge(int index, String id, String from, String to, EdgeStyle style, int minLength,
                       String label, int line, int column) {
}
