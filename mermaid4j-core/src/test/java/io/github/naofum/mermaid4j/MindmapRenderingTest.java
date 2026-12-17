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

class MindmapRenderingTest {

    @Test
    void rendersHierarchyAndAllShapes() throws Exception {
        String source = """
                mindmap
                  root((プロジェクト計画))
                    scope[範囲]
                      features(機能一覧)
                      limits((制約))
                    schedule{{スケジュール}}
                      phase1[設計]
                      phase2[実装]
                    risks)リスク(
                    note))注意((
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.MINDMAP);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("プロジェクト計画", "範囲", "機能一覧", "制約", "スケジュール", "設計", "実装",
                "リスク", "注意");
        assertThat(text).doesNotContain("root", "scope", "schedule", "risks", "note");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void quotedLabelsEntityCodesHtmlAndCjkAreHandled() throws Exception {
        String source = """
                mindmap
                  root["日本語ラベル と #9829;"]
                    child["<b>太字</b> と<br>2 行目"]
                    plain[通常 #lt;tag#gt;]
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("日本語ラベル と ♥", "太字", "2 行目", "通常 <tag>");
        assertThat(d.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void frontMatterTitleIsRendered() throws Exception {
        String source = "---\ntitle: マインドマップの表題\n---\nmindmap\n  Root\n    Child\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("マインドマップの表題");
        assertThat(TestSupport.allText(doc)).contains("マインドマップの表題", "Root", "Child");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void headingsAndIndentationVariantsRender() throws Exception {
        String source = "MINDMAP\n    Root\n        A\n            B\n          C\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("Root", "A", "B", "C");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void invalidMindmapInputsReportErrorsWithLines() {
        List<String> invalid = List.of(
                "mindmap\n",
                "mindmap extra\n  Root\n",
                "mindmap\n  Root\n  SecondRoot\n",
                "mindmap\n  Root\n    id[A]\n    id[B]\n",
                "mindmap\n  Root\n    id[]\n",
                "mindmap\n  Root\n    id[未閉鎖\n",
                "mindmap\n  Root\n    id[ラベル] 余分\n",
                "mindmap\n  Root\n    id{ラベル}\n",
                "mindmap\n  Root\n    id[\"`**太字**`\"]\n",
                "mindmap\n  Root\n    ::icon(fa fa-book)\n",
                "mindmap\n  Root\n    :::urgent\n",
                "mindmap\n  Root\n    id[\"未終端]\n"
        );
        for (String source : invalid) {
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as(source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("mindmap\n  Root\n    id[A]\n    id[B]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Duplicate")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(4));
        assertThatThrownBy(() -> MermaidRenderer.create().render("mindmap\n  Root\n    ::icon(fa fa-book)\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("mindmap\n  Root\n    id[\"`**太字**`\"]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("markdown");
    }

    @Test
    void depthAndNodeCountLimitsAreEnforced() {
        StringBuilder deep = new StringBuilder("mindmap\n  N0\n");
        for (int i = 1; i <= 101; i++) {
            deep.append("  ".repeat(i + 1)).append("N").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(deep.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum depth");

        StringBuilder wide = new StringBuilder("mindmap\n  Root\n");
        for (int i = 0; i < 1000; i++) {
            wide.append("    N").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(wide.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");
    }
}
