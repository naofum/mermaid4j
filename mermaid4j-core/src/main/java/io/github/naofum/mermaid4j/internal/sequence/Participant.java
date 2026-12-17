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
 * シーケンス図の参加者。
 *
 * @param index       列順（0 始まり）
 * @param id          ID
 * @param displayName 生の表示名
 * @param actor       actor（棒人間）か
 * @param created     {@code create} で生成されるか
 * @param line        出現行
 * @param column      出現列
 */
public record Participant(int index, String id, String displayName, boolean actor, boolean created, int line,
                          int column) {
}
