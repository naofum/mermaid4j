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
package io.github.naofum.mermaid4j.internal.c4;

/**
 * C4 図の関係。
 *
 * @param index         宣言順
 * @param source        始点要素のエイリアス
 * @param target        終点要素のエイリアス
 * @param label         ラベル
 * @param technology    技術（指定なしは null）
 * @param description   説明（指定なしは null）
 * @param bidirectional 両端に矢印を置くなら true
 * @param line          宣言行
 * @param column        宣言列
 */
public record C4Relation(int index, String source, String target, String label, String technology,
                         String description, boolean bidirectional, int line, int column) {
}
