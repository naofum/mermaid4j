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
package io.github.naofum.mermaid4j.internal.config;

import java.util.Locale;

/** フローチャートのエッジ曲線。 */
public enum Curve {
    BASIS("basis"),
    LINEAR("linear"),
    STEP("step"),
    STEP_BEFORE("stepBefore"),
    STEP_AFTER("stepAfter");

    private final String configName;

    Curve(String configName) {
        this.configName = configName;
    }

    public String configName() {
        return configName;
    }

    public static Curve fromName(String name) {
        if (name == null) {
            return null;
        }
        String n = name.trim().toLowerCase(Locale.ROOT);
        for (Curve c : values()) {
            if (c.configName.toLowerCase(Locale.ROOT).equals(n)) {
                return c;
            }
        }
        return null;
    }
}
