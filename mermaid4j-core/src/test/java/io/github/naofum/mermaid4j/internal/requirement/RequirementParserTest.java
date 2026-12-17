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
package io.github.naofum.mermaid4j.internal.requirement;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequirementParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static RequirementModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return RequirementParser.parse(pre, ctx());
    }

    @Test
    void parsesAllKindsElementsAndBothRelationForms() {
        RequirementModel model = parse("""
                requirementDiagram
                  direction LR
                  requirement r1 {
                    id: 1
                    text: first
                    risk: Low
                    verifymethod: Analysis
                  }
                  functionalRequirement r2 {
                    id: 2
                    text: second
                    risk: Medium
                    verifymethod: Inspection
                  }
                  interfaceRequirement r3 {
                    id: 3
                    text: third
                    risk: High
                    verifymethod: Test
                  }
                  performanceRequirement r4 {
                    id: 4
                    text: fourth
                    risk: low
                    verifymethod: Demonstration
                  }
                  physicalRequirement r5 {
                    id: 5
                    text: fifth
                    risk: medium
                    verifymethod: analysis
                  }
                  designConstraint r6 {
                    id: 6
                    text: sixth
                    risk: high
                    verifymethod: inspection
                  }
                  element e1 {
                    type: simulation
                    docRef: reqs/e1
                  }
                  element e2 {
                  }
                  r1 - contains -> r2
                  r3 <- satisfies - e1
                """);
        assertThat(model.direction()).isEqualTo(LayoutDirection.LR);
        assertThat(model.nodes()).hasSize(8);
        assertThat(model.nodes().subList(0, 6)).allMatch(n -> n instanceof RequirementDef);
        List<RequirementDef> reqs = model.nodes().subList(0, 6).stream().map(n -> (RequirementDef) n).toList();
        assertThat(reqs).extracting(RequirementDef::kind).containsExactly(RequirementKind.REQUIREMENT,
                RequirementKind.FUNCTIONAL_REQUIREMENT, RequirementKind.INTERFACE_REQUIREMENT,
                RequirementKind.PERFORMANCE_REQUIREMENT, RequirementKind.PHYSICAL_REQUIREMENT,
                RequirementKind.DESIGN_CONSTRAINT);
        assertThat(reqs).extracting(RequirementDef::risk).containsExactly(RequirementRisk.LOW,
                RequirementRisk.MEDIUM, RequirementRisk.HIGH, RequirementRisk.LOW, RequirementRisk.MEDIUM,
                RequirementRisk.HIGH);
        assertThat(reqs).extracting(RequirementDef::verifyMethod).containsExactly(VerificationMethod.ANALYSIS,
                VerificationMethod.INSPECTION, VerificationMethod.TEST, VerificationMethod.DEMONSTRATION,
                VerificationMethod.ANALYSIS, VerificationMethod.INSPECTION);
        assertThat(reqs.get(0).name()).isEqualTo("r1");
        assertThat(reqs.get(0).id()).isEqualTo("1");
        assertThat(reqs.get(0).text()).isEqualTo("first");
        assertThat(reqs.get(0).line()).isEqualTo(3);
        assertThat(reqs.get(0).column()).isEqualTo(3);
        ElementDef e1 = (ElementDef) model.nodes().get(6);
        assertThat(e1.name()).isEqualTo("e1");
        assertThat(e1.type()).isEqualTo("simulation");
        assertThat(e1.docRef()).isEqualTo("reqs/e1");
        ElementDef e2 = (ElementDef) model.nodes().get(7);
        assertThat(e2.name()).isEqualTo("e2");
        assertThat(e2.type()).isNull();
        assertThat(e2.docRef()).isNull();
        assertThat(model.relationships()).hasSize(2);
        RequirementRelation first = model.relationships().get(0);
        assertThat(first.index()).isZero();
        assertThat(first.source()).isEqualTo("r1");
        assertThat(first.target()).isEqualTo("r2");
        assertThat(first.kind()).isEqualTo(RequirementRelationKind.CONTAINS);
        RequirementRelation second = model.relationships().get(1);
        assertThat(second.index()).isEqualTo(1);
        assertThat(second.source()).isEqualTo("e1");
        assertThat(second.target()).isEqualTo("r3");
        assertThat(second.kind()).isEqualTo(RequirementRelationKind.SATISFIES);
    }

    @Test
    void parsesQuotesEscapesDirectionsAndDefaults() {
        RequirementModel minimal = parse("""
                REQUIREMENTDIAGRAM;
                  element "A B" {
                    type: "x \\"y\\""
                    docref: hello world
                  }
                """);
        assertThat(minimal.direction()).isEqualTo(LayoutDirection.TB);
        ElementDef el = (ElementDef) minimal.nodes().get(0);
        assertThat(el.name()).isEqualTo("A B");
        assertThat(el.type()).isEqualTo("x \"y\"");
        assertThat(el.docRef()).isEqualTo("hello world");

        assertThat(parse("requirementDiagram\n  direction TD\n  element e {\n  }\n").direction())
                .isEqualTo(LayoutDirection.TB);
        assertThat(parse("requirementDiagram\n  direction BT\n  element e {\n  }\n").direction())
                .isEqualTo(LayoutDirection.BT);
        assertThat(parse("requirementDiagram\n  direction RL\n  element e {\n  }\n").direction())
                .isEqualTo(LayoutDirection.RL);
        assertThat(parse("requirementDiagram\n  direction LR\n  direction BT\n  element e {\n  }\n").direction())
                .isEqualTo(LayoutDirection.BT);

        RequirementModel quotedName = parse("""
                requirementDiagram
                  requirement "要件 A" {
                    id: "ID 1"
                    text: hello world
                    risk: HIGH
                    verifymethod: TEST
                  }
                """);
        RequirementDef req = (RequirementDef) quotedName.nodes().get(0);
        assertThat(req.name()).isEqualTo("要件 A");
        assertThat(req.id()).isEqualTo("ID 1");
        assertThat(req.text()).isEqualTo("hello world");
        assertThat(req.risk()).isEqualTo(RequirementRisk.HIGH);
        assertThat(req.verifyMethod()).isEqualTo(VerificationMethod.TEST);
    }

    @Test
    void invalidInputsAreRejectedWithPosition() {
        List<String> invalid = List.of(
                "requirementDiagram extra\n",
                "requirementDiagram\n",
                "requirementDiagram\n  direction\n  element e {\n  }\n",
                "requirementDiagram\n  direction XY\n  element e {\n  }\n",
                "requirementDiagram\n  element e\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n  }\n  requirement r {\n    id: 2\n    text: t\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n  }\n  element r {\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n    extra: x\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    id: 2\n    text: t\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: extreme\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: guess\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: \"\"\n    text: t\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n  \n",
                "requirementDiagram\n  element e {\n    type: simulation\n    type: other\n  }\n",
                "requirementDiagram\n  element e {\n    unknown: x\n  }\n",
                "requirementDiagram\n  element e {\n    type: \"unterminated\n  }\n",
                "requirementDiagram\n  element e {\n    type: \"x\" trailing\n  }\n",
                "requirementDiagram\n  element \"unterminated {\n  }\n",
                "requirementDiagram\n  element \"e\" trailing {\n  }\n",
                "requirementDiagram\n  element e x {\n  }\n",
                "requirementDiagram\n  element e {\n  }\n  }\n",
                "requirementDiagram\n  element e {\n  } trailing\n",
                "requirementDiagram\n  element e {\n  }\n  e satisfies req\n",
                "requirementDiagram\n  element e {\n  }\n  e - unknown -> e2\n",
                "requirementDiagram\n  element e {\n  }\n  e - traces -> missing\n",
                "requirementDiagram\n  element e {\n  }\n  e - traces -> e\n",
                "requirementDiagram\n  element e {\n  }\n  e <- traces -> e\n",
                "requirementDiagram\n  style e fill:#ffa\n  element e {\n  }\n",
                "requirementDiagram\n  classDef c fill:#ffa\n  element e {\n  }\n",
                "requirementDiagram\n  class e c\n  element e {\n  }\n",
                "requirementDiagram\n  requirement r:::c {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement r {\n    id: 1\n    text: \"**bold**\"\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  requirement \"r*\" {\n    id: 1\n    text: t\n    risk: low\n    verifymethod: test\n  }\n",
                "requirementDiagram\n  element e {\n    type: \"`code`\"\n  }\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("""
                requirementDiagram
                  requirement r {
                    id: 1
                    text: t
                    risk: low
                  }
                """))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("missing required field")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(6));
        assertThatThrownBy(() -> parse("requirementDiagram\n  style e fill:#ffa\n  element e {\n  }\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("requirement styling");
        assertThatThrownBy(() -> parse("""
                requirementDiagram
                  requirement r {
                    id: 1
                    text: "**bold**"
                    risk: low
                    verifymethod: test
                  }
                """))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Markdown formatting");
    }

    @Test
    void limitsAreEnforcedAndBoundariesAccepted() {
        StringBuilder nodes = new StringBuilder("requirementDiagram\n");
        for (int i = 0; i < 1_000; i++) {
            nodes.append("  element e").append(i).append(" {\n  }\n");
        }
        assertThat(parse(nodes.toString()).nodes()).hasSize(1_000);
        assertThatThrownBy(() -> parse(nodes + "  element extra {\n  }\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum node count");

        StringBuilder rels = new StringBuilder("requirementDiagram\n  element a {\n  }\n  element b {\n  }\n");
        for (int i = 0; i < 2_000; i++) {
            rels.append("  a - traces -> b\n");
        }
        assertThat(parse(rels.toString()).relationships()).hasSize(2_000);
        assertThatThrownBy(() -> parse(rels + "  a - traces -> b\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum relationship count");
    }
}
