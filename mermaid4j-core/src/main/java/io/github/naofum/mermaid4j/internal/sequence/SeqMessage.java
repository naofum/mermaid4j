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

/**
 * シーケンス図のメッセージ。
 *
 * @param fromIndex      送信元の列番号
 * @param toIndex        送信先の列番号
 * @param arrow          矢印
 * @param activation     矢印直後の {@code +} / {@code -}（なければ 0）
 * @param label          生のラベル
 * @param sequenceNumber 自動採番の表示文字列（採番なしは null）
 * @param createsTarget  {@code create} 直後の生成メッセージか
 * @param line           行
 * @param column         列
 */
public record SeqMessage(int fromIndex, int toIndex, SeqArrow arrow, char activation, String label,
                         String sequenceNumber, boolean createsTarget, int line, int column) implements SeqEvent {
}
