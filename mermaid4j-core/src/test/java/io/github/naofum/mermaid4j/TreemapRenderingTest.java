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

class TreemapRenderingTest {

    private static final String SAMPLE = """
            ---
            title: 製品構成比
            ---
            treemap
            "製品"
                "電子機器"
                    "スマートフォン": 50
                    "パソコン": 30
                    "アクセサリ": 20
                "衣類"
                    "メンズ": 40
                    "レディース": 40
            """;

    @Test
    void rendersHierarchyValuesCjkLabelsAndTitle() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.TREEMAP);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("製品構成比");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("製品", "電子機器", "衣類", "スマートフォン", "50", "パソコン", "30",
                "アクセサリ", "20", "メンズ", "40", "レディース");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void bothHeadersShareOutputAndFrontMatterTitleFallsBack() throws Exception {
        String body = """
                "Category A"
                    "Item A1": 10
                    "Item A2": 20
                "Category B"
                    "Item B1": 15
                    "Item B2": 25
                """;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram a = r.render("treemap\n" + body);
        MermaidDiagram b = r.render("TREEMAP-BETA;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.TREEMAP);
        assertThat(a.svg()).isEqualTo(b.svg());
        assertThat(a.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());

        MermaidDiagram fallback = r.render("---\ntitle: フロント\n---\ntreemap\n" + body);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(fallback.svg()), "title").get(0)
                .getTextContent()).isEqualTo("フロント");
    }

    @Test
    void htmlWarningsAndUnknownConfigAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\ntreemap\n\"A\": 1\n\"B\": 2\n";
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram configured = r.render("""
                ---
                title: T
                config:
                  treemap:
                    showValues: true
                  themeVariables:
                    treemapColor: "#ff0000"
                ---
                treemap
                "A": 1
                "B": 2
                """);
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(r.render(plain).svg());

        MermaidDiagram html = r.render("""
                treemap
                "Label <b>Bold</b>": 3
                """);
        assertThat(html.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        assertThat(TestSupport.allText(TestSupport.parse(html.svg()))).contains("Label Bold");
        assertThat(html.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(html);
        TestSupport.assertPng(html.png(1.0), html.width(), html.height());
    }

    @Test
    void invalidSyntaxStylingAndSectionErrorsReportLineNumbers() {
        List<String> invalid = List.of(
                "treemap extra\n\"A\": 1\n",
                "treemap\n",
                "treemap\nplain\n",
                "treemap\n\"A\": 0\n",
                "treemap\n\"A\": -1\n",
                "treemap\n\"A\": NaN\n",
                "treemap\n\"A\":\n",
                "treemap\n\"A\"\n",
                "treemap\n\"A\": 1\n    \"B\": 2\n",
                "treemap\n\"A\":::c\n    \"B\": 1\n",
                "treemap\n\"A\": 1:::c\n",
                "treemap\n\"A\": 1\nclassDef c fill:#fff;\n",
                "treemap\n\"A\": 1\nstyle A fill:#fff\n",
                "treemap\n\"A\": 1\n    \"B\": 2 extra\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("treemap\n\"A\": 1\n    \"B\": 2\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("leaf cannot have children")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("treemap\n\"A\"\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("section has no children")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("treemap\n\"A\": 1:::c\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("styling");
    }
}
