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
import org.w3c.dom.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ErRenderingTest {

    @Test
    void rendersEntitiesAttributesRelationsCardinalitiesAndLabels() throws Exception {
        String source = """
                ---
                title: ER図
                ---
                erDiagram
                  direction LR
                  CUSTOMER ||--o{ ORDER : places
                  ORDER ||--|{ LINE_ITEM : contains: items
                  CUSTOMER }|..|{ "DELIVERY ADDRESS" : "uses"
                  CUSTOMER |o--o| PROFILE : has
                  CUSTOMER }o--|| ADDRESS : located_at
                  CUSTOMER o{--}o ORDER : "alt : label"
                  CUSTOMER {
                    string name
                    string custNumber UK
                  }
                  ORDER {
                    int id PK
                    int customerId FK
                    string(99) note "任意: メモ"
                  }
                  "DELIVERY ADDRESS" {
                    string line1
                    string[] tags
                  }
                  LINE_ITEM {
                    string productCode PK, FK
                    int quantity
                    string? discount "割引"
                  }
                  "Audit Log" {
                    string message "監査ログ"
                  }
                  Standalone
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.ER);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("ER図");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("ER図", "CUSTOMER", "ORDER", "LINE_ITEM", "DELIVERY ADDRESS", "PROFILE",
                "ADDRESS", "Audit Log", "Standalone", "string", "name", "custNumber", "UK", "id", "PK", "FK",
                "string(99)", "任意: メモ", "string[]", "tags", "PK, FK", "quantity", "string?", "discount",
                "割引", "監査ログ", "places", "contains: items", "uses", "has", "located_at", "alt : label");
        assertThat(text).doesNotContain("\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void allDirectionsAndAllCardinalityOrientationsRender() throws Exception {
        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            String source = "erDiagram\n  direction " + dir + "\n"
                    + "  A |o--o| B : one\n"
                    + "  A o|--|o C : one2\n"
                    + "  A ||--|| D : exact\n"
                    + "  A }o--o{ E : many\n"
                    + "  A o{--}o F : many2\n"
                    + "  A }|--|{ G : oneMany\n"
                    + "  A |{--}| H : oneMany2\n"
                    + "  B {\n    string x\n  }\n";
            MermaidDiagram d = MermaidRenderer.create().render(source);
            assertThat(d.warnings()).isEmpty();
            assertThat(d.type()).isEqualTo(DiagramType.ER);
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
            String text = TestSupport.allText(TestSupport.parse(d.svg()));
            assertThat(text).contains("A", "B", "C", "D", "E", "F", "G", "H", "one", "one2", "exact", "many",
                    "many2", "oneMany", "oneMany2");
        }
    }

    @Test
    void darkThemeAndQuotedLabelsWork() throws Exception {
        String source = "erDiagram\n  \"User Account\" ||--o{ Post : \"writes: posts\"\n"
                + "  \"User Account\" {\n    string email UK\n  }\n";
        MermaidDiagram d = MermaidRenderer.builder().theme(Theme.DARK).build().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(d.svg()).contains("fill=\"#1f2020\"");
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("User Account", "Post", "writes: posts", "email");
        assertThat(text).doesNotContain("\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedP1SyntaxIsRejectedWithLineInfo() {
        List<String> sources = List.of(
                "erDiagram\n  p[Person] {\n    string name\n  }\n",
                "erDiagram\n  a[\"Customer Account\"] {\n    string name\n  }\n",
                "erDiagram\n  p[Person] ||--o{ a : has\n",
                "erDiagram\n  CUSTOMER only one to ORDER : places\n",
                "erDiagram\n  CUSTOMER || to ORDER : places\n",
                "erDiagram\n  A ||--o{ B : `label`\n",
                "erDiagram\n  A ||--o{ B:::critical : x\n",
                "erDiagram\n  A ||--o{ A : self\n");
        for (String source : sources) {
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as(source)
                    .isInstanceOf(MermaidParseException.class)
                    .hasMessageContaining("Unsupported syntax");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A ||--o{ B:::critical : x\n"))
                .isInstanceOf(MermaidParseException.class)
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
    }

    @Test
    void invalidEntitiesAttributesAndRelationsReportLineNumbers() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("no entities");
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  direction XY\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unknown direction")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A {\n    string\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("requires a type and a name")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A {\n    string name XX\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid attribute key")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A {\n    string name \"oops\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unterminated attribute comment")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A {\n    string name \"a\"b\"\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("cannot contain double quotes");
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A {\n    123 name\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid attribute type");
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A {\n    string name\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unclosed entity block")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unexpected '}'");
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A@B\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid entity name");
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A xx--yy B : rel\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Invalid relationship operator");
        assertThatThrownBy(() -> MermaidRenderer.create().render("erDiagram\n  A ||--o{\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("line 2");
    }

    @Test
    void entityCountLimitIsEnforced() {
        StringBuilder sb = new StringBuilder("erDiagram\n");
        for (int i = 0; i <= 1000; i++) {
            sb.append("  E").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(sb.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum entity count");
    }
}
