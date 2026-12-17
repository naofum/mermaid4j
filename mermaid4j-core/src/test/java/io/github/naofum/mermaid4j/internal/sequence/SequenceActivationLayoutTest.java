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

class SequenceActivationLayoutTest {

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

    private static List<Double> centers(DiagramLayout layout) {
        Group lifelines = (Group) layout.nodes().get(0);
        List<Double> centers = new ArrayList<>();
        for (SceneNode node : lifelines.children()) {
            PathNode path = (PathNode) node;
            Path.MoveTo move = (Path.MoveTo) path.path().segments().get(0);
            centers.add(move.x());
        }
        return centers;
    }

    private static List<Rect> activationBars(DiagramLayout layout, int count) {
        List<Rect> bars = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Group group = (Group) layout.nodes().get(1 + i);
            RectNode r = (RectNode) group.children().get(0);
            bars.add(new Rect(r.x(), r.y(), r.width(), r.height()));
        }
        return bars;
    }

    private static double[] activeEdges(List<Rect> bars, double y) {
        double left = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        for (Rect b : bars) {
            if (y >= b.y() - 1e-6 && y <= b.bottom() + 1e-6) {
                left = Math.min(left, b.x());
                right = Math.max(right, b.right());
            }
        }
        if (!Double.isFinite(left)) {
            return null;
        }
        return new double[] {left, right};
    }

    @Test
    void messagesUseActivationBarEdgesForSourceTargetAndSelfLoops() {
        String source = """
                sequenceDiagram
                  participant A
                  participant B
                  participant C
                  A->>B: before activation
                  A->>+B: outer
                  B->>+B: nested
                  B->>C: rightward
                  C->>B: leftward
                  B->>A: finish
                """;
        DiagramLayout layout = layout(source);
        List<Double> centers = centers(layout);
        assertThat(centers).hasSize(3);
        double ca = centers.get(0);
        double cb = centers.get(1);
        double cc = centers.get(2);
        List<Rect> bars = activationBars(layout, 2);
        assertThat(bars).hasSize(2);
        double barLeft = bars.stream().mapToDouble(Rect::x).min().orElseThrow();
        double barRight = bars.stream().mapToDouble(Rect::right).max().orElseThrow();
        assertThat(barLeft).isCloseTo(cb - 5.0, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(barRight).isCloseTo(cb + 11.0, org.assertj.core.data.Offset.offset(1e-6));

        int base = 1 + bars.size();
        // 1. アクティベーション前: 中心から中心
        Group before = (Group) layout.nodes().get(base);
        PathNode beforeLine = (PathNode) before.children().get(0);
        Path.MoveTo bm = (Path.MoveTo) beforeLine.path().segments().get(0);
        Path.LineTo bl = (Path.LineTo) beforeLine.path().segments().get(1);
        assertThat(bm.x()).isCloseTo(ca, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(bl.x()).isCloseTo(cb, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(bm.y()).isCloseTo(bl.y(), org.assertj.core.data.Offset.offset(1e-6));

        // 2. ターゲットの + アクティベーション: ターゲットは左端
        Group outer = (Group) layout.nodes().get(base + 1);
        PathNode outerLine = (PathNode) outer.children().get(0);
        Path.MoveTo om = (Path.MoveTo) outerLine.path().segments().get(0);
        Path.LineTo ol = (Path.LineTo) outerLine.path().segments().get(1);
        assertThat(om.x()).isCloseTo(ca, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(ol.x()).isCloseTo(barLeft, org.assertj.core.data.Offset.offset(1e-6));
        PathNode outerArrow = (PathNode) outer.children().get(1);
        Path.MoveTo outerTip = (Path.MoveTo) outerArrow.path().segments().get(0);
        assertThat(outerTip.x()).isCloseTo(barLeft, org.assertj.core.data.Offset.offset(1e-6));

        // 3. 自己メッセージ: 入れ子バーの右端から外側へループし、ラベルも同じだけ右へ移動する
        Group nested = (Group) layout.nodes().get(base + 2);
        PathNode nestedLine = (PathNode) nested.children().get(0);
        Path.MoveTo nm = (Path.MoveTo) nestedLine.path().segments().get(0);
        Path.CubicTo nc = (Path.CubicTo) nestedLine.path().segments().get(
                nestedLine.path().segments().size() - 1);
        double selfMid = (nm.y() + nc.y()) / 2.0;
        double[] selfEdges = activeEdges(bars, selfMid);
        assertThat(selfEdges).isNotNull();
        assertThat(nm.x()).isCloseTo(selfEdges[1], org.assertj.core.data.Offset.offset(1e-6));
        assertThat(nc.x()).isCloseTo(selfEdges[1], org.assertj.core.data.Offset.offset(1e-6));
        assertThat(nm.x()).isGreaterThan(cb);
        TextNode nestedLabel = (TextNode) nested.children().get(2);
        assertThat(nestedLabel.anchorX()).isCloseTo(selfEdges[1] + 32.0,
                org.assertj.core.data.Offset.offset(1e-6));

        // 4. 右向き送信: ソースは有効なバー全体の右端
        Group rightward = (Group) layout.nodes().get(base + 3);
        PathNode rightLine = (PathNode) rightward.children().get(0);
        Path.MoveTo rm = (Path.MoveTo) rightLine.path().segments().get(0);
        Path.LineTo rl = (Path.LineTo) rightLine.path().segments().get(1);
        double[] rightEdges = activeEdges(bars, rm.y());
        assertThat(rm.x()).isCloseTo(rightEdges[1], org.assertj.core.data.Offset.offset(1e-6));
        assertThat(rl.x()).isCloseTo(cc, org.assertj.core.data.Offset.offset(1e-6));

        // 5. 左向き受信: ターゲットは有効なバー全体の右端
        Group leftward = (Group) layout.nodes().get(base + 4);
        PathNode leftLine = (PathNode) leftward.children().get(0);
        Path.MoveTo lm = (Path.MoveTo) leftLine.path().segments().get(0);
        Path.LineTo ll = (Path.LineTo) leftLine.path().segments().get(1);
        double[] leftEdges = activeEdges(bars, lm.y());
        assertThat(lm.x()).isCloseTo(cc, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(ll.x()).isCloseTo(leftEdges[1], org.assertj.core.data.Offset.offset(1e-6));

        // 6. 左向き送信: ソースは有効なバー全体の左端
        Group finish = (Group) layout.nodes().get(base + 5);
        PathNode finishLine = (PathNode) finish.children().get(0);
        Path.MoveTo fm = (Path.MoveTo) finishLine.path().segments().get(0);
        Path.LineTo fl = (Path.LineTo) finishLine.path().segments().get(1);
        double[] finishEdges = activeEdges(bars, fm.y());
        assertThat(fm.x()).isCloseTo(finishEdges[0], org.assertj.core.data.Offset.offset(1e-6));
        assertThat(fm.x()).isCloseTo(barLeft, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(fl.x()).isCloseTo(ca, org.assertj.core.data.Offset.offset(1e-6));
    }

    @Test
    void activationSuffixesUseBarEdgesOnBothEnds() {
        String source = """
                sequenceDiagram
                  participant A
                  participant B
                  A->>+B: call
                  B-->>-A: reply
                """;
        DiagramLayout layout = layout(source);
        List<Double> centers = centers(layout);
        double ca = centers.get(0);
        double cb = centers.get(1);
        List<Rect> bars = activationBars(layout, 1);
        Rect bar = bars.get(0);
        assertThat(bar.x()).isCloseTo(cb - 5.0, org.assertj.core.data.Offset.offset(1e-6));
        int base = 1 + bars.size();

        Group call = (Group) layout.nodes().get(base);
        PathNode callLine = (PathNode) call.children().get(0);
        Path.MoveTo cm = (Path.MoveTo) callLine.path().segments().get(0);
        Path.LineTo cl = (Path.LineTo) callLine.path().segments().get(1);
        assertThat(cm.x()).isCloseTo(ca, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(cl.x()).isCloseTo(bar.x(), org.assertj.core.data.Offset.offset(1e-6));

        Group reply = (Group) layout.nodes().get(base + 1);
        PathNode replyLine = (PathNode) reply.children().get(0);
        Path.MoveTo rm = (Path.MoveTo) replyLine.path().segments().get(0);
        Path.LineTo rl = (Path.LineTo) replyLine.path().segments().get(1);
        assertThat(rm.x()).isCloseTo(bar.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(rl.x()).isCloseTo(ca, org.assertj.core.data.Offset.offset(1e-6));
    }
}
