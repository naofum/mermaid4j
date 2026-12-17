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

class SankeyRenderingTest {

    private static final String SAMPLE = """
            ---
            title: エネルギー流
            ---
            sankey-beta

            %% source,target,value
            石炭, 発電, 40.5
            石炭, 暖房, 10
            発電, 産業, 30.5
            発電, "家庭, 冷暖房", 10
            暖房, "家庭, 冷暖房", 6
            産業, 損失, 30.5
            """;

    @Test
    void rendersCsvLinksCjkLabelsValuesAndTitle() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.SANKEY);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("エネルギー流");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("石炭", "発電", "暖房", "産業", "家庭, 冷暖房", "損失",
                "40.5", "50.5", "30.5", "10", "6");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void bothHeadersShareOutputAndHtmlEntitiesWarnAndCjkWork() throws Exception {
        String body = """
                  A, "B <b>太字</b><br>2行目 &#9829;", 1.5
                  B, C, 2
                """;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram a = r.render("sankey-beta\n" + body);
        MermaidDiagram b = r.render("SANKEY;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.SANKEY);
        assertThat(a.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        assertThat(a.svg()).isEqualTo(b.svg());
        String text = TestSupport.allText(TestSupport.parse(a.svg()));
        assertThat(text).contains("B 太字", "2行目", "♥", "1.5", "2");
        assertThat(a.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());
    }

    @Test
    void unsupportedSankeyConfigWarnsAndIsIgnored() throws Exception {
        String plain = "---\ntitle: T\n---\nsankey-beta\nA,B,1\n";
        String configured = """
                ---
                title: T
                config:
                  sankey:
                    showValues: false
                    width: 800
                  themeVariables:
                    sankeyLabelColor: "#ff0000"
                ---
                sankey-beta
                A,B,1
                """;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram d = r.render(configured);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(d.svg()).isEqualTo(r.render(plain).svg());
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void invalidRowsCyclesAndSelfLinksFailWithLineNumbers() {
        List<String> invalid = List.of(
                "sankey-beta\nA,B,1\nB,C,1\nC,A,1\n",
                "sankey-beta\nA,A,1\n",
                "sankey-beta\nA,B,0\n",
                "sankey\n title A\n A,B,1\n",
                "sankey\nA,B\n",
                "sankey\nA,\"B,1\n",
                "sankey extra\nA,B,1\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("sankey-beta\nA,B,1\nB,C,1\nC,A,1\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("cycle")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("sankey-beta\nA,B,1\nB,B,2\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("itself")
                .hasMessageContaining("line 3");
    }
}
