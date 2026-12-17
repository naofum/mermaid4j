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

class C4RenderingTest {

    private static final String SAMPLE = """
            ---
            title: Front Matter のタイトル
            ---
            C4Context
              title インターネットバンキングのシステムコンテキスト
              Enterprise_Boundary(bank, "銀行内部") {
                Person(customer, "顧客", "口座を持つ利用者")
                System_Boundary(core, "バンキング基幹") {
                  System(banking, "インターネットバンキング", "残高照会と振込を行う")
                  SystemDb_Ext(mainframe, "メインフレーム", "勘定系データベース")
                }
              }
              Rel(customer, banking, "利用する", "HTTPS")
              BiRel(banking, mainframe, "照会する")
              RelIndex(1, mainframe, customer, "通知を送る", "SMTP")
            """;

    @Test
    void rendersElementsBoundariesRelationsAndTitle() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(SAMPLE);
        assertThat(d.type()).isEqualTo(DiagramType.C4);
        assertThat(d.warnings()).isEmpty();
        var doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent())
                .isEqualTo("インターネットバンキングのシステムコンテキスト");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("Person", "顧客", "口座を持つ利用者", "System",
                "インターネットバンキング", "残高照会と振込を行う", "SystemDb_Ext",
                "メインフレーム", "勘定系", "銀行内部", "バンキング基幹", "利用する", "[HTTPS]", "照会する",
                "通知を送る", "[SMTP]");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void allFiveHeadersShareSyntaxAndTitleFallsBackToFrontMatter() throws Exception {
        String body = """
                  System_Boundary(b, "境界") {
                    Container(c, "コンテナ", "Java", "説明")
                  }
                  System_Ext(ext, "外部")
                  Rel(c, ext, "使う")
                """;
        MermaidRenderer r = MermaidRenderer.create();
        String expected = null;
        for (String header : List.of("C4Context", "C4Container", "C4Component", "C4Dynamic", "C4Deployment")) {
            MermaidDiagram d = r.render(header + "\n" + body);
            assertThat(d.type()).isEqualTo(DiagramType.C4);
            assertThat(d.warnings()).isEmpty();
            if (expected == null) {
                expected = d.svg();
            } else {
                assertThat(d.svg()).isEqualTo(expected);
            }
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
        }
        MermaidDiagram fallback = r.render("---\ntitle: フロントマター\n---\nC4Context\n  System(s, \"S\")\n");
        var doc = TestSupport.parse(fallback.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("フロントマター");

        MermaidDiagram empty = r.render("---\ntitle: 消されるタイトル\n---\nC4Context\n  title\n  System(s, \"S\")\n");
        var emptyDoc = TestSupport.parse(empty.svg());
        assertThat(TestSupport.elementsByLocalName(emptyDoc, "title")).isEmpty();
        TestSupport.assertCompatibleSvg(empty);
    }

    @Test
    void htmlWarningsEntitiesAndCjkAreHandled() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render("""
                C4Context
                  Person(p, "顧客 <b>太字</b><br>2行目 &#9829;", "説明")
                  System(s, "システム")
                  Rel(p, s, "使う <i>強調</i>", "HTTPS")
                """);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("顧客 太字", "2行目", "♥", "説明", "使う 強調", "[HTTPS]");
        assertThat(d.svg()).doesNotContain("<b>").doesNotContain("<i>");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedConfigWarnsAndIsIgnored() throws Exception {
        String plain = "C4Context\n  System(s, \"S\")\n";
        String configured = """
                ---
                config:
                  c4:
                    wrap: false
                    diagramMarginX: 10
                  themeVariables:
                    c4ShapeTextColor: "#ff0000"
                ---
                """ + plain;
        MermaidRenderer r = MermaidRenderer.create();
        MermaidDiagram d = r.render(configured);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.CONFIG_UNKNOWN_KEY);
        assertThat(d.svg()).isEqualTo(r.render(plain).svg());
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void programmaticApiSupportsAllFiveHeadersAndUnsupportedP1FailsExplicitly() {
        MermaidRenderer r = MermaidRenderer.create();
        for (String header : List.of("C4Context", "C4Container", "C4Component", "C4Dynamic", "C4Deployment")) {
            MermaidDiagram d = r.render(header + "\n  System(s, \"S\")\n");
            assertThat(d.type()).isEqualTo(DiagramType.C4);
        }
        List<String> unsupported = List.of(
                "C4Context\n  System(s, \"S\")\n  UpdateElementStyle(s, $bgColor=\"red\")\n",
                "C4Context\n  System(s, \"S\")\n  UpdateRelStyle(s, s, $textColor=\"red\")\n",
                "C4Context\n  System(s, \"S\")\n  UpdateLayoutConfig($c4ShapeInRow=\"2\")\n",
                "C4Context\n  System(s, \"S\")\n  AddElementTag(tag, $bgColor=\"red\")\n",
                "C4Context\n  System(s, \"S\")\n  Lay_R(s, s)\n"
        );
        for (String source : unsupported) {
            assertThatThrownBy(() -> r.render(source))
                    .isInstanceOf(MermaidParseException.class)
                    .hasMessageContaining("line 3")
                    .hasMessageContaining("Unsupported");
        }
        List<String> namedArgs = List.of(
                "C4Context\n  Person(p, \"P\", $tags=\"v1\")\n",
                "C4Context\n  Person(p, \"P\", $link=\"https://example.com\")\n",
                "C4Context\n  Person(p, \"P\", $sprite=\"person\")\n"
        );
        for (String source : namedArgs) {
            assertThatThrownBy(() -> r.render(source))
                    .isInstanceOf(MermaidParseException.class)
                    .hasMessageContaining("line 2")
                    .hasMessageContaining("named argument");
        }
        assertThatThrownBy(() -> r.render("C4Context\n  System(s, \"S\")\n  Rel(s, missing, \"x\")\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unknown C4 element: missing")
                .hasMessageContaining("line 3");
    }
}
