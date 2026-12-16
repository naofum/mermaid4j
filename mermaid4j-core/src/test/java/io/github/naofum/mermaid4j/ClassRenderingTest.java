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

class ClassRenderingTest {

    @Test
    void rendersClassesMembersAnnotationsRelationsAndMultiplicities() throws Exception {
        String source = """
                ---
                title: クラス図
                ---
                classDiagram
                  direction LR
                  class Animal {
                    +String name
                    #int age
                    -secret
                    ~packageField
                    +eat() void
                    +tags() List<String>
                  }
                  <<abstract>> Animal
                  class Shape {
                    <<interface>>
                    +area() double
                  }
                  class Square~Shape~ {
                    +double side
                  }
                  Square~Shape~ <|.. Shape
                  Animal <|-- Duck
                  Duck *-- Wing
                  Wing o-- Feather
                  Animal --> Duck : uses
                  Order "1" --> "*" LineItem : contains: items
                  Order "1" --> "0..*" LineItem
                  Vehicle --|> Machine
                  A <--> B
                  class Single { +run() }
                  Single : +String label
                  Square~Shape~ : +double getArea()
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.CLASS);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("クラス図");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("クラス図", "«abstract»", "«interface»", "Animal", "Shape", "Square~Shape~",
                "Duck", "Wing", "Feather", "Order", "LineItem", "Vehicle", "Machine", "Single", "+String name",
                "#int age", "-secret", "~packageField", "+eat() void", "+tags() List<String>", "+area() double",
                "+double side", "+run()", "+String label", "+double getArea()", "uses", "contains: items",
                "0..*", "1", "*");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void classV2HeaderAndAllDirectionsRender() throws Exception {
        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            String source = "classDiagram-v2\n  direction " + dir + "\n  class A {\n    +int x\n  }\n"
                    + "  class B {\n    +run()\n  }\n  A <|-- B\n  A --> B : rel\n";
            MermaidDiagram d = MermaidRenderer.create().render(source);
            assertThat(d.warnings()).isEmpty();
            assertThat(d.type()).isEqualTo(DiagramType.CLASS);
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
            assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).contains("A", "B", "rel");
        }
    }

    @Test
    void plainTextAndXmlCharactersArePreservedWithoutHtmlWarnings() throws Exception {
        String source = """
                classDiagram
                  class Generic~T~ {
                    +List<T> values
                  }
                  Generic~T~ --> Consumer : a & b < c
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("Generic~T~", "List<T> values", "a & b < c");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void darkThemeAndTransparentBackgroundWork() throws Exception {
        String source = "classDiagram\n  class A\n  class B\n  A --> B\n";
        MermaidDiagram dark = MermaidRenderer.builder().theme(Theme.DARK).build().render(source);
        assertThat(dark.warnings()).isEmpty();
        assertThat(dark.svg()).contains("fill=\"#1f2020\"");
        TestSupport.assertCompatibleSvg(dark);
        TestSupport.assertPng(dark.png(1.0), dark.width(), dark.height());
        MermaidDiagram transparent = MermaidRenderer.builder().backgroundColor("transparent").build().render(source);
        TestSupport.assertCompatibleSvg(transparent);
        TestSupport.assertPng(transparent.png(1.0), transparent.width(), transparent.height());
    }

    @Test
    void unsupportedP1SyntaxIsRejectedWithLineInfo() {
        List<String> sources = List.of(
                "classDiagram\n  class A\n  namespace NS {\n    class B\n  }\n",
                "classDiagram\n  class A\n  note for A \"memo\"\n",
                "classDiagram\n  class A[\"Label\"]\n",
                "classDiagram\n  class A\n  A --> A\n",
                "classDiagram\n  class A\n  cssClass \"a\" A\n",
                "classDiagram\n  class A\n  style A fill:#f00\n",
                "classDiagram\n  class A\n  classDef bad fill:#f00\n",
                "classDiagram\n  class A\n  click A callback\n",
                "classDiagram\n  class A\n  A ()-- B\n",
                "classDiagram\n  class A\n  A:::important\n",
                "classDiagram\n  class A\n  A --> B : `markdown`\n");
        for (String source : sources) {
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as(source)
                    .isInstanceOf(MermaidParseException.class)
                    .hasMessageContaining("Unsupported syntax");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n  class A\n  namespace X\n"))
                .isInstanceOf(MermaidParseException.class)
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
    }

    @Test
    void invalidClassSyntaxReportsLineNumbers() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("no classes");
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n  direction XY\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unknown direction")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n  class A {\n    +int x\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unclosed class body")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n  class A\n  A <|--\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("line 3");
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n  unknown stuff\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram extra\n  class A\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unexpected token");
        assertThatThrownBy(() -> MermaidRenderer.create().render("classDiagram\n  class A {\n    +x\n  } extra\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unexpected text after '}'");
    }

    @Test
    void classCountLimitIsEnforced() {
        StringBuilder sb = new StringBuilder("classDiagram\n");
        for (int i = 0; i <= 1000; i++) {
            sb.append("  class C").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(sb.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum class count");
    }
}
