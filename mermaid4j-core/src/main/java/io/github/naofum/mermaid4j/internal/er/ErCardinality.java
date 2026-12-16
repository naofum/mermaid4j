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

/** ER 関係の端点基数。 */
public enum ErCardinality {
    /** 0 または 1（{@code |o} / {@code o|}）。 */
    ZERO_OR_ONE,
    /** ちょうど 1（{@code ||}）。 */
    ONE,
    /** 0 以上（{@code }o} / {@code o{}）。 */
    ZERO_OR_MANY,
    /** 1 以上（{@code }|} / {@code |{}）。 */
    ONE_OR_MANY
}
