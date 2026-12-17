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

/** シーケンス図のブロック種別。 */
public enum BlockKind {
    LOOP("loop"),
    ALT("alt"),
    OPT("opt"),
    PAR("par"),
    CRITICAL("critical"),
    BREAK("break");

    private final String keyword;

    BlockKind(String keyword) {
        this.keyword = keyword;
    }

    public String keyword() {
        return keyword;
    }

    /** 2 個目以降の区間に使うキーワード（区切りを持たない種別は null）。 */
    public String separatorKeyword() {
        return switch (this) {
            case ALT -> "else";
            case PAR -> "and";
            case CRITICAL -> "option";
            case LOOP, OPT, BREAK -> null;
        };
    }
}
