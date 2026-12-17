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
package io.github.naofum.mermaid4j.internal.sequence;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SequenceP1LayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx();
        SequenceModel model = SequenceParser.parse(pre, ctx);
        return SequenceLayout.layout(model, ctx);
    }

    private static void collect(SceneNode node, List<SceneNode> out) {
        out.add(node);
        if (node instanceof Group g) {
            for (SceneNode child : g.children()) {
                collect(child, out);
            }
        }
    }

    private static List<SceneNode> allNodes(DiagramLayout layout) {
        List<SceneNode> out = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            collect(node, out);
        }
        return out;
    }

    private static Group messageGroup(DiagramLayout layout, String text) {
        for (SceneNode node : allNodes(layout)) {
            if (node instanceof Group g) {
                for (SceneNode child : g.children()) {
                    if (child instanceof TextNode t) {
                        for (TextNode.Line line : t.lines()) {
                            if (line.text().contains(text)) {
                                return g;
                            }
                        }
                    }
                }
            }
        }
        throw new AssertionError("message group not found: " + text);
    }

    @Test
    void createdParticipantBoxSitsAtCreationMessageAndDestroyEndsLifeline() {
        String source = """
                sequenceDiagram
                  participant A
                  A->>B: hello
                  create participant C as Worker
                  A->>+C: born
                  destroy C
                  A->>B: after
                """;
        DiagramLayout layout = layout(source);
        Group lifelines = (Group) layout.nodes().get(0);
        List<Path> lifePaths = new ArrayList<>();
        for (SceneNode node : lifelines.children()) {
            lifePaths.add(((PathNode) node).path());
        }
        assertThat(lifePaths).hasSize(3);
        double cxA = ((Path.MoveTo) lifePaths.get(0).segments().get(0)).x();
        double cxB = ((Path.MoveTo) lifePaths.get(1).segments().get(0)).x();
        double cxC = ((Path.MoveTo) lifePaths.get(2).segments().get(0)).x();
        assertThat(Math.abs(cxA - cxB)).isGreaterThan(1e-6);
        assertThat(cxC).isGreaterThan(cxB);

        Group born = messageGroup(layout, "born");
        PathNode bornLine = (PathNode) born.children().get(0);
        Path.MoveTo bornMove = (Path.MoveTo) bornLine.path().segments().get(0);
        Path.LineTo bornEnd = (Path.LineTo) bornLine.path().segments().get(1);
        assertThat(bornMove.x()).isCloseTo(cxA, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(bornLine.path().segments()).hasSize(2);

        List<Rect> createdBoxes = new ArrayList<>();
        for (SceneNode node : allNodes(layout)) {
            if (node instanceof RectNode r && r.width() > 30.0) {
                double cy = r.y() + r.height() / 2.0;
                if (Math.abs(cy - bornMove.y()) < 1e-6 && Math.abs(r.x() + r.width() / 2.0 - cxC) < 1e-6) {
                    createdBoxes.add(new Rect(r.x(), r.y(), r.width(), r.height()));
                }
            }
        }
        assertThat(createdBoxes).hasSize(1);
        Rect createdBox = createdBoxes.get(0);
        assertThat(bornEnd.x()).isCloseTo(createdBox.x(), org.assertj.core.data.Offset.offset(1e-6));

        // 生成された C のライフラインは生成ボックスの下端から始まり、破棄位置で終わる
        Path cLife = lifePaths.get(2);
        Path.MoveTo cStart = (Path.MoveTo) cLife.segments().get(0);
        Path.LineTo cEnd = (Path.LineTo) cLife.segments().get(1);
        assertThat(cStart.y()).isCloseTo(createdBox.bottom(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(cEnd.y()).isGreaterThan(cStart.y());
        // A・B のライフラインより早く終端する
        double endB = ((Path.LineTo) lifePaths.get(1).segments().get(1)).y();
        assertThat(cEnd.y()).isLessThan(endB);

        // 破棄 X 印がライフライン終端に描かれる
        boolean crossFound = false;
        for (SceneNode node : allNodes(layout)) {
            if (node instanceof PathNode p && p.path().segments().size() == 4) {
                Path.MoveTo m = (Path.MoveTo) p.path().segments().get(0);
                Path.LineTo l = (Path.LineTo) p.path().segments().get(1);
                double crossX = (m.x() + l.x()) / 2.0;
                double crossY = (m.y() + l.y()) / 2.0;
                if (Math.abs(crossX - cxC) < 1e-6 && Math.abs(crossY - cEnd.y()) < 1e-6) {
                    crossFound = true;
                }
            }
        }
        assertThat(crossFound).isTrue();

        // 破棄された C は下端ヘッダーを描かない（生成ボックスのみ）
        long cHeaderBoxes = 0;
        for (SceneNode node : allNodes(layout)) {
            if (node instanceof RectNode r && r.width() > 30.0
                    && Math.abs(r.x() + r.width() / 2.0 - cxC) < 1e-6) {
                cHeaderBoxes++;
            }
        }
        assertThat(cHeaderBoxes).isEqualTo(1);
        // 通常の A は上下 2 つのヘッダーを持つ
        long aHeaderBoxes = 0;
        for (SceneNode node : allNodes(layout)) {
            if (node instanceof RectNode r && r.width() > 30.0
                    && Math.abs(r.x() + r.width() / 2.0 - cxA) < 1e-6) {
                aHeaderBoxes++;
            }
        }
        assertThat(aHeaderBoxes).isEqualTo(2);
    }

    @Test
    void boxAndNestedRectsRenderBehindMessagesWithExpectedFill() {
        String source = """
                sequenceDiagram
                  box rgba(100, 149, 237, 0.2) Front
                    participant A
                    participant B
                  end
                  rect rgba(0, 255, 0, 0.1)
                    critical C
                      A->>B: in outer
                      rect rgba(0, 0, 255, 0.1)
                        B->>A: in inner
                      end
                    end
                  end
                """;
        DiagramLayout layout = layout(source);
        // 0: box, 1: critical frame, 2: outer rect, 3: inner rect
        Group boxGroup = (Group) layout.nodes().get(0);
        RectNode boxRect = (RectNode) boxGroup.children().get(0);
        assertThat(boxRect.fill().color().hex()).isEqualTo("#6495ed");
        assertThat(boxRect.fill().effectiveAlpha()).isCloseTo(0.2, org.assertj.core.data.Offset.offset(1e-6));
        Group frameGroup = (Group) layout.nodes().get(1);
        RectNode frameRect = (RectNode) frameGroup.children().get(0);
        assertThat(frameRect.fill().color().hex()).isEqualTo("#ffffff");
        Rect outer = rectFromGroup((Group) layout.nodes().get(2));
        Rect inner = rectFromGroup((Group) layout.nodes().get(3));
        assertThat(outer.x()).isLessThan(inner.x());
        assertThat(outer.right()).isGreaterThan(inner.right());
        assertThat(outer.y()).isLessThan(inner.y());
        assertThat(outer.bottom()).isGreaterThan(inner.bottom());
        assertThat(((Fill) ((RectNode) ((Group) layout.nodes().get(2)).children().get(0)).fill()).color().hex())
                .isEqualTo("#00ff00");
        // box タイトルは上端のタイトル帯にあり、参加者列を覆う
        boolean titleFound = false;
        for (SceneNode node : allNodes(layout)) {
            if (node instanceof TextNode t) {
                for (TextNode.Line line : t.lines()) {
                    if (line.text().equals("Front")) {
                        titleFound = true;
                    }
                }
            }
        }
        assertThat(titleFound).isTrue();
    }

    private static Rect rectFromGroup(Group g) {
        RectNode r = (RectNode) g.children().get(0);
        return new Rect(r.x(), r.y(), r.width(), r.height());
    }

    @Test
    void bidirectionalArrowsDrawTwoArrowheadsAndNormalArrowsDrawOne() {
        String source = """
                sequenceDiagram
                  A<<->>B: biSolid
                  B<<-->>A: biDotted
                  A->>B: normal
                """;
        DiagramLayout layout = layout(source);
        assertThat(filledMarkerCount(messageGroup(layout, "biSolid"))).isEqualTo(2);
        assertThat(filledMarkerCount(messageGroup(layout, "biDotted"))).isEqualTo(2);
        assertThat(filledMarkerCount(messageGroup(layout, "normal"))).isEqualTo(1);
    }

    private static long filledMarkerCount(Group group) {
        long count = 0;
        for (SceneNode child : group.children()) {
            if (child instanceof PathNode p && p.fill() != null) {
                count++;
            }
        }
        return count;
    }
}
