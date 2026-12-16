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

import java.util.Locale;

/** フローチャートの方向。 */
public enum Direction {
    TB,
    BT,
    LR,
    RL;

    public static Direction parse(String text) {
        if (text == null) {
            return null;
        }
        String s = text.trim().toUpperCase(Locale.ROOT);
        if (s.equals("TD")) {
            return TB;
        }
        for (Direction d : values()) {
            if (d.name().equals(s)) {
                return d;
            }
        }
        return null;
    }

    public boolean horizontal() {
        return this == LR || this == RL;
    }
}
