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

class PacketRenderingTest {

    private static final String SAMPLE = """
            ---
            title: UDP パケット
            ---
            packet-beta
              title UDP Packet
              +16: "送信元ポート"
              +16: "宛先ポート"
              32-47: "長さ"
              +16: "チェックサム"
              +2: "フラグ"
            """;

    @Test
    void rendersFieldsBitNumbersCjkLabelsTitleAndPng() throws Exception {
        MermaidDiagram diagram = MermaidRenderer.create().render(SAMPLE);
        assertThat(diagram.type()).isEqualTo(DiagramType.PACKET);
        assertThat(diagram.warnings()).isEmpty();
        var doc = TestSupport.parse(diagram.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("UDP Packet");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("送信元ポート", "宛先ポート", "長さ", "チェックサム", "フラグ");
        assertThat(TestSupport.elementsByLocalName(doc, "tspan")).hasSizeGreaterThan(100);
        assertThat(TestSupport.elementsByLocalName(doc, "rect").size()).isGreaterThanOrEqualTo(6);
        TestSupport.assertCompatibleSvg(diagram);
        TestSupport.assertPng(diagram.png(2.0), diagram.width() * 2, diagram.height() * 2);
    }

    @Test
    void bothHeadersShareOutputAndFrontMatterTitleFallsBack() throws Exception {
        String body = """
                0-15: "Source Port"
                16-31: "Destination Port"
                """;
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram a = renderer.render("packet\n" + body);
        MermaidDiagram b = renderer.render("PACKET-BETA;\n" + body);
        assertThat(a.type()).isEqualTo(DiagramType.PACKET);
        assertThat(b.type()).isEqualTo(DiagramType.PACKET);
        assertThat(a.svg()).isEqualTo(b.svg());
        assertThat(a.warnings()).isEmpty();
        TestSupport.assertCompatibleSvg(a);
        TestSupport.assertPng(a.png(1.0), a.width(), a.height());

        MermaidDiagram fallback = renderer.render("---\ntitle: フロント\n---\npacket\n" + body);
        var doc = TestSupport.parse(fallback.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("フロント");
    }

    @Test
    void unknownConfigAndHtmlWarningsAreHandled() throws Exception {
        String plain = "---\ntitle: T\n---\npacket\n0-15: \"A\"\n";
        MermaidRenderer renderer = MermaidRenderer.create();
        MermaidDiagram configured = renderer.render("""
                ---
                title: T
                config:
                  packet:
                    bitsPerRow: 16
                    showBits: false
                  themeVariables:
                    packetColor: "#ff0000"
                ---
                packet
                0-15: "A"
                """);
        assertThat(configured.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(configured.svg()).isEqualTo(renderer.render(plain).svg());

        MermaidDiagram html = renderer.render("""
                packet
                0-31: "Label <b>Bold</b>"
                """);
        assertThat(html.warnings()).extracting(RenderWarning::code).containsExactly(WarningCodes.HTML_IGNORED);
        assertThat(TestSupport.allText(TestSupport.parse(html.svg()))).contains("Label Bold");
        assertThat(html.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(html);
        TestSupport.assertPng(html.png(1.0), html.width(), html.height());
    }

    @Test
    void invalidSyntaxStylingAndLimitsAreReported() {
        List<String> invalid = List.of(
                "packet extra\n0: \"A\"\n",
                "packet\n",
                "packet\n0-15: \"A\"\n8-20: \"B\"\n",
                "packet\n5-3: \"A\"\n",
                "packet\n0-1: A\n",
                "packet\n0-1: \"A\n",
                "packet\n0-1: \"A\" extra\n",
                "packet\n+0: \"A\"\n",
                "packet\nstyle x fill:#fff\n",
                "packet\n0: \"A\"\nclassDef c fill:#fff\n",
                "packet\nclick a\n",
                "packet\naccTitle: X\n",
                "packet\nunknown\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("packet\n0-15: \"A\"\n8-20: \"B\"\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("non-overlapping")
                .hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("packet\nstyle x fill:#fff\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unsupported syntax")
                .hasMessageContaining("style")
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("packet\n  0-1: A\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("quoted")
                .hasMessageContaining("line 2")
                .hasMessageContaining("column 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("packet\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("no fields");
        assertThatThrownBy(() -> MermaidRenderer.create().render("packet\n+4097: \"Too big\"\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum size");

        StringBuilder many = new StringBuilder("packet\n");
        for (int i = 0; i < 1001; i++) {
            many.append("+1: \"F").append(i).append("\"\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(many.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum field count");
    }
}
