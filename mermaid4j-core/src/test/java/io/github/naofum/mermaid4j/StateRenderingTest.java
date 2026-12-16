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

class StateRenderingTest {

    @Test
    void rendersStatesTransitionsCompositeStatesNotesAndTitle() throws Exception {
        String source = """
                ---
                title: 状態遷移
                ---
                stateDiagram-v2
                  direction LR
                  [*] --> Idle
                  Idle --> Running : start
                  Running --> Running : tick: again
                  Running --> Idle : stop
                  Idle --> [*]
                  state "待機中" as Idle
                  Running : 実行中
                  state Named : 名前付き
                  state Named {
                    direction TB
                    [*] --> ChildA
                    state ChildA {
                      [*] --> Deep
                      Deep --> [*]
                    }
                    ChildA --> ChildB : next
                    ChildB --> [*]
                    note left of ChildA : 子ノート
                  }
                  Running --> Named : go
                  note right of Running
                    重要な情報です。
                    複数行<br>書けます。
                  end note
                  note left of Idle : 左側のノート
                  state Explicit
                  Explicit --> [*]
                  [*] --> Explicit
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.type()).isEqualTo(DiagramType.STATE);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        assertThat(TestSupport.elementsByLocalName(doc, "title").get(0).getTextContent()).isEqualTo("状態遷移");
        String text = TestSupport.allText(doc);
        assertThat(text).contains("状態遷移", "待機中", "実行中", "名前付き", "ChildA", "ChildB", "Deep",
                "子ノート", "重要な情報です。", "複数行", "書けます。", "左側のノート", "start", "tick: again",
                "stop", "next", "go", "Explicit");
        assertThat(text).doesNotContain("Idle"); // 表示名がある状態は ID ではなく説明を表示する
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void stateDiagramAliasEmptyCompositeAndAllDirectionsRender() throws Exception {
        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            String source = "stateDiagram\n  direction " + dir + "\n  state Empty {}\n  [*] --> Empty\n"
                    + "  Empty --> Done : finish\n  Done --> [*]\n";
            MermaidDiagram d = MermaidRenderer.create().render(source);
            assertThat(d.warnings()).isEmpty();
            assertThat(d.type()).isEqualTo(DiagramType.STATE);
            TestSupport.assertCompatibleSvg(d);
            TestSupport.assertPng(d.png(1.0), d.width(), d.height());
            assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).contains("Empty", "Done", "finish");
        }
    }

    @Test
    void inlineNotesAndCjkAndThemeWork() throws Exception {
        String source = """
                stateDiagram-v2
                  state 待機 {
                  }
                  [*] --> 待機
                  待機 --> 実行 : 開始<br>テスト
                  実行 --> [*]
                  note right of 待機 : 右メモ
                """;
        MermaidDiagram d = MermaidRenderer.builder().theme(Theme.FOREST).build().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("待機", "実行", "開始", "テスト", "右メモ");
        assertThat(d.svg()).contains("fill=\"#cde498\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void unsupportedP1SyntaxIsRejectedWithLineInfo() {
        List<String> sources = List.of(
                "stateDiagram-v2\n  state Parent {\n    state Inner\n  }\n  Inner --> Other\n",
                "stateDiagram-v2\n  state if_state <<choice>>\n",
                "stateDiagram-v2\n  state fork_state <<fork>>\n",
                "stateDiagram-v2\n  state join_state <<join>>\n",
                "stateDiagram-v2\n  state P {\n    state A\n    --\n    state B\n  }\n",
                "stateDiagram-v2\n  state A\n  note over A : memo\n",
                "stateDiagram-v2\n  classDef bad fill:#f00\n",
                "stateDiagram-v2\n  state A\n  A --> B:::bad\n",
                "stateDiagram-v2\n  state A:::bad\n",
                "stateDiagram-v2\n  state A\n  A --> B : ok %% trailing\n");
        for (String source : sources) {
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as(source)
                    .isInstanceOf(MermaidParseException.class)
                    .hasMessageContaining("Unsupported syntax");
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "stateDiagram-v2\n  state Parent {\n    state Inner\n  }\n  Inner --> Other\n"))
                .isInstanceOf(MermaidParseException.class)
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(5));
    }

    @Test
    void duplicateUnclosedAndInvalidStatesAreRejected() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  state A\n  state A\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Duplicate state id")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "stateDiagram-v2\n  state A {\n    state B\n  }\n  state A {\n    state C\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Duplicate composite");
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "stateDiagram-v2\n  state Outer {\n    state Outer\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("another scope");
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  state A {\n    state B\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unclosed composite state block")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(2));
        assertThatThrownBy(() -> MermaidRenderer.create().render(
                "stateDiagram-v2\n  state A\n  note right of A\n    メモ\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unterminated note block")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("no states");
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  direction XY\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unknown direction");
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  state A\n  }\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("Unexpected '}'");
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  A --> B --> C\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  state \"\" as A\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("description is empty");
        assertThatThrownBy(() -> MermaidRenderer.create().render("stateDiagram-v2\n  A :\n"))
                .isInstanceOf(MermaidParseException.class).hasMessageContaining("description is empty");
    }

    @Test
    void stateCountLimitIsEnforced() {
        StringBuilder sb = new StringBuilder("stateDiagram-v2\n");
        for (int i = 0; i <= 1000; i++) {
            sb.append("  state S").append(i).append('\n');
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render(sb.toString()))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum state count");
    }
}
