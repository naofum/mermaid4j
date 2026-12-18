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
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AsciiRenderingTest {

    private static final String FLOW = "flowchart LR\n  A[開始] --> B[終了]\n";
    private static final String SEQ = "sequenceDiagram\n  participant A as Alice\n  participant B as Bob\n  A->>B: Hello\n";

    @Test
    void rendersFlowchartAndSequenceAsText() {
        MermaidRenderer r = MermaidRenderer.create();

        AsciiDiagram flow = r.renderAscii(FLOW);
        assertThat(flow.type()).isEqualTo(DiagramType.FLOWCHART);
        assertThat(flow.warnings()).isEmpty();
        assertThat(flow.text()).endsWith("\n").contains("開始", "終了", "▶", "─");

        AsciiDiagram seq = r.renderAscii(SEQ);
        assertThat(seq.type()).isEqualTo(DiagramType.SEQUENCE);
        assertThat(seq.warnings()).isEmpty();
        assertThat(seq.text()).endsWith("\n").contains("Alice", "Bob", "Hello", "▶");
    }

    @Test
    void asciiCharsetUsesOnlyAsciiDrawingGlyphs() {
        MermaidRenderer r = MermaidRenderer.create();
        String flowUnicode = r.renderAscii(FLOW).text();
        String flowAscii = r.renderAscii(FLOW, AsciiOptions.builder().charset(AsciiCharset.ASCII).build()).text();
        assertThat(flowUnicode).contains("┌", "┘", "▶", "─");
        assertThat(flowAscii).doesNotContain("┌", "┘", "▶", "─", "│")
                .contains("+", ">", "開始", "終了");

        String seqAscii = r.renderAscii(SEQ, AsciiOptions.builder().charset(AsciiCharset.ASCII).build()).text();
        assertThat(seqAscii).doesNotContain("┌", "┘", "▶", "─", "│")
                .contains("Alice", "Bob", "Hello", ">", "+");
    }

    @Test
    void optionsDefaultsAndNullContracts() {
        assertThat(AsciiOptions.defaults().charset()).isEqualTo(AsciiCharset.UNICODE);
        assertThat(AsciiOptions.builder().build().charset()).isEqualTo(AsciiCharset.UNICODE);
        assertThat(AsciiOptions.builder().charset(AsciiCharset.ASCII).build().charset())
                .isEqualTo(AsciiCharset.ASCII);
        assertThatThrownBy(() -> AsciiOptions.builder().charset(null))
                .isInstanceOf(IllegalArgumentException.class);

        MermaidRenderer r = MermaidRenderer.create();
        assertThatThrownBy(() -> r.renderAscii(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> r.renderAscii(FLOW, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void unsupportedDiagramTypesAndParseErrorsAreReported() {
        MermaidRenderer r = MermaidRenderer.create();
        assertThatThrownBy(() -> r.renderAscii("pie title X\n  \"A\": 1\n"))
                .isInstanceOf(UnsupportedDiagramException.class)
                .hasMessageContaining("ASCII")
                .hasMessageContaining("pie")
                .satisfies(e -> assertThat(((UnsupportedDiagramException) e).diagramKeyword()).isEqualTo("pie"));
        assertThatThrownBy(() -> r.renderAscii("classDiagram\n  class A\n"))
                .isInstanceOf(UnsupportedDiagramException.class)
                .hasMessageContaining("classDiagram");
        assertThatThrownBy(() -> r.renderAscii("flowchart LR\n  A[unterminated --> B\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 2");
    }

    @Test
    void visualRendererOptionsAreIgnoredWithoutFontFallbackWarning() {
        MermaidRenderer styled = MermaidRenderer.builder()
                .theme(Theme.DARK)
                .look(Look.HAND_DRAWN)
                .fontFamily("NoSuchFontFamilyXYZ, sans-serif")
                .fontSize(30)
                .wrappingWidth(80)
                .backgroundColor("#112233")
                .build();
        AsciiDiagram plain = MermaidRenderer.create().renderAscii(SEQ);
        AsciiDiagram fromStyled = styled.renderAscii(SEQ);
        assertThat(fromStyled.text()).isEqualTo(plain.text());
        assertThat(fromStyled.warnings()).isEmpty();
    }

    @Test
    void flowchartSupportsDirectionsBranchesLabelsAndStyles() {
        MermaidRenderer r = MermaidRenderer.create();
        String source = """
                flowchart TD
                  A[開始] --> B{条件は?}
                  B -->|Yes| C[処理1]
                  B -.->|No| D[処理2]
                  C ==> E((完了))
                  D --x F[失敗]
                  A <--> G[その他]
                """;
        AsciiDiagram d = r.renderAscii(source);
        assertThat(d.type()).isEqualTo(DiagramType.FLOWCHART);
        assertThat(d.text()).contains("開始", "条件は?", "Yes", "No", "処理1", "処理2", "完了", "失敗", "その他",
                "┄", "┃", "✕", "▲", "▼", "╭", "╮");

        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            String text = r.renderAscii("flowchart " + dir + "\n  A[Start] --> B[End]\n  B --> C[Next]\n").text();
            assertThat(text).contains("Start", "End", "Next");
            if (dir.equals("TB")) {
                assertThat(text).contains("▼").doesNotContain("▲", "▶", "◀");
            } else if (dir.equals("BT")) {
                assertThat(text).contains("▲").doesNotContain("▼", "▶", "◀");
            } else if (dir.equals("LR")) {
                assertThat(text).contains("▶").doesNotContain("◀", "▲", "▼");
            } else {
                assertThat(text).contains("◀").doesNotContain("▶", "▲", "▼");
            }
        }
    }

    @Test
    void flowchartSupportsSubgraphsTitlesSelfLoopsCyclesAndInvisibleEdges() {
        MermaidRenderer r = MermaidRenderer.create();
        String source = """
                ---
                title: 図のタイトル
                ---
                flowchart TD
                  subgraph outer [外側]
                    subgraph inner [内側]
                      A[Alpha] --> B[Beta]
                    end
                    B --> C[Gamma]
                  end
                  C --> D[Delta]
                  D --> A
                  A --> A
                  C ~~~ E[Hidden]
                """;
        AsciiDiagram d = r.renderAscii(source);
        assertThat(d.text()).contains("図のタイトル", "┌─ 外側", "┌─ 内側", "Alpha", "Beta", "Gamma", "Delta",
                "Hidden", "┼", "▲");
        assertThat(d.warnings()).isEmpty();
    }

    @Test
    void flowchartHandlesMarkdownHtmlMultilineAndWarnings() {
        MermaidRenderer r = MermaidRenderer.create();
        String source = """
                flowchart TD
                  A["<b>x</b><br>line1<br>line2"] --> B["`**bold** label`"]
                  A -->|"k1<br>k2"| B
                """;
        AsciiDiagram d = r.renderAscii(source);
        assertThat(d.text()).contains("x", "line1", "line2", "bold label", "k1", "k2")
                .doesNotContain("<b>", "**");
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
    }

    @Test
    void sequenceSupportsArrowsActivationsBlocksNotesBoxesCreateDestroyAndAutonumber() {
        MermaidRenderer r = MermaidRenderer.create();
        String source = """
                sequenceDiagram
                  title 注文
                  autonumber
                  box Team
                    participant A as Alice
                    participant B as Bob
                  end
                  create participant C as Carol
                  A->>+C: create
                  C->>B: hi
                  activate B
                  loop retry
                    B-->>A: 1 <br> retry
                  end
                  alt ok
                    B->>C: done
                  else ng
                    B-xC: fail
                  end
                  deactivate B
                  destroy C
                  A<<->>B: bidi
                  Note over A,B: shared<br>note
                """;
        AsciiDiagram d = r.renderAscii(source);
        assertThat(d.type()).isEqualTo(DiagramType.SEQUENCE);
        assertThat(d.text()).contains("注文", "Team", "Alice", "Bob", "Carol", "create", "1. create", "2. hi",
                "loop retry", "alt ok", "else ng", "bidi", "shared", "note", "✕", "◀", "▶", "┃", "┼");
        assertThat(d.warnings()).isEmpty();

        AsciiDiagram ascii = r.renderAscii(source,
                AsciiOptions.builder().charset(AsciiCharset.ASCII).build());
        assertThat(ascii.text()).contains("+", "X", "<", ">", "#");
        assertThat(ascii.text()).doesNotContain("┌", "┘", "✕", "◀", "▶", "┃");
    }

    @Test
    void sequenceReportsActivationWarningAndRendersTitleAndCjkWidths() {
        MermaidRenderer r = MermaidRenderer.create();
        String source = """
                sequenceDiagram
                  title 日本語タイトル
                  participant A as 太郎
                  participant B as Bob
                  deactivate A
                  A->>B: こんにちは
                """;
        AsciiDiagram d = r.renderAscii(source);
        assertThat(d.text()).contains("日本語タイトル", "太郎", "こんにちは");
        assertThat(d.warnings()).extracting(RenderWarning::code)
                .contains(WarningCodes.ACTIVATION_IGNORED);
    }

    @Test
    void renderingIsDeterministicAcrossRepeatedAndParallelCalls() {
        MermaidRenderer r = MermaidRenderer.create();
        String expected = r.renderAscii("""
                flowchart LR
                  A[Start] --> B{Check}
                  B -->|Yes| C[Done]
                  B -->|No| D[Retry]
                  D --> B
                """).text();
        List<String> results = IntStream.range(0, 16).parallel()
                .mapToObj(i -> r.renderAscii("""
                        flowchart LR
                          A[Start] --> B{Check}
                          B -->|Yes| C[Done]
                          B -->|No| D[Retry]
                          D --> B
                        """).text())
                .toList();
        assertThat(results).allMatch(expected::equals);
    }
}
