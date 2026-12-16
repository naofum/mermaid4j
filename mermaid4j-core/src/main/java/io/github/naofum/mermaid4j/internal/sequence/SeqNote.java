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

/**
 * シーケンス図のノート。
 *
 * @param placement         配置
 * @param participantIndices 対象参加者の列番号（1 または 2 個）
 * @param label             生のラベル
 * @param line              行
 * @param column            列
 */
public record SeqNote(NotePlacement placement, List<Integer> participantIndices, String label, int line, int column)
        implements SeqEvent {

    public SeqNote {
        participantIndices = List.copyOf(participantIndices);
    }
}
