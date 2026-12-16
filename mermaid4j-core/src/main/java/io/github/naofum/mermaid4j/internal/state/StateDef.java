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
package io.github.naofum.mermaid4j.internal.state;

import java.util.List;

/**
 * 状態（複合状態を含む）。
 *
 * @param id          状態 ID
 * @param displayName 表示名（説明、なければ null で ID を使う）
 * @param body        複合状態の内部スコープ（通常状態は null）
 * @param notes       ノート（出現順）
 * @param line        最初の出現行
 * @param column      最初の出現列
 */
public record StateDef(String id, String displayName, ScopeModel body, List<StateNote> notes, int line, int column) {

    public StateDef {
        notes = List.copyOf(notes);
    }

    public boolean composite() {
        return body != null;
    }
}
