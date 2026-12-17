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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimelineRenderingTest {

    private static final String SAMPLE = """
            ---
            title: Front Matter のタイトル
            ---
            timeline LR
              title 技術の歩み
              section 2000年代
                2002 : ブログ : RSS
                2004 : SNS
                     : 動画共有
              section 2010年代
                2015 : モバイル : クラウド
            """;

    @Test
    void rendersSectionsPeriodsEventsAndTitle() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.TIMELINE);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("技術の歩み");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("2000年代", "2002", "ブログ", "RSS", "2004", "SNS", "動画共有",
                "2010年代", "2015", "モバイル", "クラウド");
        assertThat(text).doesNotContain("Front Matter");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void supportsLrAndTdWithLrAsDefault() throws Exception {
        String body = "  2002 : ブログ : RSS\n  2004 : SNS\n  2006 : 動画\n";
        MermaidDiagram lr = MermaidRenderer.create().render("timeline LR\n" + body);
        MermaidDiagram td = MermaidRenderer.create().render("timeline TD\n" + body);
        MermaidDiagram def = MermaidRenderer.create().render("timeline\n" + body);
        assertThat(lr.type()).isEqualTo(DiagramType.TIMELINE);
        assertThat(td.type()).isEqualTo(DiagramType.TIMELINE);
        assertThat(lr.svg()).isEqualTo(def.svg());
        assertThat(lr.svg()).isNotEqualTo(td.svg());
        assertThat(lr.width()).isGreaterThan(td.width());
        for (MermaidDiagram d : List.of(lr, td)) {
            assertThat(d.warnings()).isEmpty();
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }
    }

    @Test
    void titleFormsAndFrontMatterPrecedenceWork() throws Exception {
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram fm = r.render("---\ntitle: Front\n---\ntimeline LR\n  2002 : a\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(fm.svg()), "title").get(0)
                .getTextContent()).isEqualTo("Front");
        MermaidDiagram internal = r.render("---\ntitle: Front\n---\ntimeline LR\n  title: 内部\n  2002 : a\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(internal.svg()), "title").get(0)
                .getTextContent()).isEqualTo("内部");
        MermaidDiagram last = r.render("timeline LR\n  title 一つ目\n  title: 二つ目\n  2002 : a\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(last.svg()), "title").get(0)
                .getTextContent()).isEqualTo("二つ目");
        MermaidDiagram empty = r.render("---\ntitle: Front\n---\ntimeline LR\n  title\n  2002 : a\n");
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(empty.svg()), "title")).isEmpty();
    }

    @Test
    void htmlTagsAreWarnedAndEntityCodesAndBreaksAreHandled() throws Exception {        MermaidDiagram d = MermaidRenderer.create().render("""
                timeline TD
                  title 年表<br>テスト
                  section <b>2000年代</b>
                    2002 : <i>ブログ</i> : v1 #9829;
                         : 二行目<br>続き
                """);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("2000年代", "ブログ", "♥", "二行目", "続き");
        assertThat(d.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedTimelineConfigWarnsAndIsIgnored() throws Exception {
        String plain = "timeline LR\n  2002 : a\n  2004 : b\n";
        String configured = """
                ---
                config:
                  timeline:
                    disableMulticolor: true
                  themeVariables:
                    cScale0: "#ff0000"
                    cScaleLabel0: "#ffffff"
                ---
                """ + plain;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram d = r.render(configured);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(d.svg()).isEqualTo(r.render(plain).svg());
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void invalidTimelineInputsReportErrors() {
        List<String> invalid = List.of(
                "timeline\n",
                "timeline TB\n  p : e\n",
                "timeline LR extra\n  p : e\n",
                "timeline\n  section\n  p : e\n",
                "timeline\n  p : e\n  p2\n",
                "timeline\n  p :\n",
                "timeline\n  p : e :\n",
                "timeline\n  : e\n",
                "timeline\n  section s\n  : e\n  p : a\n",
                "timeline\n  p : e\n  section s\n  : e\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("timeline\n  2002 : a\n  2004\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("timeline TB\n  p : e\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unknown timeline direction");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder periods = new StringBuilder("timeline\n");
        for (int i = 0; i < 501; i++) {
            periods.append("  p").append(i).append(" : e\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(periods.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum period count");

        StringBuilder events = new StringBuilder("timeline\n  p : e");
        for (int i = 0; i < 1000; i++) {
            events.append(" : e");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(events + "\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum event count");

        StringBuilder sections = new StringBuilder("timeline\n");
        for (int i = 0; i < 101; i++) {
            sections.append("  section s").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(sections.append("  p : e\n").toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum section count");
    }
}
