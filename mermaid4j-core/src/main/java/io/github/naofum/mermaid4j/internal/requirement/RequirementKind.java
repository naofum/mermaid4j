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
package io.github.naofum.mermaid4j.internal.requirement;

import java.util.Locale;

/** 要件の種別。 */
public enum RequirementKind {
    REQUIREMENT("requirement"),
    FUNCTIONAL_REQUIREMENT("functionalRequirement"),
    INTERFACE_REQUIREMENT("interfaceRequirement"),
    PERFORMANCE_REQUIREMENT("performanceRequirement"),
    PHYSICAL_REQUIREMENT("physicalRequirement"),
    DESIGN_CONSTRAINT("designConstraint");

    private final String displayName;

    RequirementKind(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /** キーワードから種別を引く（大文字小文字を無視）。該当なしは null。 */
    public static RequirementKind fromKeyword(String keyword) {
        String lower = keyword.toLowerCase(Locale.ROOT);
        for (RequirementKind kind : values()) {
            if (kind.displayName.toLowerCase(Locale.ROOT).equals(lower)) {
                return kind;
            }
        }
        return null;
    }
}
