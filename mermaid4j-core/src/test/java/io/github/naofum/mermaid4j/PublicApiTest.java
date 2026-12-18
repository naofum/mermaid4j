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

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicApiTest {

    private static final String SIMPLE_FLOW = "flowchart LR\n  A[開始] --> B[終了]\n";

    @Test
    void defaultRendererRendersAndReportsMetadata() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SIMPLE_FLOW);
        assertThat(d.type()).isEqualTo(DiagramType.FLOWCHART);
        assertThat(d.width()).isPositive();
        assertThat(d.height()).isPositive();
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg()).contains("開始").contains("終了");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void supportedTypesAreAllTwentyTwoAndImmutable() {
        MermaidRenderer r = MermaidRenderer.create();
        assertThat(r.supportedTypes()).containsExactlyInAnyOrder(DiagramType.FLOWCHART, DiagramType.SEQUENCE,
                DiagramType.PIE, DiagramType.CLASS, DiagramType.STATE, DiagramType.ER, DiagramType.GANTT,
                DiagramType.MINDMAP, DiagramType.JOURNEY, DiagramType.GITGRAPH, DiagramType.TIMELINE,
                DiagramType.QUADRANTCHART, DiagramType.REQUIREMENT, DiagramType.C4, DiagramType.SANKEY,
                DiagramType.XYCHART, DiagramType.RADAR, DiagramType.TREEMAP, DiagramType.BLOCK,
                DiagramType.ARCHITECTURE, DiagramType.PACKET, DiagramType.KANBAN);
        assertThatThrownBy(() -> r.supportedTypes().add(DiagramType.PIE))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void builderRejectsInvalidValues() {
        assertThatThrownBy(() -> MermaidRenderer.builder().theme(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontFamily(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontFamily("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontFamily("a\u0001b")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontFamily("x".repeat(257))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontSize(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontSize(5.9)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().fontSize(72.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().wrappingWidth(-1.0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().wrappingWidth(39.9)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().wrappingWidth(2000.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().wrappingWidth(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().wrappingWidth(Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
        MermaidRenderer.builder().wrappingWidth(0.0).wrappingWidth(40.0).wrappingWidth(2000.0).build();
        assertThatThrownBy(() -> MermaidRenderer.builder().backgroundColor("red")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().backgroundColor("#fff")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().idPrefix(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().idPrefix("1bad")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().idPrefix("a b")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().timeout(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().timeout(Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MermaidRenderer.builder().timeout(Duration.ofSeconds(-1))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void builderOptionsAffectOutput() throws Exception {
        MermaidDiagram d = MermaidRenderer.builder()
                .theme(Theme.DARK)
                .fontFamily("NoSuchFontFamilyXYZ, sans-serif")
                .fontSize(20)
                .backgroundColor("#112233")
                .idPrefix("mydiag")
                .timeout(Duration.ofSeconds(10))
                .build()
                .render(SIMPLE_FLOW);
        assertThat(d.svg()).contains("fill=\"#112233\"").contains("id=\"mydiag-1\"");
        TestSupport.assertCompatibleSvg(d.svg(), d.width(), d.height(), "mydiag");
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void transparentBackgroundOmitsBackgroundRect() throws Exception {
        MermaidDiagram d = MermaidRenderer.builder().backgroundColor("transparent").build().render(SIMPLE_FLOW);
        var doc = TestSupport.parse(d.svg());
        var rects = TestSupport.elementsByLocalName(doc, "rect");
        assertThat(rects).isNotEmpty();
        var first = rects.get(0);
        boolean fullWhiteBackground = first.getAttribute("x").equals("0") && first.getAttribute("y").equals("0")
                && first.getAttribute("width").equals(Integer.toString(d.width()))
                && first.getAttribute("height").equals(Integer.toString(d.height()))
                && first.getAttribute("fill").equals("#ffffff");
        assertThat(fullWhiteBackground).isFalse();
        java.awt.image.BufferedImage image = TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        assertThat(new java.awt.Color(image.getRGB(0, 0), true).getAlpha()).isZero();
    }

    @Test
    void renderNullAndInvalidPngScaleAreRejected() {
        MermaidRenderer r = MermaidRenderer.create();
        assertThatThrownBy(() -> r.render(null)).isInstanceOf(NullPointerException.class);
        MermaidDiagram d = r.render(SIMPLE_FLOW);
        assertThatThrownBy(() -> d.png(0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> d.png(4.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> d.png(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> d.warnings().add(new RenderWarning("X", 0, 0, "x")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void unsupportedAndUnknownDiagramsAreDistinguished() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("flowchart-elk\n  A --> B\n"))
                .isInstanceOf(UnsupportedDiagramException.class)
                .hasMessageContaining("flowchart-elk")
                .satisfies(e -> assertThat(((UnsupportedDiagramException) e).diagramKeyword())
                        .isEqualTo("flowchart-elk"));
        assertThatThrownBy(() -> MermaidRenderer.create().render("hello world"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 1");
        assertThatThrownBy(() -> MermaidRenderer.create().render("   \n %% comment\n"))
                .isInstanceOf(MermaidParseException.class);
    }

    @Test
    void pngReturnsFreshArray() {
        MermaidDiagram d = MermaidRenderer.create().render(SIMPLE_FLOW);
        byte[] a = d.png(1.0);
        byte[] b = d.png(1.0);
        assertThat(a).isNotSameAs(b).isEqualTo(b);
    }
}
