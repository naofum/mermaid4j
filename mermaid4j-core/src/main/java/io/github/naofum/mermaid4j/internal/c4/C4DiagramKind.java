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

import java.util.Locale;

/** C4 図のヘッダー種別。 */
public enum C4DiagramKind {
    CONTEXT("C4Context"),
    CONTAINER("C4Container"),
    COMPONENT("C4Component"),
    DYNAMIC("C4Dynamic"),
    DEPLOYMENT("C4Deployment");

    private final String displayName;

    C4DiagramKind(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static C4DiagramKind fromKeyword(String keyword) {
        String lower = keyword.toLowerCase(Locale.ROOT);
        for (C4DiagramKind kind : values()) {
            if (kind.displayName.toLowerCase(Locale.ROOT).equals(lower)) {
                return kind;
            }
        }
        return null;
    }
}
