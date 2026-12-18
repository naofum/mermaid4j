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

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RenderingRobustnessTest {

    private static final String FLOW = "flowchart LR\n  A[開始] --> B{判定}\n  B -->|Yes| C((完了))\n  B -.->|No| A\n";
    private static final String SEQ = "sequenceDiagram\n  autonumber\n  participant A as Alice\n  actor B as Bob\n  A->>+B: こんにちは\n  Note over A,B: メモ<br>2行目\n  alt ok\n    B-->>-A: 了解\n  else ng\n    B--xA: 失敗\n  end\n";
    private static final String PIE = "pie showData\n  title 割合\n  \"A\" : 30\n  \"B\" : 45\n  \"C\" : 25\n";
    private static final String CLASS = "classDiagram\n  class A {\n    +int x\n  }\n  class B\n  A <|-- B : rel\n";
    private static final String STATE = "stateDiagram-v2\n  [*] --> A\n  A --> B : go\n  state B {\n    [*] --> C\n  }\n  B --> [*]\n";
    private static final String ER = "erDiagram\n  A ||--o{ B : has\n  A {\n    string name PK\n  }\n";
    private static final String GANTT = "gantt\n  title Plan\n  dateFormat YYYY-MM-DD\n  section Work\n  Design :done, d1, 2026-01-05, 3d\n  Build :active, b1, after d1, 4d\n  Release :milestone, m1, after b1, 0d\n";
    private static final String MINDMAP = "mindmap\n  root((中心))\n    branchA[左枝]\n      leafA1(葉1)\n      leafA2((葉2))\n    branchB{{右枝}}\n      leafB1)雲(\n      leafB2))バースト((\n";
    private static final String JOURNEY = "journey\n  title 一日\n  section 出社\n    お茶: 5: 自分\n    仕事: 2: 自分, 猫\n  section 帰宅\n    座る: 4: 自分\n";
    private static final String GITGRAPH = "gitGraph LR:\n  commit id: \"init\"\n  branch develop\n  commit id: \"dev\"\n  checkout main\n  commit\n  merge develop tag: \"v1\"\n";
    private static final String TIMELINE = "timeline LR\n  title 年表\n  section 2000年代\n    2002 : ブログ : RSS\n    2004 : SNS\n         : 動画共有\n  section 2010年代\n    2015 : モバイル\n";
    private static final String QUADRANT = "quadrantChart\n  title 象限\n  x-axis 低い --> 高い\n  y-axis 下 --> 上\n  quadrant-1 右上\n  quadrant-2 左上\n  quadrant-3 左下\n  quadrant-4 右下\n  A: [0.25, 0.75]\n  B:::c: [0.75, 0.25]\n  classDef c color: #109060, radius: 6\n";
    private static final String REQUIREMENT = "requirementDiagram\n  direction LR\n  requirement req1 {\n    id: 1\n    text: 要件テスト\n    risk: high\n    verifymethod: test\n  }\n  element elem1 {\n    type: simulation\n  }\n  elem1 - satisfies -> req1\n";
    private static final String C4 = "C4Context\n  title システム構成\n  Enterprise_Boundary(b0, \"社内\") {\n    Person(user, \"利用者\", \"説明\")\n    System(sys, \"業務システム\", \"基幹\")\n  }\n  System_Ext(ext, \"外部API\")\n  Rel(user, sys, \"使う\", \"HTTPS\")\n  BiRel(sys, ext, \"連携\")\n";
    private static final String SANKEY = "sankey-beta\n\nVisits,Sign-ups,40\nVisits,Bounce,60\nSign-ups,Trial,25\nSign-ups,Drop-off,15\nTrial,Paid,10\nTrial,Churn,15\n";
    private static final String XYCHART = "xychart\n  x-axis [A, B, C]\n  y-axis \"Value\" 0 --> 10\n  bar \"Bars\" [2, 5, 8]\n  line \"Line\" [1, 4, 9]\n";
    private static final String RADAR = "radar\n  axis A, B, C\n  curve c1{1, 2, 3}\n  curve c2{3, 2, 1}\n";
    private static final String TREEMAP = "treemap\n\"Root\"\n  \"A\": 10\n  \"B\": 20\n";
    private static final String BLOCK = "block\n  columns 2\n  a[\"開始\"] b[\"終了\"]\n  a --> b\n";
    private static final String ARCHITECTURE = "architecture-beta\n  group api(cloud)[API]\n  service web(server)[Web] in api\n  service app(server)[App] in api\n  web:R --> L:app\n";
    private static final String PACKET = "packet-beta\n  title UDP\n  +16: \"Source Port\"\n  +16: \"Destination Port\"\n  32-47: \"Length\"\n  +16: \"Checksum\"\n";
    private static final String KANBAN = "kanban\n  todo[Todo]\n    task[Task]@{ assigned: 'knsv', priority: 'High' }\n  done[Done]\n    [Release]\n";

    @Test
    void repeatedAndConcurrentRenderingIsDeterministic() throws Exception {
        MermaidRenderer renderer = MermaidRenderer.builder().fontFamily("sans-serif").build();
        String expectedFlow = renderer.render(FLOW).svg();
        String expectedSeq = renderer.render(SEQ).svg();
        String expectedPie = renderer.render(PIE).svg();
        String expectedClass = renderer.render(CLASS).svg();
        String expectedState = renderer.render(STATE).svg();
        String expectedEr = renderer.render(ER).svg();
        String expectedGantt = renderer.render(GANTT).svg();
        String expectedMindmap = renderer.render(MINDMAP).svg();
        String expectedJourney = renderer.render(JOURNEY).svg();
        String expectedGitGraph = renderer.render(GITGRAPH).svg();
        String expectedTimeline = renderer.render(TIMELINE).svg();
        String expectedQuadrant = renderer.render(QUADRANT).svg();
        String expectedRequirement = renderer.render(REQUIREMENT).svg();
        String expectedC4 = renderer.render(C4).svg();
        String expectedSankey = renderer.render(SANKEY).svg();
        String expectedXychart = renderer.render(XYCHART).svg();
        String expectedRadar = renderer.render(RADAR).svg();
        String expectedTreemap = renderer.render(TREEMAP).svg();
        String expectedBlock = renderer.render(BLOCK).svg();
        String expectedArchitecture = renderer.render(ARCHITECTURE).svg();
        String expectedPacket = renderer.render(PACKET).svg();
        String expectedKanban = renderer.render(KANBAN).svg();
        String[] sources = {FLOW, SEQ, PIE, CLASS, STATE, ER, GANTT, MINDMAP, JOURNEY, GITGRAPH, TIMELINE, QUADRANT,
                REQUIREMENT, C4, SANKEY, XYCHART, RADAR, TREEMAP, BLOCK, ARCHITECTURE, PACKET, KANBAN};
        String[] expectedSvgs = {expectedFlow, expectedSeq, expectedPie, expectedClass, expectedState, expectedEr,
                expectedGantt, expectedMindmap, expectedJourney, expectedGitGraph, expectedTimeline, expectedQuadrant,
                expectedRequirement, expectedC4, expectedSankey, expectedXychart, expectedRadar, expectedTreemap,
                expectedBlock, expectedArchitecture, expectedPacket, expectedKanban};
        ExecutorService pool = Executors.newFixedThreadPool(22);
        try {
            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < 132; i++) {
                final int k = i % 22;
                tasks.add(() -> renderer.render(sources[k]).svg());
            }
            List<Future<String>> futures = pool.invokeAll(tasks);
            for (int i = 0; i < futures.size(); i++) {
                assertThat(futures.get(i).get()).isEqualTo(expectedSvgs[i % 22]);
            }
        } finally {
            pool.shutdownNow();
        }
        for (int i = 0; i < 5; i++) {
            assertThat(renderer.render(FLOW).svg()).isEqualTo(expectedFlow);
        }
    }

    @Test
    void allThemesRenderAllTwentyTwoDiagrams() throws Exception {
        for (Theme theme : Theme.values()) {
            MermaidRenderer r = MermaidRenderer.builder().theme(theme).build();
            for (String src : List.of(FLOW, SEQ, PIE, CLASS, STATE, ER, GANTT, MINDMAP, JOURNEY, GITGRAPH,
                    TIMELINE, QUADRANT, REQUIREMENT, C4, SANKEY, XYCHART, RADAR, TREEMAP, BLOCK, ARCHITECTURE,
                    PACKET, KANBAN)) {
                MermaidDiagram d = r.render(src);
                TestSupport.assertCompatibleSvg(d);
                if ((theme == Theme.REDUX || theme == Theme.REDUX_DARK) && !src.equals(QUADRANT)) {
                    TestSupport.assertGrayscaleSvg(d.svg());
                }
                TestSupport.assertPng(d.png(1.0), d.width(), d.height());
            }
        }
        MermaidDiagram dark = MermaidRenderer.builder().theme(Theme.DARK).build().render(FLOW);
        assertThat(dark.svg()).contains("fill=\"#1f2020\"");
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(dark.png(1.0)));
        assertThat(new Color(img.getRGB(0, 0))).isEqualTo(Color.decode("#1f2020"));

        MermaidDiagram redux = MermaidRenderer.builder().theme(Theme.REDUX).build().render(FLOW);
        assertThat(redux.svg()).contains("fill=\"#ffffff\"");
        TestSupport.assertGrayscaleSvg(redux.svg());
        MermaidDiagram reduxDark = MermaidRenderer.builder().theme(Theme.REDUX_DARK).build().render(FLOW);
        assertThat(reduxDark.svg()).contains("fill=\"#1c1c1c\"");
        TestSupport.assertGrayscaleSvg(reduxDark.svg());
    }

    @Test
    void pngScalesAndDimensionsAreCorrect() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(FLOW);
        for (double scale : new double[] {0.25, 0.5, 1.0, 1.5, 2.0, 4.0}) {
            int w = Math.max(1, (int) Math.ceil(d.width() * scale));
            int h = Math.max(1, (int) Math.ceil(d.height() * scale));
            BufferedImage img = TestSupport.assertPng(d.png(scale), w, h);
            assertThat(img.getWidth()).isEqualTo(w);
        }
    }

    @Test
    void pngBackgroundOpaqueForDefaultTheme() throws Exception {
        MermaidDiagram d = MermaidRenderer.create().render(PIE);
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(d.png(1.0)));
        Color corner = new Color(img.getRGB(0, 0), true);
        assertThat(corner.getAlpha()).isEqualTo(255);
        assertThat(corner.getRGB() & 0xffffff).isEqualTo(0xffffff);
    }

    @Test
    void xmlSpecialCharactersControlCharactersAndEmojiAreHandledSafely() throws Exception {
        String source = "flowchart LR\n  A[\"<b>& ' \\\" テスト😀\"] --> B[通常]\n";
        MermaidDiagram d = MermaidRenderer.create().render(source);
        TestSupport.assertCompatibleSvg(d);
        String text = TestSupport.allText(TestSupport.parse(d.svg()));
        assertThat(text).contains("& '", "テスト😀").doesNotContain("<b>");

        String control = "flowchart LR\n  A[改行\u0001制御] --> B\n";
        MermaidDiagram d2 = MermaidRenderer.create().render(control);
        TestSupport.assertCompatibleSvg(d2);
        assertThat(d2.svg()).doesNotContain("\u0001");

        String cjk = "sequenceDiagram\n  participant 日本 as 東京<br>本社\n  東京->>大阪: テスト😀\n";
        MermaidDiagram d3 = MermaidRenderer.create().render(cjk);
        TestSupport.assertCompatibleSvg(d3);
        TestSupport.assertPng(d3.png(1.0), d3.width(), d3.height());
    }

    @Test
    void missingFontFallsBackWithWarningButKeepsFontFamilyInSvg() throws Exception {
        MermaidDiagram d = MermaidRenderer.builder().fontFamily("DefinitelyNotInstalledFontXYZ123").build().render(FLOW);
        assertThat(d.warnings()).extracting(RenderWarning::code).contains(WarningCodes.FONT_FALLBACK);
        assertThat(d.svg()).contains("font-family=\"DefinitelyNotInstalledFontXYZ123\"");
        TestSupport.assertCompatibleSvg(d);
        TestSupport.assertPng(d.png(1.0), d.width(), d.height());
    }

    @Test
    void genericSansSerifHasNoFallbackWarning() {
        MermaidDiagram d = MermaidRenderer.builder().fontFamily("sans-serif").build().render(FLOW);
        assertThat(d.warnings()).isEmpty();
    }

    @Test
    void largeFlowchartWithinLimitsRendersQuickly() {
        StringBuilder sb = new StringBuilder("flowchart LR\n");
        for (int i = 0; i < 60; i++) {
            sb.append("  N").append(i).append("[ノード").append(i).append("] --> N").append(i + 1).append('\n');
        }
        long start = System.nanoTime();
        MermaidDiagram d = MermaidRenderer.create().render(sb.toString());
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertThat(d.width()).isPositive();
        assertThat(ms).as("render took %d ms", ms).isLessThan(5000);
    }

    @Test
    void oversizedSourceIsRejectedAsRenderException() {
        String huge = "flowchart LR\n" + "A".repeat(1_100_000);
        assertThatThrownBy(() -> MermaidRenderer.create().render(huge))
                .isInstanceOf(MermaidRenderException.class)
                .hasMessageContaining("maximum length");
    }
}
