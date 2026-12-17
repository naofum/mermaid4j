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
package io.github.naofum.mermaid4j.internal.journey;

import java.util.List;

/**
 * ユーザージャーニーのセクション。
 *
 * @param name   セクション名（既定セクションは空文字）
 * @param tasks  タスク（宣言順）
 * @param line   宣言行
 * @param column 宣言列
 */
public record JourneySection(String name, List<JourneyTask> tasks, int line, int column) {

    public JourneySection {
        tasks = List.copyOf(tasks);
    }
}
