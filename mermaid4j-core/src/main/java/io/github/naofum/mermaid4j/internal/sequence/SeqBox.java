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

import io.github.naofum.mermaid4j.internal.color.Rgba;

import java.util.List;

/**
 * シーケンス図の参加者グループ（{@code box} 〜 {@code end}）。
 *
 * @param title             タイトル（なければ空文字）
 * @param color             指定色（未指定は null）
 * @param participantIndices 所属参加者の列番号
 * @param line              開始行
 * @param column            開始列
 */
public record SeqBox(String title, Rgba color, List<Integer> participantIndices, int line, int column) {

    public SeqBox {
        participantIndices = List.copyOf(participantIndices);
    }
}
