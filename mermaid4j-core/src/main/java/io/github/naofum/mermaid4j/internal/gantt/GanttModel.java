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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gantt 図の確定モデル。
 */
public final class GanttModel {

    private final String title;
    private final List<GanttSection> sections;
    private final List<GanttTask> tasks;
    private final Map<String, Integer> taskIndexById;
    private final WorkingCalendar calendar;
    private final GanttAxisFormat axisFormat;

    GanttModel(String title, List<GanttSection> sections, List<GanttTask> tasks,
               WorkingCalendar calendar, GanttAxisFormat axisFormat) {
        this.title = title;
        this.sections = List.copyOf(sections);
        this.tasks = List.copyOf(tasks);
        Map<String, Integer> map = new LinkedHashMap<>();
        for (GanttTask task : this.tasks) {
            if (task.id() != null) {
                map.put(task.id(), task.index());
            }
        }
        this.taskIndexById = Map.copyOf(map);
        this.calendar = calendar;
        this.axisFormat = axisFormat;
    }

    public String title() {
        return title;
    }

    public List<GanttSection> sections() {
        return sections;
    }

    public List<GanttTask> tasks() {
        return tasks;
    }

    public GanttTask task(String id) {
        Integer index = taskIndexById.get(id);
        return index == null ? null : tasks.get(index);
    }

    public WorkingCalendar calendar() {
        return calendar;
    }

    public GanttAxisFormat axisFormat() {
        return axisFormat;
    }
}
