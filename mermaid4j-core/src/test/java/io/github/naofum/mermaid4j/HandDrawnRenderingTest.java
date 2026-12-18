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
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HandDrawnRenderingTest {

    private static final String FLOW = """
            flowchart LR
              A[開始] --> B{判定}
              B -->|Yes| C((完了))
              B -.->|No| A
              subgraph G[グループ]
                D[処理] --> E[(DB)]
              end
            """;
    private static final String SEQ = """
            sequenceDiagram
              participant A as Alice
              actor B as Bob
              A->>+B: Hello
              Note over A,B: Memo
              alt ok
                B-->>-A: OK
              else ng
                B--xA: Fail
              end
            """;
    private static final String CLASS = """
            classDiagram
              class A {
                +int x
                +run() void
              }
              class B
              A <|-- B : rel
            """;
    private static final String STATE = """
            stateDiagram-v2
              [*] --> A
              A --> B : go
              state B {
                [*] --> C
              }
              B --> [*]
            """;
    private static final String ER = """
            erDiagram
              A ||--o{ B : has
              A {
                string name PK
              }
            """;

    private static MermaidDiagram render(MermaidRenderer renderer, String source) {
        return MermaidPipeline.render(renderer, source, new StubTextMeasurer());
    }

    private static List<Element> elements(String svg, String localName) throws Exception {
        return TestSupport.elementsByLocalName(TestSupport.parse(svg), localName);
    }

    private static Set<String> colors(String svg, String attr) throws Exception {
        List<Element> all = new ArrayList<>();
        TestSupport.collect(TestSupport.parse(svg).getDocumentElement(), all);
        Set<String> result = new HashSet<>();
        for (Element e : all) {
            if (e.hasAttribute(attr)) {
                String value = e.getAttribute(attr);
                if (!value.isEmpty() && !value.equals("none")) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    private static List<String> fillOnlyPathKeys(String svg) throws Exception {
        List<String> result = new ArrayList<>();
        for (Element e : elements(svg, "path")) {
            String fill = e.getAttribute("fill");
            String stroke = e.getAttribute("stroke");
            if (!fill.isEmpty() && !fill.equals("none") && (stroke.isEmpty() || stroke.equals("none"))) {
                result.add(e.getAttribute("d") + "|" + fill);
            }
        }
        return result;
    }

    private static List<String> pathKeys(String svg) throws Exception {
        List<String> result = new ArrayList<>();
        for (Element e : elements(svg, "path")) {
            result.add(e.getAttribute("d"));
        }
        return result;
    }

    private static void assertTextUnchanged(MermaidDiagram classic, MermaidDiagram hand) throws Exception {
        List<Element> a = elements(classic.svg(), "text");
        List<Element> b = elements(hand.svg(), "text");
        assertThat(b).hasSameSizeAs(a);
        for (int i = 0; i < a.size(); i++) {
            Element x = a.get(i);
            Element y = b.get(i);
            assertThat(y.getTextContent()).as("text[%d]", i).isEqualTo(x.getTextContent());
            for (String attr : List.of("font-family", "font-size", "font-weight", "font-style", "fill")) {
                assertThat(y.getAttribute(attr)).as("text[%d].%s", i, attr).isEqualTo(x.getAttribute(attr));
            }
        }
    }

    private static void assertColorsPreserved(MermaidDiagram classic, MermaidDiagram hand) throws Exception {
        assertThat(colors(hand.svg(), "fill")).containsAll(colors(classic.svg(), "fill"));
        assertThat(colors(hand.svg(), "stroke")).containsAll(colors(classic.svg(), "stroke"));
    }

    @Test
    void handDrawnSketchAppliesToAllSupportedDiagramTypes() throws Exception {
        MermaidRenderer classic = MermaidRenderer.builder().look(Look.CLASSIC).build();
        MermaidRenderer hand = MermaidRenderer.builder().look(Look.HAND_DRAWN).build();
        for (String source : List.of(FLOW, SEQ, CLASS, STATE, ER)) {
            MermaidDiagram a = render(classic, source);
            MermaidDiagram b = render(hand, source);
            assertThat(b.warnings()).isEmpty();
            assertThat(b.width()).isEqualTo(a.width());
            assertThat(b.height()).isEqualTo(a.height());
            assertThat(b.svg()).isNotEqualTo(a.svg());
            assertThat(elements(b.svg(), "path").size()).isGreaterThan(elements(a.svg(), "path").size());
            assertThat(b.svg()).contains(" C ");
            assertTextUnchanged(a, b);
            assertColorsPreserved(a, b);
            TestSupport.assertCompatibleSvg(b);
            TestSupport.assertPng(b.png(1.0), b.width(), b.height());
        }
    }

    @Test
    void handDrawnKeepsArrowheadsMarkersIconsAndRemovesCleanShapeStrokes() throws Exception {
        MermaidRenderer classic = MermaidRenderer.builder().look(Look.CLASSIC).build();
        MermaidRenderer hand = MermaidRenderer.builder().look(Look.HAND_DRAWN).build();

        MermaidDiagram flowClassic = render(classic, FLOW);
        MermaidDiagram flowHand = render(hand, FLOW);
        List<String> flowClassicKeys = fillOnlyPathKeys(flowClassic.svg());
        assertThat(flowClassicKeys).isNotEmpty();
        assertThat(fillOnlyPathKeys(flowHand.svg())).containsAll(flowClassicKeys);
        assertThat(elements(flowClassic.svg(), "rect")).anyMatch(e -> !e.getAttribute("stroke").isEmpty());
        assertThat(elements(flowHand.svg(), "rect")).allMatch(e -> e.getAttribute("stroke").isEmpty());
        assertThat(flowHand.svg()).contains(" Q ");

        MermaidDiagram seqClassic = render(classic, SEQ);
        MermaidDiagram seqHand = render(hand, SEQ);
        List<String> seqClassicKeys = fillOnlyPathKeys(seqClassic.svg());
        assertThat(seqClassicKeys).isNotEmpty();
        assertThat(fillOnlyPathKeys(seqHand.svg())).containsAll(seqClassicKeys);
        assertThat(seqHand.svg()).contains("stroke-dasharray=\"5 5\"");

        Element actorHeadClassic = elements(seqClassic.svg(), "ellipse").stream()
                .filter(e -> e.getAttribute("rx").equals("5"))
                .findFirst().orElseThrow();
        Element actorHeadHand = elements(seqHand.svg(), "ellipse").stream()
                .filter(e -> e.getAttribute("rx").equals("5"))
                .findFirst().orElseThrow();
        for (String attr : List.of("cx", "cy", "rx", "ry", "fill", "stroke")) {
            assertThat(actorHeadHand.getAttribute(attr)).as("actor head %s", attr)
                    .isEqualTo(actorHeadClassic.getAttribute(attr));
        }

        List<String> seqHandPaths = pathKeys(seqHand.svg());
        for (Element e : elements(seqClassic.svg(), "path")) {
            String d = e.getAttribute("d");
            String fill = e.getAttribute("fill");
            String stroke = e.getAttribute("stroke");
            if (d.length() < 80 && countOccurrences(d, "M ") >= 2
                    && (fill.isEmpty() || fill.equals("none")) && !stroke.isEmpty()) {
                assertThat(seqHandPaths).as("small endpoint marker path preserved").contains(d);
            }
        }
        assertThat(elements(seqHand.svg(), "rect")).allMatch(e -> e.getAttribute("stroke").isEmpty());
        assertTextUnchanged(seqClassic, seqHand);
    }

    @Test
    void lookConfigAndApiPrecedence() throws Exception {
        assertThat(Look.fromName("handDrawn")).isEqualTo(Look.HAND_DRAWN);
        assertThat(Look.fromName("HANDDRAWN")).isEqualTo(Look.HAND_DRAWN);
        assertThat(Look.fromName(" classic ")).isEqualTo(Look.CLASSIC);
        assertThat(Look.fromName("sketchy")).isNull();
        assertThat(Look.fromName(null)).isNull();
        assertThat(Look.HAND_DRAWN.configName()).isEqualTo("handDrawn");
        assertThat(Look.CLASSIC.configName()).isEqualTo("classic");
        assertThatThrownBy(() -> MermaidRenderer.builder().look(null))
                .isInstanceOf(IllegalArgumentException.class);

        MermaidRenderer defaults = MermaidRenderer.builder().build();
        MermaidRenderer classic = MermaidRenderer.builder().look(Look.CLASSIC).build();
        MermaidRenderer hand = MermaidRenderer.builder().look(Look.HAND_DRAWN).build();
        MermaidDiagram expectedHand = render(hand, FLOW);
        MermaidDiagram expectedClassic = render(classic, FLOW);
        assertThat(expectedHand.warnings()).isEmpty();

        String frontMatter = "---\nconfig:\n  look: handDrawn\n---\n" + FLOW;
        MermaidDiagram configured = render(defaults, frontMatter);
        assertThat(configured.warnings()).isEmpty();
        assertThat(configured.svg()).isEqualTo(expectedHand.svg());

        String init = "%%{init: {'look': 'HANDDRAWN'}}%%\n" + FLOW;
        MermaidDiagram initialized = render(defaults, init);
        assertThat(initialized.warnings()).isEmpty();
        assertThat(initialized.svg()).isEqualTo(expectedHand.svg());

        String frontThenInit = "---\nconfig:\n  look: classic\n---\n%%{init: {'look': 'handDrawn'}}%%\n" + FLOW;
        assertThat(render(defaults, frontThenInit).svg()).isEqualTo(expectedHand.svg());

        String invalid = "---\nconfig:\n  look: sketchy\n---\n" + FLOW;
        MermaidDiagram invalidDiagram = render(defaults, invalid);
        assertThat(invalidDiagram.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(invalidDiagram.warnings().get(0).message()).contains("Unsupported look 'sketchy'");
        assertThat(invalidDiagram.svg()).isEqualTo(expectedClassic.svg());

        String nonString = "---\nconfig:\n  look: true\n---\n" + FLOW;
        MermaidDiagram nonStringDiagram = render(defaults, nonString);
        assertThat(nonStringDiagram.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(nonStringDiagram.svg()).isEqualTo(expectedClassic.svg());

        assertThat(render(classic, frontMatter).svg()).isEqualTo(expectedClassic.svg()); // API classic overrides source
        assertThat(render(hand, "---\nconfig:\n  look: classic\n---\n" + FLOW).svg())
                .isEqualTo(expectedHand.svg());
    }

    @Test
    void unsupportedDiagramTypesWarnAndRenderClassic() throws Exception {
        MermaidRenderer defaults = MermaidRenderer.builder().build();
        MermaidRenderer classic = MermaidRenderer.builder().look(Look.CLASSIC).build();
        MermaidRenderer hand = MermaidRenderer.builder().look(Look.HAND_DRAWN).build();
        String pie = "pie\n  \"A\" : 60\n  \"B\" : 40\n";
        MermaidDiagram pieClassic = render(classic, pie);
        MermaidDiagram pieHand = render(hand, pie);
        assertThat(pieClassic.warnings()).isEmpty();
        assertThat(pieHand.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(pieHand.warnings().get(0).message())
                .contains("handDrawn", "PIE", "classic");
        assertThat(pieHand.svg()).isEqualTo(pieClassic.svg());
        TestSupport.assertCompatibleSvg(pieHand);

        String mindmap = "mindmap\n  root((中心))\n    branch[枝]\n";
        MermaidDiagram mindmapHand = render(hand, mindmap);
        assertThat(mindmapHand.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(mindmapHand.warnings().get(0).message()).contains("MINDMAP");
        assertThat(mindmapHand.svg()).isEqualTo(render(classic, mindmap).svg());

        String configuredPie = "---\nconfig:\n  look: handDrawn\n---\n" + pie;
        MermaidDiagram viaConfig = render(defaults, configuredPie);
        assertThat(viaConfig.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.CONFIG_VALUE_IGNORED);
        assertThat(viaConfig.svg()).isEqualTo(pieClassic.svg());
    }

    @Test
    void handDrawnKeepsThemeColorsMonochromeAndPngOutput() throws Exception {
        MermaidRenderer handRedux = MermaidRenderer.builder()
                .theme(Theme.REDUX)
                .look(Look.HAND_DRAWN)
                .build();
        for (String source : List.of(FLOW, SEQ)) {
            MermaidDiagram d = render(handRedux, source);
            assertThat(d.warnings()).isEmpty();
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertGrayscaleSvg(d.svg());
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }

        String themed = """
                ---
                config:
                  theme: base
                  look: handDrawn
                  themeVariables:
                    primaryColor: "#112233"
                    primaryBorderColor: "#445566"
                    lineColor: "#778899"
                    background: "#fafafa"
                ---
                flowchart LR
                  A[開始] --> B[完了]
                """;
        MermaidDiagram d = render(MermaidRenderer.builder().build(), themed);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg()).contains("fill=\"#112233\"", "stroke=\"#445566\"", "stroke=\"#778899\"",
                "fill=\"#fafafa\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
