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
package io.github.naofum.mermaid4j.internal.sankey;

/**
 * Sankey 図のノード。
 *
 * @param name    ノード名
 * @param index   初出順のインデックス
 * @param layer   始点からの最長経路長による層
 * @param line    初出の行番号
 * @param column  初出の列番号
 */
public record SankeyNode(String name, int index, int layer, int line, int column) {
}
