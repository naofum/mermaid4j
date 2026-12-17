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
package io.github.naofum.mermaid4j.internal.timeline;

import java.util.List;

/**
 * Timeline のセクション。
 *
 * @param name    セクション名（既定セクションは空文字）
 * @param periods 期間（出現順）
 * @param line    宣言行
 * @param column  宣言列
 */
public record TimelineSection(String name, List<TimelinePeriod> periods, int line, int column) {

    public TimelineSection {
        periods = List.copyOf(periods);
    }
}
