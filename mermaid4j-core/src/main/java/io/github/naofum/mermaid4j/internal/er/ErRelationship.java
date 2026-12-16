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
package io.github.naofum.mermaid4j.internal.er;

/**
 * エンティティ間の関係。
 *
 * @param index           宣言順（0 始まり）
 * @param left            左エンティティ名
 * @param right           右エンティティ名
 * @param leftCardinality 左の基数
 * @param rightCardinality 右の基数
 * @param identifying     true なら識別（実線）、false なら非識別（破線）
 * @param label           ラベル（なければ null）
 * @param line            行
 * @param column          列
 */
public record ErRelationship(int index, String left, String right, ErCardinality leftCardinality,
                             ErCardinality rightCardinality, boolean identifying, String label,
                             int line, int column) {
}
