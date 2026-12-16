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
 * エッジの線種と両端の印。
 *
 * @param line  線種
 * @param start 始点側の印
 * @param end   終点側の印
 */
public record EdgeStyle(LineStyle line, Marker start, Marker end) {

    public static EdgeStyle of(LineStyle line, Marker end) {
        return new EdgeStyle(line, Marker.NONE, end);
    }

    public boolean invisible() {
        return line == LineStyle.INVISIBLE;
    }
}
