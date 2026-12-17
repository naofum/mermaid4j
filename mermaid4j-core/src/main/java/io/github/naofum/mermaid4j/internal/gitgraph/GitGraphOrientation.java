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

/** GitGraph の向き。 */
public enum GitGraphOrientation {
    /** コミットは左から右、ブランチは上から下。 */
    LR,
    /** コミットは上から下、ブランチは左から右。 */
    TB,
    /** コミットは下から上、ブランチは左から右。 */
    BT;

    public boolean horizontal() {
        return this == LR;
    }
}
