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
import org.w3c.dom.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SequenceRenderingTest {

    @Test
    void rendersParticipantsMessagesNotesBlocksAndActivations() throws Exception {
        String source = """
                sequenceDiagram
                  title 注文処理
                  autonumber
                  actor U as ユーザー
                  participant W as Web
                  participant A as API
                  participant D as DB
                  U->>W: 注文を送信
                  activate W
                  W->>+A: POST /orders
                  alt 在庫あり
                    A->>D: 在庫確認
                    D-->>A: OK
                    A-->>W: 201 Created
                    W-->>U: 完了
                  else 在庫なし
                    A-->>W: 409 Conflict
                    W-->>U: エラー表示
                  end
                  deactivate A
                  Note right of U: 再試行する
                  loop 最大3回
                    W->>W: リトライ判定
                  end
                  deactivate W
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("注文処理", "ユーザー", "Web", "API", "DB", "1. 注文を送信", "2. POST /orders",
                "3. 在庫確認", "6. 完了", "8. エラー表示", "alt 在庫あり", "else 在庫なし", "loop 最大3回",
                "再試行する", "9. リトライ判定");
        assertThat(text).doesNotContain("10.");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void supportsAllEightArrowTypesAndSelfMessage() throws Exception {
        String source = """
                sequenceDiagram
                  A->B: none
                  B-->A: dottedNone
                  A->>B: arrow
                  B-->>A: dottedArrow
                  A-xB: cross
                  B--xA: dottedCross
                  A-)B: open
                  B--)A: dottedOpen
                  A->>A: self
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("none", "dottedNone", "arrow", "dottedArrow", "cross", "dottedCross", "open",
                "dottedOpen", "self");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void notesLeftRightOverAndActivationWarnings() throws Exception {
        String source = """
                sequenceDiagram
                  participant A as Alice
                  participant B as Bob
                  Note left of A: 左
                  Note right of A: 右<br>2行
                  Note over A,B: 間
                  deactivate B
                  A->>+B: 開始
                  B-->>-A: 終了
                  deactivate B
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code)
                .containsExactly(WarningCodes.ACTIVATION_IGNORED, WarningCodes.ACTIVATION_IGNORED);
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("左", "右", "2行", "間");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void parAndNestedBlocksRender() throws Exception {
        String source = """
                sequenceDiagram
                  participant A
                  participant B
                  participant C
                  par 並列
                    A->>B: 処理1
                  and 別の処理
                    B->>C: 処理2
                    opt 必要なら
                      C->>A: 追加
                    end
                  end
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("par 並列", "and 別の処理", "opt 必要なら", "処理1", "処理2", "追加");
        TestSupport.assertCompatibleSvg(d);
    }

    @Test
    void participantOrderAndRedeclaration() throws Exception {
        String source = "sequenceDiagram\n  B->>A: first\n  participant A as Alice\n  actor B as Bob\n  participant C as Carol\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("Alice", "Bob", "Carol");
        assertThat(text.indexOf("Bob")).isLessThan(text.indexOf("Alice"));
    }

    @Test
    void autonumberOffAndReenable() throws Exception {
        String source = "sequenceDiagram\n  autonumber\n  A->>B: one\n  B->>A: two\n  autonumber off\n  A->>B: three\n  autonumber\n  A->>B: four\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("1. one", "2. two", "three", "1. four");
        assertThat(text).doesNotContain("3. three");
    }

    @Test
    void titleLineOverridesFrontMatter() throws Exception {
        String source = "---\ntitle: Front\n---\nsequenceDiagram\n  title: 図タイトル\n  A->>B: x\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(TestSupport.elementsByLocalName(TestSupport.parse(d.svg()), "title").get(0).getTextContent())
                .isEqualTo("図タイトル");
    }

    @Test
    void htmlInSequenceLabelsIsStrippedWithWarning() throws Exception {
        String source = "sequenceDiagram\n  A->>B: <b>太字</b>と<br>改行\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).contains("太字と", "改行");
    }

    @Test
    void messageColonsAndCommentsAndTitlesAreHandled() throws Exception {
        String source = "sequenceDiagram\n  %% comment\n  A->>B: key: value: more\n  B-->>A: ok\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        assertThat(TestSupport.allText(TestSupport.parse(d.svg()))).contains("key: value: more");
    }

    @Test
    void rendersCriticalOptionBreakRectAndBox() throws Exception {
        String source = """
                sequenceDiagram
                  box rgba(100, 149, 237, 0.2) フロントエンド
                    participant A as 画面
                    actor B as ユーザー
                  end
                  box BE
                    participant S as API
                  end
                  A->>S: 通常
                  rect rgba(0, 255, 0, 0.1)
                    critical 接続確立
                      S->>S: 接続
                    option タイムアウト
                      S-->>A: エラー
                    end
                    break 中断
                      A->>B: 通知
                    end
                  end
                  Note over A,B: メモ
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        Document doc = TestSupport.parse(d.svg());
        String text = TestSupport.allText(doc);
        assertThat(text).contains("フロントエンド", "BE", "画面", "ユーザー", "API", "通常",
                "critical 接続確立", "option タイムアウト", "break 中断", "接続", "エラー", "通知", "メモ");
        String svg = d.svg();
        assertThat(svg).contains("fill=\"#6495ed\"").contains("fill-opacity=\"0.2\"")
                .contains("fill=\"#00ff00\"").contains("fill-opacity=\"0.1\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void supportsBidirectionalArrowsAndDecimalAutonumber() throws Exception {
        String source = """
                sequenceDiagram
                  autonumber 10 2.5
                  A<<->>B: request
                  B<<-->>A: response
                  autonumber off
                  A->>B: plain
                  autonumber 0.1 0.2
                  A->>B: first
                  A->>B: second
                  A<<->>A: loop
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("10. request", "12.5. response", "plain", "0.1. first", "0.3. second",
                "0.5. loop");
        assertThat(text).doesNotContain("15. plain");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void supportsCreateAndDestroy() throws Exception {
        String source = """
                sequenceDiagram
                  participant A as Alice
                  A->>B: Hi
                  create participant C as Worker
                  A->>+C: Start
                  create actor D as Donald
                  C->>D: Work
                  destroy C
                  destroy D
                  destroy B
                  A->>A: done
                """;
        MermaidDiagram d = MermaidRenderer.create().render(source);
        assertThat(d.warnings()).isEmpty();
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("Alice", "Hi", "Worker", "Start", "Donald", "Work", "done");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(2.0), d.width() * 2, d.height() * 2);
    }

    @Test
    void invalidP1SequenceInputsAreRejected() {
        List<String> invalid = List.of(
                "sequenceDiagram\n  A->>B: x\n  create participant C\n  A->>B: y\n",
                "sequenceDiagram\n  A->>B: x\n  create participant C\n  A->>B: y\n  A->>C: z\n",
                "sequenceDiagram\n  participant C\n  A->>C: x\n  create participant C\n  A->>C: y\n",
                "sequenceDiagram\n  A->>B: x\n  create participant C\n  C->>C: self\n",
                "sequenceDiagram\n  A->>B: x\n  destroy X\n",
                "sequenceDiagram\n  A->>B: x\n  destroy B\n  destroy B\n",
                "sequenceDiagram\n  A->>B: x\n  destroy B\n  A->>B: y\n",
                "sequenceDiagram\n  A->>B: x\n  destroy B\n  Note right of B: memo\n",
                "sequenceDiagram\n  box G\n    box H\n      participant A\n    end\n  end\n",
                "sequenceDiagram\n  box G\n    participant A\n    A->>A: x\n  end\n",
                "sequenceDiagram\n  box G\n  end\n  A->>B: x\n",
                "sequenceDiagram\n  participant A\n  box G\n    participant A\n  end\n  A->>B: x\n",
                "sequenceDiagram\n  A->>B: x\n  rect notacolor\n    A->>B: y\n  end\n",
                "sequenceDiagram\n  A->>B: x\n  rect rgb(0, 0, 0)\n    A->>B: y\n",
                "sequenceDiagram\n  box G\n    participant A\n  A->>B: x\n",
                "sequenceDiagram\n  autonumber -1\n  A->>B: x\n",
                "sequenceDiagram\n  autonumber 1 0\n  A->>B: x\n",
                "sequenceDiagram\n  autonumber 1.234\n  A->>B: x\n",
                "sequenceDiagram\n  autonumber one two\n  A->>B: x\n",
                "sequenceDiagram\n  A->>B: x\n  option y\n",
                "sequenceDiagram\n  A->>B: x; B->>A: y\n",
                "sequenceDiagram\n  Alice->>()Bob: x\n",
                "sequenceDiagram\n  Alice()->>Bob: x\n",
                "sequenceDiagram\n  A-|B: half\n"
        );
        for (String source : invalid) {
            assertThatThrownBy(() -> MermaidRenderer.create().render(source))
                    .as(source)
                    .isInstanceOf(MermaidParseException.class);
        }
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n  A->>B: x\n  create participant C\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("create")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
    }

    @Test
    void linkDirectivesAreWarnedAndIgnored() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(
                "sequenceDiagram\n  A->>B: x\n  link A: Dashboard @ https://example.com\n");
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.DIRECTIVE_IGNORED);
        assertThat(d.svg()).doesNotContain("https://example.com");
    }

    @Test
    void invalidSequenceInputsReportLineNumbers() {
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("no participants");
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n  A->>B: x\n  loop L\n    A->>B: y\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unclosed loop")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n  A->>B: x\n  end\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("Unexpected 'end'")
                .satisfies(e -> assertThat(((MermaidParseException) e).line()).isEqualTo(3));
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n  A->>B: x\n  else foo\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("else");
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n  A->>B no colon\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> MermaidRenderer.create().render("sequenceDiagram\n  Note over A,B,C: too many\n"))
                .isInstanceOf(MermaidParseException.class)
                .hasMessageContaining("one or two");
    }
}
