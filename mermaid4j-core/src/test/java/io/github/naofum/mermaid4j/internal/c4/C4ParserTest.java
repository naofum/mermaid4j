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
package io.github.naofum.mermaid4j.internal.c4;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class C4ParserTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static C4Model parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return C4Parser.parse(pre, ctx());
    }

    @Test
    void parsesAllElementKindsBoundariesAndRelationMacros() {
        C4Model model = parse("""
                C4Context
                  Person(p1, "P1", "d1")
                  Person_Ext(p2, "P2")
                  System(s1, "S1", "d")
                  System_Ext(s2, "S2")
                  SystemDb(s3, "S3")
                  SystemDb_Ext(s4, "S4")
                  SystemQueue(s5, "S5")
                  SystemQueue_Ext(s6, "S6")
                  Container(c1, "C1", "tech", "desc")
                  Container_Ext(c2, "C2")
                  ContainerDb(c3, "C3", "SQL")
                  ContainerDb_Ext(c4, "C4")
                  ContainerQueue(c5, "C5")
                  ContainerQueue_Ext(c6, "C6")
                  Component(cp1, "CP1", "Spring", "d")
                  Component_Ext(cp2, "CP2")
                  ComponentDb(cp3, "CP3")
                  ComponentDb_Ext(cp4, "CP4")
                  ComponentQueue(cp5, "CP5")
                  ComponentQueue_Ext(cp6, "CP6")
                  Enterprise_Boundary(eb, "EB") {
                    System_Boundary(sb, "SB") {
                      Container_Boundary(cb, "CB") {
                        Component(inner, "Inner")
                      }
                    }
                  }
                  Boundary(bd, "BD", "landscape") {
                  }
                  Deployment_Node(dn, "DN", "Ubuntu", "node desc") {
                    Node_L(nl, "NL") {
                    }
                    Node_R(nr, "NR", "type") {
                    }
                  }
                  Rel(p1, s1, "uses", "HTTPS", "rel desc")
                  BiRel(s1, s2, "birel")
                  Rel_U(p1, s1, "up")
                  Rel_Up(p1, s1, "up2")
                  Rel_D(p1, s1, "down")
                  Rel_Down(p1, s1, "down2")
                  Rel_L(p1, s1, "left")
                  Rel_Left(p1, s1, "left2")
                  Rel_R(p1, s1, "right")
                  Rel_Right(p1, s1, "right2")
                  Rel_Back(p1, s1, "back")
                  RelIndex(7, s1, p1, "indexed", "tech")
                """);
        assertThat(model.kind()).isEqualTo(C4DiagramKind.CONTEXT);
        assertThat(model.elements()).hasSize(21);
        List<C4Element> elements = model.elements();
        C4ElementKind[] expectedKinds = C4ElementKind.values();
        for (int i = 0; i < expectedKinds.length; i++) {
            assertThat(elements.get(i).kind()).isEqualTo(expectedKinds[i]);
        }
        C4Element p1 = elements.get(0);
        assertThat(p1.alias()).isEqualTo("p1");
        assertThat(p1.label()).isEqualTo("P1");
        assertThat(p1.technology()).isNull();
        assertThat(p1.description()).isEqualTo("d1");
        assertThat(p1.parentAlias()).isNull();
        assertThat(p1.line()).isEqualTo(2);
        assertThat(p1.column()).isEqualTo(3);
        C4Element c1 = elements.get(8);
        assertThat(c1.technology()).isEqualTo("tech");
        assertThat(c1.description()).isEqualTo("desc");
        C4Element inner = elements.get(20);
        assertThat(inner.alias()).isEqualTo("inner");
        assertThat(inner.parentAlias()).isEqualTo("cb");

        assertThat(model.boundaries()).hasSize(7);
        assertThat(model.boundaries()).extracting(C4Boundary::kind).containsExactly(
                C4BoundaryKind.ENTERPRISE_BOUNDARY, C4BoundaryKind.SYSTEM_BOUNDARY, C4BoundaryKind.CONTAINER_BOUNDARY,
                C4BoundaryKind.BOUNDARY, C4BoundaryKind.DEPLOYMENT_NODE, C4BoundaryKind.NODE_L,
                C4BoundaryKind.NODE_R);
        assertThat(model.boundaries().get(0).parentAlias()).isNull();
        assertThat(model.boundaries().get(1).parentAlias()).isEqualTo("eb");
        assertThat(model.boundaries().get(2).parentAlias()).isEqualTo("sb");
        assertThat(model.boundaries().get(2).type()).isNull();
        assertThat(model.boundaries().get(3).type()).isEqualTo("landscape");
        assertThat(model.boundaries().get(4).type()).isEqualTo("Ubuntu");
        assertThat(model.boundaries().get(4).description()).isEqualTo("node desc");
        assertThat(model.boundaries().get(5).type()).isNull();
        assertThat(model.boundaries().get(6).type()).isEqualTo("type");
        assertThat(model.boundaries().get(6).parentAlias()).isEqualTo("dn");

        assertThat(model.relationships()).hasSize(12);
        C4Relation first = model.relationships().get(0);
        assertThat(first.index()).isZero();
        assertThat(first.source()).isEqualTo("p1");
        assertThat(first.target()).isEqualTo("s1");
        assertThat(first.label()).isEqualTo("uses");
        assertThat(first.technology()).isEqualTo("HTTPS");
        assertThat(first.description()).isEqualTo("rel desc");
        assertThat(first.bidirectional()).isFalse();
        C4Relation second = model.relationships().get(1);
        assertThat(second.bidirectional()).isTrue();
        assertThat(second.source()).isEqualTo("s1");
        assertThat(second.target()).isEqualTo("s2");
        for (int i = 2; i < 11; i++) {
            C4Relation rel = model.relationships().get(i);
            assertThat(rel.source()).isEqualTo("p1");
            assertThat(rel.target()).isEqualTo("s1");
            assertThat(rel.bidirectional()).isFalse();
        }
        C4Relation indexed = model.relationships().get(11);
        assertThat(indexed.source()).isEqualTo("s1");
        assertThat(indexed.target()).isEqualTo("p1");
        assertThat(indexed.label()).isEqualTo("indexed");
        assertThat(indexed.technology()).isEqualTo("tech");
        assertThat(indexed.description()).isNull();
    }

    @Test
    void parsesAllHeadersTitlesQuotesEscapesAndForwardReferences() {
        for (C4DiagramKind kind : C4DiagramKind.values()) {
            C4Model model = parse(kind.displayName() + ";\n  System(s, \"S\")\n");
            assertThat(model.kind()).isEqualTo(kind);
            assertThat(model.title()).isNull();
        }
        assertThat(parse("c4container\n  System(s, \"S\")\n").kind()).isEqualTo(C4DiagramKind.CONTAINER);

        C4Model titled = parse("""
                C4Context
                  title First
                  title: "Second \\"B\\""
                  System(a, "A")
                  System(b, "Plain Label")
                """);
        assertThat(titled.title()).isEqualTo("Second \"B\"");
        assertThat(titled.elements().get(1).label()).isEqualTo("Plain Label");
        assertThat(parse("C4Context\n  title\n  System(a, \"A\")\n").title()).isEmpty();
        assertThat(parse("C4Context\n  title:\n  System(a, \"A\")\n").title()).isEmpty();

        C4Model forward = parse("""
                C4Context
                  Rel(a, b, "uses", "HTTPS", "desc")
                  Rel_Back(a, b, "x")
                  BiRel(a, b, "both")
                  System(a, "A")
                  System(b, "B")
                """);
        assertThat(forward.elements()).hasSize(2);
        assertThat(forward.relationships()).hasSize(3);
        assertThat(forward.relationships().get(0).source()).isEqualTo("a");
        assertThat(forward.relationships().get(0).target()).isEqualTo("b");
        assertThat(forward.relationships().get(1).bidirectional()).isFalse();
        assertThat(forward.relationships().get(2).bidirectional()).isTrue();

        C4Model escaped = parse("""
                C4Context
                  Component(a, "A \\"quoted\\" \\\\ path", "tech, with comma", "")
                  Rel(a, a2, "L")
                  System(a2, "A2")
                """);
        C4Element el = escaped.elements().get(0);
        assertThat(el.label()).isEqualTo("A \"quoted\" \\ path");
        assertThat(el.technology()).isEqualTo("tech, with comma");
        assertThat(el.description()).isNull();
    }

    @Test
    void invalidInputsAreRejectedWithPosition() {
        List<String> invalid = List.of(
                "C4Context extra\n  System(a, \"A\")\n",
                "C4Context\n  title T\n",
                "C4Context\n  Foo(a, \"A\")\n",
                "C4Context\n  System(a, \"A\")\n  UpdateElementStyle(a, $bgColor=\"red\")\n",
                "C4Context\n  System(a, \"A\")\n  UpdateRelStyle(a, a, $textColor=\"red\")\n",
                "C4Context\n  System(a, \"A\")\n  UpdateLayoutConfig($c4ShapeInRow=\"3\")\n",
                "C4Context\n  System(a, \"A\")\n  AddElementTag(tag)\n",
                "C4Context\n  System(a, \"A\")\n  AddRelTag(tag)\n",
                "C4Context\n  System(a, \"A\")\n  Lay_U(a, b)\n",
                "C4Context\n  Person(a, \"A\", $tags=\"v1\")\n",
                "C4Context\n  Person(a)\n",
                "C4Context\n  Person(a, \"A\", \"d\", \"extra\")\n",
                "C4Context\n  Person(a, \"A\"\n",
                "C4Context\n  Person(a, \"A\") extra\n",
                "C4Context\n  Person a, \"A\"\n",
                "C4Context\n  Person(a, , \"d\")\n",
                "C4Context\n  Person(\"a b\", \"A\")\n",
                "C4Context\n  Person(\"\", \"A\")\n",
                "C4Context\n  Person(a, \"\")\n",
                "C4Context\n  Person(a, \"   \")\n",
                "C4Context\n  System(a, \"A\")\n  System(a, \"B\")\n",
                "C4Context\n  System(a, \"A\")\n  System_Boundary(a, \"B\") {\n  }\n",
                "C4Context\n  System_Boundary(b, \"B\") {\n  }\n  System(b, \"B\")\n",
                "C4Context\n  System_Boundary(b, \"B\")\n  System(a, \"A\")\n",
                "C4Context\n  Person(a, \"A\") {\n  }\n",
                "C4Context\n  System(a, \"A\")\n  }\n",
                "C4Context\n  System(a, \"A\")\n  } trailing\n",
                "C4Context\n  System_Boundary(b, \"B\") {\n    Person(a, \"A\")\n",
                "C4Context\n  System(a, \"A\")\n  Rel(a, b, \"uses\")\n",
                "C4Context\n  System(a, \"A\")\n  System_Boundary(b, \"B\") {\n  }\n  Rel(a, b, \"uses\")\n",
                "C4Context\n  System(a, \"A\")\n  Rel(a, a, \"self\")\n",
                "C4Context\n  System(a, \"A\")\n  Rel(a, a, \"l\", \"t\", \"d\", \"x\")\n",
                "C4Context\n  System(a, \"A\")\n  Rel(a)\n",
                "C4Context\n  System(a, \"A\")\n  Rel(a, a, \"\")\n",
                "C4Context\n  System(a, \"A\")\n  RelIndex(x, a, a, \"l\")\n",
                "C4Context\n  System(a, \"A\")\n  RelIndex(1, a, a, \"l\")\n",
                "C4Context\n  Person(a, \"unterminated)\n",
                "C4Context\n  Person(a, \"A\" trailing)\n",
                "C4Context\n  System_Boundary(b, \"B\") {\n  } extra\n"
        );
        for (int i = 0; i < invalid.size(); i++) {
            String source = invalid.get(i);
            int idx = i;
            assertThatThrownBy(() -> parse(source))
                    .as("case %d: %s", idx, source)
                    .isInstanceOf(InternalParseException.class);
        }
        assertThatThrownBy(() -> parse("C4Context\n  System(a, \"A\")\n  Rel(a, b, \"uses\")\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unknown C4 element: b")
                .satisfies(e -> assertThat(((InternalParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> parse("C4Context\n  System(a, \"A\")\n  UpdateRelStyle(a, a)\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("Unsupported syntax");
        assertThatThrownBy(() -> parse("C4Context\n  System(a, \"A\")\n  Rel(a, a, \"l\")\n"))
                .isInstanceOf(InternalParseException.class)
                .hasMessageContaining("self relationships");
    }

    @Test
    void limitsAreEnforcedAndBoundariesAccepted() {
        StringBuilder elements = new StringBuilder("C4Context\n");
        for (int i = 0; i < 500; i++) {
            elements.append("  Person(p").append(i).append(", \"P\")\n");
        }
        assertThat(parse(elements.toString()).elements()).hasSize(500);
        assertThatThrownBy(() -> parse(elements + "  Person(extra, \"P\")\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum element count");

        StringBuilder boundaries = new StringBuilder("C4Context\n  Person(p, \"P\")\n");
        for (int i = 0; i < 100; i++) {
            boundaries.append("  System_Boundary(b").append(i).append(", \"B\") {\n  }\n");
        }
        assertThat(parse(boundaries.toString()).boundaries()).hasSize(100);
        assertThatThrownBy(() -> parse(boundaries + "  System_Boundary(extra, \"B\") {\n  }\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum boundary count");

        StringBuilder rels = new StringBuilder("C4Context\n  System(a, \"A\")\n  System(b, \"B\")\n");
        for (int i = 0; i < 1_000; i++) {
            rels.append("  Rel(a, b, \"l\")\n");
        }
        assertThat(parse(rels.toString()).relationships()).hasSize(1_000);
        assertThatThrownBy(() -> parse(rels + "  Rel(a, b, \"l\")\n"))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum relationship count");

        String depth20 = nestedBoundaries(20);
        assertThat(parse(depth20).boundaries()).hasSize(20);
        assertThatThrownBy(() -> parse(nestedBoundaries(21)))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum boundary nesting depth");
    }

    private static String nestedBoundaries(int depth) {
        StringBuilder sb = new StringBuilder("C4Context\n");
        for (int i = 0; i < depth; i++) {
            sb.append("  ".repeat(i + 1)).append("System_Boundary(b").append(i).append(", \"B\") {\n");
        }
        sb.append("  ".repeat(depth + 1)).append("Person(p, \"P\")\n");
        for (int i = depth - 1; i >= 0; i--) {
            sb.append("  ".repeat(i + 1)).append("}\n");
        }
        return sb.toString();
    }
}
