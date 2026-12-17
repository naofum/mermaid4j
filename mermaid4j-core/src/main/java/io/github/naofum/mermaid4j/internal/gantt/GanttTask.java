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
package io.github.naofum.mermaid4j.internal.gantt;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Gantt のタスク。
 *
 * @param index       文書内の出現順（0 始まり）
 * @param id          明示 ID（なければ null）
 * @param title       タイトル（生のテキスト）
 * @param sectionIndex 所属セクションのインデックス
 * @param done        done タグ
 * @param active      active タグ
 * @param critical    crit タグ
 * @param milestone   milestone タグ
 * @param start       開始日時
 * @param end         終了日時
 * @param dependsOn   依存元のタスク ID（参照順、重複なし）
 * @param line        行
 * @param column      列
 */
public record GanttTask(int index, String id, String title, int sectionIndex, boolean done, boolean active,
                        boolean critical, boolean milestone, LocalDateTime start, LocalDateTime end,
                        List<String> dependsOn, int line, int column) {

    public GanttTask {
        dependsOn = List.copyOf(dependsOn);
    }
}
