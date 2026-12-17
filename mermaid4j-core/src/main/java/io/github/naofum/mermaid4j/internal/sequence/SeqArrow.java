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
    SOLID_NONE("->", false, SeqEnd.NONE, SeqEnd.NONE),
    DOTTED_NONE("-->", true, SeqEnd.NONE, SeqEnd.NONE),
    SOLID_ARROW("->>", false, SeqEnd.NONE, SeqEnd.ARROW),
    DOTTED_ARROW("-->>", true, SeqEnd.NONE, SeqEnd.ARROW),
    SOLID_CROSS("-x", false, SeqEnd.NONE, SeqEnd.CROSS),
    DOTTED_CROSS("--x", true, SeqEnd.NONE, SeqEnd.CROSS),
    SOLID_OPEN("-)", false, SeqEnd.NONE, SeqEnd.OPEN),
    DOTTED_OPEN("--)", true, SeqEnd.NONE, SeqEnd.OPEN),
    BIDIR_SOLID("<<->>", false, SeqEnd.ARROW, SeqEnd.ARROW),
    BIDIR_DOTTED("<<-->>", true, SeqEnd.ARROW, SeqEnd.ARROW);

    public static final List<SeqArrow> LONGEST_FIRST = List.of(
            BIDIR_DOTTED, BIDIR_SOLID, DOTTED_ARROW, SOLID_ARROW, DOTTED_CROSS, SOLID_CROSS, DOTTED_OPEN, SOLID_OPEN,
            DOTTED_NONE, SOLID_NONE);

    private final String token;
    private final boolean dotted;
    private final SeqEnd start;
    private final SeqEnd end;

    SeqArrow(String token, boolean dotted, SeqEnd start, SeqEnd end) {
        this.token = token;
        this.dotted = dotted;
        this.start = start;
        this.end = end;
    }

    public String token() {
        return token;
    }

    public boolean dotted() {
        return dotted;
    }

    /** 送信元側の終端記号。 */
    public SeqEnd start() {
        return start;
    }

    /** 送信先側の終端記号。 */
    public SeqEnd end() {
        return end;
    }
}
