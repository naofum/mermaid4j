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

class BlockRenderingTest {

    private static final String SAMPLE = """
            ---
            title: ブロック構成
            ---
            block-beta
              columns 4
              a["開始"] b("処理") c(["判断"]) d{{"共通"}}
              block:sub:2
                columns 2
                e[("DB")] f>"入力"]
              end
              space:2
              a -- "データ" --> b
              b --> c
              c --- d
              b --> e
              e --> f
            """;

    @Test
    void rendersColumnsShapesNestedBlocksLinksLabelsCjkAndTitle() throws Exception {
        MermaidDiagram diagram = MermaidRenderer.create().render(SAMPLE);
        assertThat(diagram.type()).isEqualTo(DiagramType.BLOCK);
        assertThat(diagram.warnings()).isEmpty();
        var doc = TestSupport.parse(diagram.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("ブロック構成");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("開始", "処理", "判断", "共通", "sub", "DB", "入力", "データ");
        assertThat(TestSupport.elementsByLocalName(doc, "path")).isNotEmpty();
        assertThat(TestSupport.elementsByLocalName(doc, "ellipse")).isNotEmpty();
        TestSupport.assertCompatibleSvg(diagram);
        TestSupport.assertPng(diagram.png(2.0), diagram.width() * 2, diagram.height() * 2);
    }

    @Test
    void bothHeadersShareOutputAndFrontMatterTitleFallsBack() throws Exception {
        String body = """
                columns 2
                a["A"] b["B"]
                a --> b
                a -- "リンク" --> b
                """;
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram a = renderer.render("block\n" + body);
        MermaidDiagram b = renderer.render("BLOCK-BETA;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.BLOCK);
        assertThat(b.type()).isEqualTo(DiagramType.BLOCK);
        assertThat(a.svg()).isEqualTo(b.svg());
        assertThat(a.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());

        MermaidDiagram fallback = renderer.render("---\ntitle: フロント\n---\nblock\n" + body);
        var doc = TestSupport.parse(fallback.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("フロント");
    }

    @Test
    void unknownConfigAndHtmlWarningsAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\nblock\ncolumns 2\na[\"A\"] b[\"B\"]\na --> b\n";
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram configured = renderer.render("""
                ---
                title: T
                config:
                  block:
                    padding: 8
                  themeVariables:
                    blockColor: "#ff0000"
                ---
                block
                columns 2
                a["A"] b["B"]
                a --> b
                """);
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(renderer.render(plain).svg());

        MermaidDiagram html = renderer.render("""
                block
                columns 1
                a["Label <b>Bold</b>"]
                """);
        assertThat(html.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        assertThat(TestSupport.allText(TestSupport.parse(html.svg()))).contains("Label Bold");
        assertThat(html.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(html);
        TestSupport.assertPng(html.png(1.0), html.width(), html.height());
    }

    @Test
    void invalidSyntaxStylingShapesAndLinksReportLineNumbers() {
        List<String> invalid = List.of(
                "block extra\na\n",
                "block\n",
                "block\nspace:2\n",
                "block\na[bad]\n",
                "block\na[/\"x\"\\]\n",
                "block\na<[\"x\"]>(right)\n",
                "block\na\nstyle a fill:#fff\n",
                "block\na\nclassDef c fill:#fff\n",
                "block\na\nclass a c\n",
                "block\ncolumns 2\na:3\n",
                "block\na --> b\n",
                "block\na --> a\n",
                "block\nblock:g\na\n",
                "block\nend\n",
                "block\na:0\n",
                "block\nspace:abc\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\na[/\"x\"\\]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("trapezoid")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\na<[\"x\"]>(right)\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("arrow");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\na\nstyle a fill:#fff\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("styling")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\na --> b\na\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unknown block ID")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\na --> a\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("itself")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\nblock:g\na\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("missing end")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\ncolumns 101\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum column count");
        assertThatThrownBy(() -> MermaidRenderer.create().render("block\na:101\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum");
    }
}
