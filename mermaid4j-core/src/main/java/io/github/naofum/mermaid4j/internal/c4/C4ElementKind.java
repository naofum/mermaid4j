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

/** C4 図の要素マクロ 20 種。 */
public enum C4ElementKind {
    PERSON("Person", C4Category.PERSON, false, false),
    PERSON_EXT("Person_Ext", C4Category.PERSON, true, false),
    SYSTEM("System", C4Category.SYSTEM, false, false),
    SYSTEM_EXT("System_Ext", C4Category.SYSTEM, true, false),
    SYSTEM_DB("SystemDb", C4Category.SYSTEM, false, false),
    SYSTEM_DB_EXT("SystemDb_Ext", C4Category.SYSTEM, true, false),
    SYSTEM_QUEUE("SystemQueue", C4Category.SYSTEM, false, false),
    SYSTEM_QUEUE_EXT("SystemQueue_Ext", C4Category.SYSTEM, true, false),
    CONTAINER("Container", C4Category.CONTAINER, false, true),
    CONTAINER_EXT("Container_Ext", C4Category.CONTAINER, true, true),
    CONTAINER_DB("ContainerDb", C4Category.CONTAINER, false, true),
    CONTAINER_DB_EXT("ContainerDb_Ext", C4Category.CONTAINER, true, true),
    CONTAINER_QUEUE("ContainerQueue", C4Category.CONTAINER, false, true),
    CONTAINER_QUEUE_EXT("ContainerQueue_Ext", C4Category.CONTAINER, true, true),
    COMPONENT("Component", C4Category.COMPONENT, false, true),
    COMPONENT_EXT("Component_Ext", C4Category.COMPONENT, true, true),
    COMPONENT_DB("ComponentDb", C4Category.COMPONENT, false, true),
    COMPONENT_DB_EXT("ComponentDb_Ext", C4Category.COMPONENT, true, true),
    COMPONENT_QUEUE("ComponentQueue", C4Category.COMPONENT, false, true),
    COMPONENT_QUEUE_EXT("ComponentQueue_Ext", C4Category.COMPONENT, true, true);

    private final String displayName;
    private final C4Category category;
    private final boolean external;
    private final boolean hasTechnology;

    C4ElementKind(String displayName, C4Category category, boolean external, boolean hasTechnology) {
        this.displayName = displayName;
        this.category = category;
        this.external = external;
        this.hasTechnology = hasTechnology;
    }

    public String displayName() {
        return displayName;
    }

    public C4Category category() {
        return category;
    }

    public boolean external() {
        return external;
    }

    public int maxArgs() {
        return hasTechnology ? 4 : 3;
    }

    public static C4ElementKind fromKeyword(String keyword) {
        String lower = keyword.toLowerCase(Locale.ROOT);
        for (C4ElementKind kind : values()) {
            if (kind.displayName.toLowerCase(Locale.ROOT).equals(lower)) {
                return kind;
            }
        }
        return null;
    }
}
