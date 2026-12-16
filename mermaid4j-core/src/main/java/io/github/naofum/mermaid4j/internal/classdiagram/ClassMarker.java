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

/** クラス関係の端点マーカー。 */
public enum ClassMarker {
    NONE,
    /** 空心三角（継承・実現）。 */
    TRIANGLE_HOLLOW,
    /** 塗りつぶし菱形（コンポジション）。 */
    DIAMOND_FILLED,
    /** 空心菱形（集約）。 */
    DIAMOND_HOLLOW,
    /** 開いた矢印（関連・依存）。 */
    ARROW_OPEN
}
