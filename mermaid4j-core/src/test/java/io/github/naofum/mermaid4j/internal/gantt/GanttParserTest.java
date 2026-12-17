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

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class GanttParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static GanttModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return GanttParser.parse(pre, ctx());
    }

    @Test
    void parsesSectionsTagsIdsDependenciesAndExclusions() {
        String source = """
                gantt
                  title 計画
                  dateFormat YYYY-MM-DD
                  axisFormat %Y/%m/%d
                  excludes weekends
                  excludes 2026-01-01
                  section 設計
                  a :done, a, 2026-01-02, 1d
                  b :active, b, after a, 2d
                  c :crit, c, 2026-01-01, 1d
                  section 実装
                  m :milestone, m, 2026-01-08, 0d
                """;
        GanttModel model = parse(source);
        assertThat(model.title()).isEqualTo("計画");
        assertThat(model.sections()).extracting(GanttSection::name).containsExactly("設計", "実装");
        assertThat(model.tasks()).hasSize(4);
        GanttTask a = model.task("a");
        GanttTask b = model.task("b");
        GanttTask c = model.task("c");
        GanttTask m = model.task("m");
        assertThat(a.done()).isTrue();
        assertThat(a.start()).isEqualTo(LocalDateTime.of(2026, 1, 2, 0, 0));
        assertThat(a.end()).isEqualTo(LocalDateTime.of(2026, 1, 5, 0, 0));
        assertThat(b.active()).isTrue();
        assertThat(b.start()).isEqualTo(LocalDateTime.of(2026, 1, 5, 0, 0));
        assertThat(b.end()).isEqualTo(LocalDateTime.of(2026, 1, 7, 0, 0));
        assertThat(b.dependsOn()).containsExactly("a");
        // 2026-01-01 は除外日なので次の稼働日（金曜）へ進み、1 稼働日で月曜へ終わる
        assertThat(c.critical()).isTrue();
        assertThat(c.start()).isEqualTo(LocalDateTime.of(2026, 1, 2, 0, 0));
        assertThat(c.end()).isEqualTo(LocalDateTime.of(2026, 1, 5, 0, 0));
        assertThat(m.milestone()).isTrue();
        assertThat(m.start()).isEqualTo(m.end());
        assertThat(m.start()).isEqualTo(LocalDateTime.of(2026, 1, 8, 0, 0));
        assertThat(model.sections().get(1).name()).isEqualTo("実装");
        assertThat(m.sectionIndex()).isEqualTo(1);
    }

    @Test
    void sequentialTasksAndSingleItemAndDatetimeDurationsWork() {
        String source = """
                gantt
                  dateFormat YYYY-MM-DD HH:mm
                  axisFormat %Y-%m-%d %H:%M %% %a %b %B %e %y
                  excludes weekends
                  section 初日
                  A :a, 2026-01-02 20:00, 20h
                  B :b, 2026-01-05 00:00, 1w
                  C :2026-01-03 09:30, 90m
                """;
        GanttModel model = parse(source);
        GanttTask a = model.task("a");
        assertThat(a.end()).isEqualTo(LocalDateTime.of(2026, 1, 5, 16, 0));
        GanttTask b = model.task("b");
        assertThat(b.start()).isEqualTo(LocalDateTime.of(2026, 1, 5, 0, 0));
        assertThat(b.end()).isEqualTo(LocalDateTime.of(2026, 1, 14, 0, 0));
        GanttTask c = model.tasks().get(2);
        assertThat(c.start()).isEqualTo(LocalDateTime.of(2026, 1, 5, 9, 30));
        assertThat(c.end()).isEqualTo(LocalDateTime.of(2026, 1, 5, 11, 0));
        assertThat(model.axisFormat().format(c.start()))
                .isEqualTo("2026-01-05 09:30 % Mon Jan January  5 26");
    }

    @Test
    void sequentialStartUsesPreviousEndAndLastDirectivesWin() {
        String source = """
                gantt
                  dateFormat YYYY-MM-DD
                  dateFormat DD-MM-YYYY
                  axisFormat %Y
                  axisFormat %d/%m/%Y
                  A :a, 05-01-2026, 2d
                  B :2d
                  section Second
                  C :12-01-2026
                """;
        GanttModel model = parse(source);
        assertThat(model.task("a").end()).isEqualTo(LocalDateTime.of(2026, 1, 7, 0, 0));
        GanttTask b = model.tasks().get(1);
        assertThat(b.start()).isEqualTo(LocalDateTime.of(2026, 1, 7, 0, 0));
        assertThat(b.end()).isEqualTo(LocalDateTime.of(2026, 1, 9, 0, 0));
        GanttTask c = model.tasks().get(2);
        assertThat(c.start()).isEqualTo(LocalDateTime.of(2026, 1, 9, 0, 0));
        assertThat(c.end()).isEqualTo(LocalDateTime.of(2026, 1, 12, 0, 0));
        assertThat(model.axisFormat().format(c.end())).isEqualTo("12/01/2026");
        assertThat(model.sections()).extracting(GanttSection::name).containsExactly("", "Second");
    }

    @Test
    void commentsAndDefaultImplicitSectionAreHandled() {
        String source = """
                %% whole line comment
                gantt
                  dateFormat YYYY-MM-DD
                  A :a, 2026-01-05, 2d %% trailing comment
                  B : 1d
                """;
        GanttModel model = parse(source);
        assertThat(model.sections()).hasSize(1);
        assertThat(model.sections().get(0).name()).isEmpty();
        assertThat(model.tasks()).extracting(GanttTask::title).containsExactly("A", "B");
    }

    @Test
    void workingCalendarRoundTripsAndHandlesExcludedDates() {
        WorkingCalendar calendar = parse("""
                gantt
                  dateFormat YYYY-MM-DD
                  excludes weekends 2026-01-01
                  A :2026-01-02, 1d
                """).calendar();
        assertThat(calendar.isWorking(java.time.LocalDate.of(2026, 1, 1))).isFalse();
        assertThat(calendar.isWorking(java.time.LocalDate.of(2026, 1, 3))).isFalse();
        assertThat(calendar.isWorking(java.time.LocalDate.of(2026, 1, 2))).isTrue();
        LocalDateTime value = LocalDateTime.of(2026, 1, 2, 13, 30);
        long axis = calendar.axisMillis(value);
        assertThat(calendar.fromAxisMillis(axis)).isEqualTo(value);
        // 除外日にあたる開始は次の稼働日に移る
        assertThat(calendar.normalizeStart(LocalDateTime.of(2026, 1, 3, 9, 15)))
                .isEqualTo(LocalDateTime.of(2026, 1, 5, 9, 15));
    }
}
