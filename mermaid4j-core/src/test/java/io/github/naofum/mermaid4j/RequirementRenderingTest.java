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

class RequirementRenderingTest {

    private static final String SAMPLE = """
            ---
            title: 要件図
            ---
            requirementDiagram
              direction LR
              requirement test_req {
                id: 1
                text: the test text.
                risk: high
                verifymethod: test
              }
              functionalRequirement perf_req {
                id: 1.1
                text: 高速に応答する
                risk: medium
                verifymethod: demonstration
              }
              element test_entity {
                type: simulation
                docRef: reqs/test_entity
              }
              element test_suite {
                type: "test suite"
              }
              test_entity - satisfies -> test_req
              test_req <- traces - perf_req
              test_suite - verifies -> perf_req
            """;

    @Test
    void rendersRequirementsElementsRelationsAndTitle() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.REQUIREMENT);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("要件図");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("requirement", "functionalRequirement", "test_req", "perf_req", "1.1",
                "the test text.", "高速に応答する", "risk: high", "verifymethod: demonstration", "test_entity",
                "simulation", "reqs/test_entity", "test_suite", "test suite", "satisfies", "traces", "verifies");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void supportsAllFourDirectionsWithTbDefaultAndTdAlias() throws Exception {
        String body = """
                  requirement a {
                    id: 1
                    text: a
                    risk: low
                    verifymethod: test
                  }
                  element b {
                    type: simulation
                  }
                  a - traces -> b
                """;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram def = r.render("requirementDiagram\n" + body);
        MermaidDiagram tb = r.render("requirementDiagram\n  direction TB\n" + body);
        MermaidDiagram td = r.render("requirementDiagram\n  direction TD\n" + body);
        MermaidDiagram bt = r.render("requirementDiagram\n  direction BT\n" + body);
        MermaidDiagram lr = r.render("requirementDiagram\n  direction LR\n" + body);
        MermaidDiagram rl = r.render("requirementDiagram\n  direction RL\n" + body);
        assertThat(def.type()).isEqualTo(DiagramType.REQUIREMENT);
        assertThat(def.svg()).isEqualTo(tb.svg()).isEqualTo(td.svg());
        assertThat(def.warnings()).isEmpty();
        for (MermaidDiagram d : List.of(def, bt, lr, rl)) {
            assertThat(d.warnings()).isEmpty();
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }
        assertThat(lr.width()).isGreaterThan(def.width());
    }

    @Test
    void quotedNamesHtmlWarningsEntitiesAndCjkAreHandled() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("""
                requirementDiagram
                  direction LR
                  requirement "要件 A" {
                    id: "ID 1"
                    text: "行1<br>行2 #9829;"
                    risk: Low
                    verifymethod: Inspection
                  }
                  element "<b>要素</b>" {
                    type: "タイプ \\"X\\""
                    docRef: doc/ref
                  }
                  "要件 A" <- satisfies - "<b>要素</b>"
                """);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("要件 A", "ID 1", "行1", "行2", "♥", "要素", "タイプ \"X\"", "doc/ref",
                "satisfies");
        assertThat(d.svg()).doesNotContain("<b>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedConfigWarnsAndIsIgnored() throws Exception {
        String plain = "requirementDiagram\n  element e {\n  }\n";
        String configured = """
                ---
                config:
                  requirementDiagram:
                    direction: LR
                  themeVariables:
                    requirementColor: "#ff0000"
                ---
                """ + plain;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram d = r.render(configured);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(d.svg()).isEqualTo(r.render(plain).svg());
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void invalidRequirementInputsReportErrors() {
        List<String> invalid = List.of(
                "requirementDiagram extra\n",
                "requirementDiagram\n",
                "requirementDiagram\n  direction\n  element e {\n  }\n",
                "requirementDiagram\n  direction XY\n  element e {\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: unknown\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: guess\n  }\n",
                "requirementDiagram\n  element e {\n    type: simulation\n  }\n  element e {\n  }\n",
                "requirementDiagram\n  element e {\n    type: \"unterminated\n  }\n",
                "requirementDiagram\n  element e {\n  }\n  e - traces -> missing\n",
                "requirementDiagram\n  element e {\n  }\n  e - traces -> e\n",
                "requirementDiagram\n  element e {\n  }\n  e - unknown -> e2\n",
                "requirementDiagram\n  style e fill:#ffa\n  element e {\n  }\n",
                "requirementDiagram\n  classDef c fill:#ffa\n  element e {\n  }\n",
                "requirementDiagram\n  requirement r:::c {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: \"**bold**\"\n    risk: low\n    verifymethod: test\n  }\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "requirementDiagram\n  element e {\n  }\n  e - traces -> e2\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 4");
    }

    @Test
    void limitsAreEnforced() {
        StringBuilder nodes = new StringBuilder("requirementDiagram\n");
        for (int i = 0; i < 1_001; i++) {
            nodes.append("  element e").append(i).append(" {\n  }\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(nodes.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");

        StringBuilder rels = new StringBuilder("requirementDiagram\n  element a {\n  }\n  element b {\n  }\n");
        for (int i = 0; i < 2_001; i++) {
            rels.append("  a - traces -> b\n");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(rels.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum relationship count");
    }
}
