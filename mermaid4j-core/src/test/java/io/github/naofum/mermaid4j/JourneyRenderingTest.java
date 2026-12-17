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

class JourneyRenderingTest {

    @Test
    void rendersSectionsTasksScoresActorsAndJourneyTitle() throws Exception {
        String source = """
                ---
                title: Front title
                ---
                journey
                  title: ある一日
                  section 出社
                    お茶を入れる: 5: 自分
                    二階へ上がる: 3: 自分
                    仕事をする: 1: 自分, 猫
                  section 帰宅
                    二階を降りる: 5: 自分
                    座る: 5: 自分
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.JOURNEY);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("ある一日");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("出社", "帰宅", "お茶を入れる", "二階へ上がる", "仕事をする", "自分, 猫",
                "二階を降りる", "座る");
        assertThat(text).doesNotContain("Front title");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void defaultSectionAndEmptySectionRender() throws Exception {
        String source = """
                journey
                  最初: 5: A
                  section 空
                  section 次
                    次タスク: 2: B, C
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("最初", "空", "次", "次タスク", "B, C");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void htmlEntityCodesCjkAndLineBreaksAreHandled() throws Exception {
        String source = """
                journey
                  title 日本語タイトル
                  section 日本語セクション
                    タスク<br>2 行目: 5: 自分, 同僚
                    太字<b>注意</b> と #9829;: 2: ユーザー #quot;A#quot;
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("日本語タイトル", "日本語セクション", "タスク", "2 行目", "自分, 同僚", "太字注意 と ♥",
                "ユーザー \"A\"");
        assertThat(d.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void frontMatterTitleIsUsedWhenJourneyTitleIsAbsent() throws Exception {
        String source = "---\ntitle: Front title\n---\njourney\n  A: 1: X\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d.svg()), "title").get(0).getTextContent())
                .isEqualTo("Front title");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void invalidJourneyInputsReportErrors() {
        List<String> invalid = List.of(
                "journey\n",
                "journey extra\n  A: 1: X\n",
                "journey\n  title T\n",
                "journey\n  NoColon\n",
                "journey\n  Task: 3\n",
                "journey\n  : 3: Me\n",
                "journey\n  Task: 0: Me\n",
                "journey\n  Task: 6: Me\n",
                "journey\n  Task: 3.5: Me\n",
                "journey\n  Task: abc: Me\n",
                "journey\n  Task: 3:\n",
                "journey\n  Task: 3: Me, , Cat\n",
                "journey\n  section\n    A: 1: X\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("journey\n  Task: 6: Me\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("between 1 and 5")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("journey\n  section\n    A: 1: X\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("section")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
    }

    @Test
    void taskAndSectionLimitsAreEnforced() {
        StringBuilder tasks = new StringBuilder("journey\n  section S\n");
        for (int i = 0; i < 501; i++) {
            tasks.append("    T").append(i).append(": 1: A\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(tasks.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum task count");

        StringBuilder sections = new StringBuilder("journey\n");
        for (int i = 0; i < 101; i++) {
            sections.append("  section S").append(i).append('\n');
        }
        sections.append("  A: 1: X\n");
        assertThatThrownBy(() -> MermaidRenderer.create().render(sections.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum section count");
    }
}
