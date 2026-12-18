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
package io.github.naofum.mermaid4j.md2doc4j;

import io.github.naofum.md2doc4j.Md2Docx;
import io.github.naofum.md2doc4j.spi.DiagramRenderException;
import io.github.naofum.md2doc4j.spi.DiagramRenderer;
import io.github.naofum.md2doc4j.spi.DiagramRequest;
import io.github.naofum.md2doc4j.spi.RenderedDiagram;
import io.github.naofum.mermaid4j.MermaidParseException;
import io.github.naofum.mermaid4j.UnsupportedDiagramException;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Mermaid4jDiagramRendererTest {

    private static final String FLOW = "flowchart LR\n  A[開始] --> B[終了]\n";
    private static final String SEQ = "sequenceDiagram\n  A->>B: こんにちは\n  B-->>A: 応答\n";
    private static final String PIE = "pie showData\n  title 割合\n  \"A\" : 30\n  \"B\" : 70\n";
    private static final String CLASS = "classDiagram\n  class Animal {\n    +String name\n    +eat() void\n  }\n  Animal <|-- Duck\n";
    private static final String STATE = "stateDiagram-v2\n  [*] --> Idle\n  Idle --> Running : start\n  Running --> [*]\n  state \"待機中\" as Idle\n";
    private static final String ER = "erDiagram\n  CUSTOMER ||--o{ ORDER : places\n  CUSTOMER {\n    string name PK\n  }\n";
    private static final String GANTT = "gantt\n  title リリース計画\n  dateFormat YYYY-MM-DD\n  section 実装\n  設計 :done, d1, 2026-01-05, 3d\n  コーディング :active, c1, after d1, 4d\n";
    private static final String MINDMAP = "mindmap\n  root((計画))\n    scope[範囲]\n      features(機能)\n    schedule{{予定}}\n      phase1)設計(\n      phase2))実装((\n";
    private static final String JOURNEY = "journey\n  title ある一日\n  section 出社\n    お茶: 5: 自分\n    仕事: 2: 自分, 猫\n  section 帰宅\n    座る: 4: 自分\n";
    private static final String GITGRAPH = "gitGraph TB:\n  commit id: \"init\"\n  branch develop\n  commit id: \"dev\"\n  checkout main\n  commit\n  merge develop tag: \"v1\"\n";
    private static final String TIMELINE = "timeline LR\n  title 技術の歩み\n  section 2000年代\n    2002 : ブログ : RSS\n    2015 : モバイル\n";
    private static final String QUADRANT = "quadrantChart\n  title 到達度と反応\n  x-axis 低い --> 高い\n  y-axis 下 --> 上\n  quadrant-1 拡大\n  quadrant-2 宣伝\n  quadrant-3 再評価\n  quadrant-4 改善\n  A: [0.25, 0.75]\n  B:::c: [0.75, 0.25] radius: 6\n  classDef c color: #109060\n";
    private static final String REQUIREMENT = "requirementDiagram\n  direction LR\n  requirement req1 {\n    id: 1\n    text: 要件テスト\n    risk: high\n    verifymethod: test\n  }\n  element elem1 {\n    type: simulation\n  }\n  elem1 - satisfies -> req1\n";
    private static final String C4 = "C4Context\n  title システム構成\n  Enterprise_Boundary(b0, \"社内\") {\n    Person(user, \"利用者\")\n    System(sys, \"業務システム\")\n  }\n  System_Ext(ext, \"外部API\")\n  Rel(user, sys, \"使う\", \"HTTPS\")\n  BiRel(sys, ext, \"連携\")\n";
    private static final String SANKEY = "sankey-beta\n\nVisits,Sign-ups,40\nVisits,Bounce,60\nSign-ups,Trial,25\nSign-ups,Drop-off,15\nTrial,Paid,10\nTrial,Churn,15\n";
    private static final String XYCHART = "xychart-beta\n  x-axis [A, B, C]\n  y-axis \"Value\" 0 --> 10\n  bar \"Bars\" [2, 5, 8]\n  line \"Line\" [1, 4, 9]\n";
    private static final String RADAR = "radar\n  axis A, B, C\n  curve c1{1, 2, 3}\n  curve c2{3, 2, 1}\n";
    private static final String TREEMAP = "treemap\n\"Root\"\n  \"A\": 10\n  \"B\": 20\n";
    private static final String BLOCK = "block\n  columns 2\n  a[\"ブロックA\"] b[\"ブロックB\"]\n  a --> b\n";
    private static final String ARCHITECTURE = "architecture-beta\n  group api(cloud)[API]\n  service web(server)[Web] in api\n  service app(server)[App] in api\n  web:R --> L:app\n";
    private static final String PACKET = "packet-beta\n  title UDP\n  +16: \"Source Port\"\n  +16: \"Destination Port\"\n  32-47: \"Length\"\n  +16: \"Checksum\"\n";
    private static final String KANBAN = "kanban\n  todo[Todo]\n    task[Task]@{ assigned: 'knsv', priority: 'High' }\n  done[Done]\n    [Release]\n";

    @Test
    void serviceLoaderDiscoversRendererAndMetadataIsCorrect() {
        assertThat(ServiceLoader.load(DiagramRenderer.class))
                .anyMatch(r -> r instanceof Mermaid4jDiagramRenderer && r.name().equals("mermaid4j"));
        Mermaid4jDiagramRenderer r = new Mermaid4jDiagramRenderer();
        assertThat(r.name()).isEqualTo("mermaid4j");
        assertThat(r.supports("mermaid")).isTrue();
        assertThat(r.supports("MERMAID")).isTrue();
        assertThat(r.supports("plantuml")).isFalse();
        assertThat(r.supports(null)).isFalse();
        assertThat(r.isAvailable()).isTrue();
        assertThat(r.priority()).isEqualTo(50);
        assertThat(r.cacheKey()).startsWith("mermaid4j/").endsWith("/" + Mermaid4jDiagramRenderer.RENDERER_REVISION + "/png@2");
        r.prepare();
    }

    @Test
    void rendersAllTwentyTwoDiagramTypesWithPngAndSvg() throws Exception {
        Mermaid4jDiagramRenderer r = new Mermaid4jDiagramRenderer();
        for (String source : new String[] {FLOW, SEQ, PIE, CLASS, STATE, ER, GANTT, MINDMAP, JOURNEY, GITGRAPH,
                TIMELINE, QUADRANT, REQUIREMENT, C4, SANKEY, XYCHART, RADAR, TREEMAP, BLOCK, ARCHITECTURE,
                PACKET, KANBAN}) {
            RenderedDiagram out = r.render(new DiagramRequest("mermaid", source));
            assertThat(out.png()).isNotEmpty();
            assertThat(out.svg()).contains("<svg").contains("</svg>");
            assertThat(out.width()).isPositive();
            assertThat(out.height()).isPositive();
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(out.png()));
            assertThat(img.getWidth()).isEqualTo(out.width() * 2);
            assertThat(img.getHeight()).isEqualTo(out.height() * 2);
            assertThat(out.svg()).contains("width=\"" + out.width() + "\" height=\"" + out.height() + "\"");
            assertThat(out.svg()).contains("viewBox=\"0 0 " + out.width() + " " + out.height() + "\"");
        }
    }

    @Test
    void mapsThemeFontAndSizeOptionsAndFallsBackForInvalidValues() throws Exception {
        Mermaid4jDiagramRenderer r = new Mermaid4jDiagramRenderer();
        Map<String, String> options = new HashMap<>();
        options.put(DiagramRequest.THEME, "FOREST");
        options.put(DiagramRequest.FONT_FAMILY, "Meiryo, sans-serif");
        options.put(DiagramRequest.FONT_SIZE, "20");
        RenderedDiagram forest = r.render(new DiagramRequest("mermaid", FLOW, Duration.ofSeconds(10), options));
        assertThat(forest.svg()).contains("fill=\"#cde498\"").contains("font-family=\"Meiryo, sans-serif\"")
                .contains("font-size=\"20\"");

        Map<String, String> bad = new HashMap<>();
        bad.put(DiagramRequest.THEME, "not-a-theme");
        bad.put(DiagramRequest.FONT_FAMILY, "bad\u0001font");
        bad.put(DiagramRequest.FONT_SIZE, "999");
        RenderedDiagram fallback = r.render(new DiagramRequest("mermaid", FLOW, Duration.ZERO, bad));
        assertThat(fallback.svg()).contains("fill=\"#ececff\"").contains("font-family=\"sans-serif\"");

        Map<String, String> dark = Map.of(DiagramRequest.THEME, "dark");
        RenderedDiagram darkOut = r.render(new DiagramRequest("mermaid", FLOW, Duration.ofSeconds(10), dark));
        assertThat(darkOut.svg()).contains("fill=\"#1f2020\"");

        Map<String, String> redux = Map.of(DiagramRequest.THEME, "REDUX");
        RenderedDiagram reduxOut = r.render(new DiagramRequest("mermaid", FLOW, Duration.ofSeconds(10), redux));
        assertThat(reduxOut.svg()).contains("fill=\"#ffffff\"").doesNotContain("fill=\"#ececff\"");
        Map<String, String> reduxDark = Map.of(DiagramRequest.THEME, "redux-dark");
        RenderedDiagram reduxDarkOut = r.render(new DiagramRequest("mermaid", FLOW, Duration.ofSeconds(10), reduxDark));
        assertThat(reduxDarkOut.svg()).contains("fill=\"#1c1c1c\"");

        Map<String, String> base = Map.of(DiagramRequest.THEME, "base");
        RenderedDiagram baseOut = r.render(new DiagramRequest("mermaid", FLOW, Duration.ofSeconds(10), base));
        assertThat(baseOut.svg()).contains("fill=\"#f4f4f4\"", "fill=\"#fff4dd\"");

        String handSource = "---\nconfig:\n  look: handDrawn\n---\n" + FLOW;
        RenderedDiagram hand = r.render(new DiagramRequest("mermaid", handSource, Duration.ofSeconds(10), Map.of()));
        RenderedDiagram classic = r.render(new DiagramRequest("mermaid", FLOW, Duration.ofSeconds(10), Map.of()));
        assertThat(hand.svg()).isNotEqualTo(classic.svg()).contains("stroke-opacity=\"0.55\"");
    }

    @Test
    void parseAndUnsupportedDiagramErrorsAreWrappedInDiagramRenderException() {
        Mermaid4jDiagramRenderer r = new Mermaid4jDiagramRenderer();
        assertThatThrownBy(() -> r.render(new DiagramRequest("mermaid", "flowchart LR\n  A[unterminated --> B\n")))
                .isInstanceOf(DiagramRenderException.class)
                .hasMessageContaining("line 2")
                .hasCauseInstanceOf(MermaidParseException.class);
        assertThatThrownBy(() -> r.render(new DiagramRequest("mermaid", "flowchart-elk\n  A --> B\n")))
                .isInstanceOf(DiagramRenderException.class)
                .hasMessageContaining("flowchart-elk")
                .hasCauseInstanceOf(UnsupportedDiagramException.class);
        assertThatThrownBy(() -> r.render(null)).isInstanceOf(DiagramRenderException.class);
    }

    @Test
    void concurrentRenderingIsSafe() throws Exception {
        Mermaid4jDiagramRenderer r = new Mermaid4jDiagramRenderer();
        RenderedDiagram expected = r.render(new DiagramRequest("mermaid", SEQ));
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            java.util.List<java.util.concurrent.Callable<String>> tasks = new java.util.ArrayList<>();
            for (int i = 0; i < 12; i++) {
                tasks.add(() -> r.render(new DiagramRequest("mermaid", SEQ)).svg());
            }
            for (java.util.concurrent.Future<String> f : pool.invokeAll(tasks)) {
                assertThat(f.get()).isEqualTo(expected.svg());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void md2doc4jConvertsMarkdownWithAllTwentyTwoDiagramsToDocx() throws Exception {
        String markdown = """
                # mermaid4j テスト

                ```mermaid
                flowchart LR
                  A[開始] --> B[終了]
                ```

                ```mermaid
                sequenceDiagram
                  A->>B: こんにちは
                  B-->>A: 応答
                ```

                ```mermaid
                pie title 割合
                  "A" : 30
                  "B" : 70
                ```

                ```mermaid
                classDiagram
                  class Animal {
                    +String name
                    +eat() void
                  }
                  Animal <|-- Duck
                ```

                ```mermaid
                stateDiagram-v2
                  [*] --> Idle
                  Idle --> Running : start
                  Running --> [*]
                  state "待機中" as Idle
                ```

                ```mermaid
                erDiagram
                  CUSTOMER ||--o{ ORDER : places
                  CUSTOMER {
                    string name PK
                  }
                ```

                ```mermaid
                gantt
                  title リリース計画
                  dateFormat YYYY-MM-DD
                  section 実装
                  設計 :done, d1, 2026-01-05, 3d
                  コーディング :active, c1, after d1, 4d
                ```

                ```mermaid
                mindmap
                  root((計画))
                    scope[範囲]
                      features(機能)
                ```

                ```mermaid
                journey
                  title ある一日
                  section 出社
                    仕事: 2: 自分
                ```

                ```mermaid
                gitGraph LR:
                  commit id: "init"
                  branch develop
                  commit id: "feature"
                  checkout main
                  merge develop tag: "v1"
                ```

                ```mermaid
                timeline LR
                  title 技術の歩み
                  section 2000年代
                    2002 : ブログ : RSS
                    2015 : モバイル
                ```

                ```mermaid
                quadrantChart
                  title 到達度と反応
                  x-axis 低い --> 高い
                  y-axis 下 --> 上
                  quadrant-1 拡大
                  quadrant-2 宣伝
                  quadrant-3 再評価
                  quadrant-4 改善
                  A: [0.25, 0.75]
                ```

                ```mermaid
                requirementDiagram
                  direction LR
                  requirement req1 {
                    id: 1
                    text: 要件テスト
                    risk: high
                    verifymethod: test
                  }
                  element elem1 {
                    type: simulation
                  }
                  elem1 - satisfies -> req1
                ```

                ```mermaid
                C4Context
                  title システム構成
                  Enterprise_Boundary(b0, "社内") {
                    Person(user, "利用者")
                    System(sys, "業務システム")
                  }
                  System_Ext(ext, "外部API")
                  Rel(user, sys, "使う", "HTTPS")
                ```

                ```mermaid
                sankey-beta

                Visits,Sign-ups,40
                Visits,Bounce,60
                Sign-ups,Trial,25
                Sign-ups,Drop-off,15
                Trial,Paid,10
                Trial,Churn,15
                ```

                ```mermaid
                xychart-beta
                  x-axis [A, B, C]
                  y-axis "Value" 0 --> 10
                  bar "Bars" [2, 5, 8]
                  line "Line" [1, 4, 9]
                ```

                ```mermaid
                radar
                  axis A, B, C
                  curve c1{1, 2, 3}
                  curve c2{3, 2, 1}
                ```

                ```mermaid
                block
                  columns 2
                  a["ブロックA"] b["ブロックB"]
                  a --> b
                ```

                ```mermaid
                architecture-beta
                  group 基盤(cloud)[基盤システム]
                  service web(server)[Web画面] in 基盤
                  service app(server)[App処理] in 基盤
                  web:R --> L:app
                ```

                ```mermaid
                packet-beta
                  title UDP
                  +16: "送信元ポート"
                  +16: "宛先ポート"
                  32-47: "長さ"
                ```

                ```mermaid
                kanban
                  todo[Todo]
                    docs[Create Documentation]@{ assigned: 'knsv', priority: 'High' }
                  done[Done]
                    [Release]
                ```

                ```mermaid
                treemap
                "Root"
                  "A": 10
                  "B": 20
                ```
                """;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Md2Docx.builder().diagramRenderer("mermaid4j").build().convert(markdown, out);
        byte[] docx = out.toByteArray();
        int pngCount = 0;
        int svgCount = 0;
        String allSvg = "";
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().equals("word/document.xml")) {
                    String documentXml = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                    assertThat(documentXml).contains("svgBlip")
                            .contains("{96DAC541-7B7A-43D3-8B79-37D633B846F1}");
                }
                if (entry.getName().startsWith("word/media/") && entry.getName().endsWith(".png")) {
                    byte[] png = zip.readAllBytes();
                    assertThat(png[0] & 0xff).isEqualTo(0x89);
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
                    assertThat(img).isNotNull();
                    pngCount++;
                } else if (entry.getName().startsWith("word/media/") && entry.getName().endsWith(".svg")) {
                    String svg = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                    assertThat(svg).contains("<svg").doesNotContain("<foreignObject").doesNotContain("<script");
                    svgCount++;
                    allSvg += svg;
                }
            }
        }
        assertThat(pngCount).isEqualTo(22);
        assertThat(svgCount).isEqualTo(22);
        assertThat(allSvg).contains("開始").contains("こんにちは").contains("割合").contains("Animal")
                .contains("待機中").contains("CUSTOMER").contains("リリース計画").contains("範囲").contains("機能")
                .contains("出社").contains("仕事").contains("init").contains("develop").contains("ブログ")
                .contains("モバイル").contains("到達度").contains("拡大").contains("req1").contains("satisfies")
                .contains("利用者").contains("使う").contains("Visits").contains("Sign-ups")
                .contains("Bars").contains("Line").contains("c1").contains("c2")
                .contains("ブロックA").contains("ブロックB")
                .contains("基盤システム").contains("Web画面").contains("App処理")
                .contains("送信元ポート").contains("宛先ポート").contains("長さ")
                .contains("Create Documentation").contains("assigned: knsv")
                .contains("Root").contains("A").contains("B");
    }
}
