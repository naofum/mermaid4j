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

class ArchitectureRenderingTest {

    private static final String SAMPLE = """
            ---
            title: システム構成
            ---
            architecture-beta
              group api(cloud)[API]
              group data(database)[データ層]
              service web(server)[Web] in api
              service app(server)[App] in api
              service db(database)[DB] in data
              service cache(disk)[Cache] in data
              service gateway(internet)[Gateway]
              junction j1 in api
              web:R -- L:app
              app:B --> T:j1
              j1:B --> T:db
              cache:R --> L:app{group}
            """;

    @Test
    void rendersGroupsServicesJunctionsIconsEdgesCjkAndTitle() throws Exception {
        MermaidDiagram diagram = MermaidRenderer.create().render(SAMPLE);
        assertThat(diagram.type()).isEqualTo(DiagramType.ARCHITECTURE);
        assertThat(diagram.warnings()).isEmpty();
        var doc = TestSupport.parse(diagram.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("システム構成");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("API", "データ層", "Web", "App", "DB", "Cache", "Gateway");
        assertThat(TestSupport.elementsByLocalName(doc, "ellipse")).isNotEmpty();
        assertThat(TestSupport.elementsByLocalName(doc, "path")).isNotEmpty();
        TestSupport.assertCompatibleSvg(diagram);
        TestSupport.assertPng(diagram.png(2.0), diagram.width() * 2, diagram.height() * 2);
    }

    @Test
    void bothHeadersShareOutputAndFrontMatterTitleFallsBack() throws Exception {
        String body = """
                group g(cloud)[グループ]
                service a(server)[A] in g
                service b(server)[B] in g
                a:R -- L:b
                """;
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram a = renderer.render("architecture\n" + body);
        MermaidDiagram b = renderer.render("ARCHITECTURE-BETA;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.ARCHITECTURE);
        assertThat(b.type()).isEqualTo(DiagramType.ARCHITECTURE);
        assertThat(a.svg()).isEqualTo(b.svg());
        assertThat(a.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());

        MermaidDiagram fallback = renderer.render("---\ntitle: フロント\n---\narchitecture\n" + body);
        var doc = TestSupport.parse(fallback.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("フロント");
    }

    @Test
    void unknownConfigAndHtmlWarningsAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\narchitecture\ngroup g(cloud)[G]\nservice a(server)[A] in g\n";
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram configured = renderer.render("""
                ---
                title: T
                config:
                  architecture:
                    randomize: true
                  themeVariables:
                    archColor: "#ff0000"
                ---
                architecture
                group g(cloud)[G]
                service a(server)[A] in g
                """);
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(renderer.render(plain).svg());

        MermaidDiagram html = renderer.render("""
                architecture
                group g(cloud)[Label <b>Bold</b>]
                service a(server)[A] in g
                """);
        assertThat(html.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        assertThat(TestSupport.allText(TestSupport.parse(html.svg()))).contains("Label Bold");
        assertThat(html.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(html);
        TestSupport.assertPng(html.png(1.0), html.width(), html.height());
    }

    @Test
    void invalidSyntaxStylingIconsAndEdgesReportLineNumbers() {
        List<String> invalid = List.of(
                "architecture extra\ngroup g\n",
                "architecture\n",
                "architecture\ngroup g(unknown)[T]\n",
                "architecture\ngroup g[Title\n",
                "architecture\ngroup g in missing\n",
                "architecture\ngroup g\nservice g\n",
                "architecture\nservice a\nservice b\na:R -- L:c\n",
                "architecture\nservice a\na:R -- R:a\n",
                "architecture\nservice a\nservice b\na:R -- L:b{group}\n",
                "architecture\ngroup g\ngroup h\ng:R -- L:h\n",
                "architecture\nalign row a b\n",
                "architecture\ngroup g\nstyle g fill:#fff\n",
                "architecture\nservice a\nservice b\na:R --- L:b\n",
                "architecture\nservice a\nservice b\na:r -- L:b\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\ngroup g(unknown)[T]\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported architecture icon")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\ngroup g[Title\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unterminated architecture title")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\ngroup g\nstyle g fill:#fff\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("styling")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\nalign row a b\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("align");
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\nservice a\nservice b\na:R -- L:c\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unknown architecture node")
                .hasMessageContaining("line 4");
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\nservice a\na:R -- R:a\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("itself")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("architecture\nservice a\nservice b\na:R --- L:b\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 4");

        StringBuilder many = new StringBuilder("architecture\n");
        for (int i = 0; i < 201; i++) {
            many.append("group g").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(many.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum group count");
    }
}
