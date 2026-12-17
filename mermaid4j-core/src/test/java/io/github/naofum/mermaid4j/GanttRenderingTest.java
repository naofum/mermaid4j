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
package io.github.naofum.mermaid4j;

import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GanttRenderingTest {

    @Test
    void rendersTasksSectionsStatusesDependenciesAndTitle() throws Exception {
        String source = """
                ---
                title: Front title
                ---
                gantt
                  title リリース計画
                  dateFormat YYYY-MM-DD
                  axisFormat %m/%d
                  excludes weekends
                  section 設計
                  要件定義 :done, req, 2026-01-05, 3d
                  設計 :active, des, after req, 5d
                  section 実装
                  コーディング :crit, coding, after des, 9d %% inline comment
                  テスト :testing, after coding, 4d
                  リリース :milestone, rel, after testing, 0d
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.GANTT);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("リリース計画");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("リリース計画", "設計", "要件定義", "実装", "コーディング", "テスト", "リリース",
                "01/05", "01/08");
        assertThat(text).doesNotContain("Front title", "inline comment");
        assertThat(d.svg()).contains("#d5f5d5").contains("#dbeafe").contains("#ffcdd2");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void customDateAndAxisFormatsAllDurationUnitsAndMetadataFormsRender() throws Exception {
        String source = """
                gantt
                  dateFormat DD/MM/YYYY HH:mm
                  dateFormat DD/MM/YYYY HH:mm
                  axisFormat %d %b %Y %H:%M %% %a
                  axisFormat %d %b %Y %H:%M %% %a
                  section Times
                  Start :t1, 05/01/2026 09:00, 90m
                  Fixed :t2, 05/01/2026 10:30, 05/01/2026 12:00
                  Sequential :30m
                  Weeks :w1, after t1, 1w
                  Wait :after t1 t2, 2h
                  Milestone :milestone, m1, 06/01/2026 00:00, 0d
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.GANTT);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("Times", "Start", "Fixed", "Sequential", "Weeks", "Wait", "Milestone");
        assertThat(text).contains("05 Jan 2026", "%");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void excludesWeekdaysAndSpecificDatesRender() throws Exception {
        String source = """
                gantt
                  dateFormat YYYY-MM-DD
                  axisFormat %Y-%m-%d
                  excludes weekends 2026-01-01 friday
                  section Work
                  A :a, 2026-01-05, 5d
                  B :after a, 2d
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.type()).isEqualTo(DiagramType.GANTT);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("Work", "A", "B", "2026-01-05");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void htmlInTaskAndSectionNamesIsStrippedWithWarning() throws Exception {
        String source = """
                gantt
                  dateFormat YYYY-MM-DD
                  section <b>実装</b>
                  <i>設計</i><br>と見積 :done, 2026-01-05, 3d
                  Emoji 😀 : 2d
                """;
        MermaidDiagram d = MermaidRenderer.builder().theme(Theme.DARK).build().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("実装", "設計", "と見積", "Emoji 😀").doesNotContain("<b>", "<i>");
        assertThat(d.svg()).contains("fill=\"#1f2020\"").contains("#2e4a36").contains("#7bd88f");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void transparentBackgroundAndPieStyleTitleFallbackWork() throws Exception {
        String source = "---\ntitle: Front\n---\ngantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-05, 2d\n";
        MermaidDiagram d = MermaidRenderer.builder().backgroundColor("transparent").build().render(source);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d.svg()), "title").get(0).getTextContent())
                .isEqualTo("Front");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedP1SyntaxIsRejected() {
        List<String> sources = List.of(
                "gantt\n  dateFormat YYYY-MM-DD\n  tickInterval 1day\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  weekend friday\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  todayMarker off\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  inclusiveEndDates\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  topAxis\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  displayMode compact\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  classDef bad fill:#f00\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  class Foo bar\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  style A fill:#f00\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  excludes weekdays\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  A :a1, 2026-01-01, 1d\n  B :b1, after a1, until a1\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-01, 3M\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-01, 3y\n",
                "gantt\n  dateFormat YYYY-MM-DD\n  axisFormat %Q\n  A :2026-01-01, 1d\n",
                "gantt\n  dateFormat X\n  A :2026-01-01, 1d\n");
        for (String source : sources) {
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as(source)
                    .isInstanceOf(MermaidParseException.class);
        }
    }

    @Test
    void invalidGanttSyntaxReportsLineNumbers() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt\n  title Empty\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("no tasks");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :a1, 2026-01-01, 1d\n  B :a1, 2026-01-02, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Duplicate task id")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(4));
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  B :after nope, 2d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unknown task id")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt\n  dateFormat YYYY-MM-DD\n  A :3d\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("First task requires a start date or after dependency");
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt\n  dateFormat YYYY-MM-DD\n  NoColon\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid gantt statement");
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt\n  dateFormat YYYY-MM-DD\n  : a1, 2026-01-01, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Task title is empty");
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt\n  dateFormat YYYY-MM-DD\n  A :\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Task metadata is empty");
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt\n  dateFormat YYYY-MM-DD\n  A :done\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("duration or end date");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :a1, 2026-01-01, 1d, extra\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Too many task metadata items");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-01, done, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Task tags must be specified first");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-01, 3dX\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid duration");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-02, 2026-01-01\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Task end must not be before start");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-01, 2026-01-01\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Task end must be after start");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-13-40, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid date");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  section\n  A :2026-01-01, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("section requires a name");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  excludes\n  A :2026-01-01, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("excludes requires");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  excludes sunday monday tuesday wednesday thursday friday saturday\n"
                        + "  A :2026-01-01, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("All weekdays are excluded");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :1bad, 2026-01-01, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid task id");
        assertThatThrownBy(() -> MermaidRenderer.create().render("gantt extra\n  A :2026-01-01, 1d\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unexpected token");
    }

    @Test
    void taskCountAndDateSpanLimitsAreEnforced() {
        StringBuilder sb = new StringBuilder("gantt\n  dateFormat YYYY-MM-DD\n  A :a0, 2026-01-01, 1d\n");
        for (int i = 1; i <= 1000; i++) {
            sb.append("  T").append(i).append(" :1d\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(sb.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum task count");

        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2020-01-01, 2200-01-01\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("date span exceeds");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "gantt\n  dateFormat YYYY-MM-DD\n  A :2026-01-01, 100000d\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("date span exceeds");
    }
}
