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
package io.github.naofum.mermaid4j.internal.gitgraph;

/** GitGraph のコミット図形。 */
public enum GitCommitType {
    /** 通常の円。 */
    NORMAL,
    /** X 印付きの円。 */
    REVERSE,
    /** 矩形。 */
    HIGHLIGHT,
    /** マージコミットの二重円（属性省略時の既定）。 */
    MERGE,
    /** チェリーピックの菱形。 */
    CHERRY_PICK
}
