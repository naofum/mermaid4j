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

/**
 * 状態遷移。
 *
 * @param index スコープ内の宣言順（0 始まり）
 * @param from  送信元（疑似状態は {@link ScopeModel#START_ID}）
 * @param to    送信先（疑似状態は {@link ScopeModel#END_ID}）
 * @param label ラベル（なければ null）
 * @param line  行
 * @param column 列
 */
public record StateTransition(int index, String from, String to, String label, int line, int column) {
}
