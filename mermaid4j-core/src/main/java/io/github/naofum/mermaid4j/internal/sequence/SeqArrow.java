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
package io.github.naofum.mermaid4j.internal.sequence;

import java.util.List;

/** シーケンス図のメッセージ矢印。 */
public enum SeqArrow {
    SOLID_NONE("->", false, SeqEnd.NONE),
    DOTTED_NONE("-->", true, SeqEnd.NONE),
    SOLID_ARROW("->>", false, SeqEnd.ARROW),
    DOTTED_ARROW("-->>", true, SeqEnd.ARROW),
    SOLID_CROSS("-x", false, SeqEnd.CROSS),
    DOTTED_CROSS("--x", true, SeqEnd.CROSS),
    SOLID_OPEN("-)", false, SeqEnd.OPEN),
    DOTTED_OPEN("--)", true, SeqEnd.OPEN);

    public static final List<SeqArrow> LONGEST_FIRST = List.of(
            DOTTED_ARROW, SOLID_ARROW, DOTTED_CROSS, SOLID_CROSS, DOTTED_OPEN, SOLID_OPEN, DOTTED_NONE, SOLID_NONE);

    private final String token;
    private final boolean dotted;
    private final SeqEnd end;

    SeqArrow(String token, boolean dotted, SeqEnd end) {
        this.token = token;
        this.dotted = dotted;
        this.end = end;
    }

    public String token() {
        return token;
    }

    public boolean dotted() {
        return dotted;
    }

    public SeqEnd end() {
        return end;
    }
}
