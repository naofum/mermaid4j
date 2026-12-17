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

/** C4 図の境界マクロ。 */
public enum C4BoundaryKind {
    BOUNDARY("Boundary", false, 3),
    ENTERPRISE_BOUNDARY("Enterprise_Boundary", false, 2),
    SYSTEM_BOUNDARY("System_Boundary", false, 2),
    CONTAINER_BOUNDARY("Container_Boundary", false, 2),
    DEPLOYMENT_NODE("Deployment_Node", true, 4),
    NODE("Node", true, 4),
    NODE_L("Node_L", true, 4),
    NODE_R("Node_R", true, 4);

    private final String displayName;
    private final boolean deploymentNode;
    private final int maxArgs;

    C4BoundaryKind(String displayName, boolean deploymentNode, int maxArgs) {
        this.displayName = displayName;
        this.deploymentNode = deploymentNode;
        this.maxArgs = maxArgs;
    }

    public String displayName() {
        return displayName;
    }

    public boolean deploymentNode() {
        return deploymentNode;
    }

    public int maxArgs() {
        return maxArgs;
    }

    public static C4BoundaryKind fromKeyword(String keyword) {
        String lower = keyword.toLowerCase(Locale.ROOT);
        for (C4BoundaryKind kind : values()) {
            if (kind.displayName.toLowerCase(Locale.ROOT).equals(lower)) {
                return kind;
            }
        }
        return null;
    }
}
