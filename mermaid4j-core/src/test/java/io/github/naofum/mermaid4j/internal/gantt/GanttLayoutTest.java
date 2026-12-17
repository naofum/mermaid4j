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
package io.github.naofum.mermaid4j.internal.gantt;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GanttLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static GanttModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return GanttParser.parse(pre, ctx());
    }

    private static List<Pt> points(Path path) {
        List<Pt> pts = new ArrayList<>();
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                pts.add(new Pt(m.x(), m.y()));
            } else if (s instanceof Path.LineTo l) {
                pts.add(new Pt(l.x(), l.y()));
            }
        }
        return pts;
    }

    private static final class Shapes {
        final List<Rect> bars = new ArrayList<>();
        final List<SceneBounds.Bounds> milestones = new ArrayList<>();
        final List<Group> dependencyGroups = new ArrayList<>();
    }

    private static Shapes collectShapes(DiagramLayout layout) {
        Shapes shapes = new Shapes();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group g)) {
                continue;
            }
            if (g.children().size() == 1) {
                SceneNode child = g.children().get(0);
                if (child instanceof RectNode r) {
                    shapes.bars.add(new Rect(r.x(), r.y(), r.width(), r.height()));
                } else if (child instanceof PathNode p) {
                    shapes.milestones.add(SceneBounds.of(p));
                }
            } else if (g.children().size() == 2
                    && g.children().get(0) instanceof PathNode
                    && g.children().get(1) instanceof PathNode) {
                shapes.dependencyGroups.add(g);
            }
        }
        return shapes;
    }

    private static final String SOURCE = """
            gantt
              title レイアウト検証
              dateFormat YYYY-MM-DD
              axisFormat %m/%d
              excludes weekends
              section One
              A :done, a, 2026-01-05, 2d
              B :2026-01-05, 2026-01-12
              section Two
              C :active, c, after a, 2d
              D :crit, d, after a c, 2d
              E :milestone, e, after d, 0d
            """;

    @Test
    void barsMilestonesRowsAndCanvasRespectInvariantsAndDeterminism() {
        GanttModel model = parse(SOURCE);
        RenderContext ctx1 = ctx();
        DiagramLayout layout = GanttLayout.layout(model, ctx1);
        Shapes shapes = collectShapes(layout);
        assertThat(shapes.bars).hasSize(4);
        assertThat(shapes.milestones).hasSize(1);
        assertThat(shapes.dependencyGroups).hasSize(4);

        for (SceneNode node : layout.nodes()) {
            SceneBounds.Bounds b = SceneBounds.of(node);
            assertThat(b.minX()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(b.minY()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(b.maxX()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(b.maxY()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        for (int i = 0; i < shapes.bars.size(); i++) {
            Rect a = shapes.bars.get(i);
            assertThat(a.width()).isGreaterThanOrEqualTo(2.0);
            assertThat(a.height()).isPositive();
            for (int j = i + 1; j < shapes.bars.size(); j++) {
                assertThat(a.intersects(shapes.bars.get(j))).isFalse();
            }
        }
        Rect a = shapes.bars.get(0);
        Rect b = shapes.bars.get(1);
        Rect c = shapes.bars.get(2);
        Rect d = shapes.bars.get(3);
        // A と B は同じ開始、B は A より長い
        assertThat(b.x()).isCloseTo(a.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(b.right()).isGreaterThan(a.right());
        // C は A の終了直後、D は C の終了直後
        assertThat(c.x()).isCloseTo(a.right(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(d.x()).isCloseTo(c.right(), org.assertj.core.data.Offset.offset(1e-6));
        // マイルストーンは D の終了位置にあり、行は下にある
        SceneBounds.Bounds milestone = shapes.milestones.get(0);
        assertThat((milestone.minX() + milestone.maxX()) / 2.0)
                .isCloseTo(d.right(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(milestone.minY()).isGreaterThan(d.bottom());

        // 依存関係: 0= A->C (直後), 1= A->D (余白あり), 2= C->D (直後), 3= D->E (直後)
        List<Pt> aToC = points(((PathNode) shapes.dependencyGroups.get(0).children().get(0)).path());
        assertThat(aToC.get(0).x()).isCloseTo(a.right(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToC.get(0).y()).isCloseTo(a.centerY(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToC.get(aToC.size() - 1).x()).isCloseTo(c.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToC.get(aToC.size() - 1).y()).isCloseTo(c.y(), org.assertj.core.data.Offset.offset(1e-6));
        List<Pt> aToCHead = points(((PathNode) shapes.dependencyGroups.get(0).children().get(1)).path());
        assertThat(aToCHead.get(1).x()).isCloseTo(c.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToCHead.get(1).y()).isCloseTo(c.y(), org.assertj.core.data.Offset.offset(1e-6));

        List<Pt> aToD = points(((PathNode) shapes.dependencyGroups.get(1).children().get(0)).path());
        assertThat(aToD.get(0).x()).isCloseTo(a.right(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToD.get(aToD.size() - 1).x()).isCloseTo(d.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToD.get(aToD.size() - 1).y()).isCloseTo(d.centerY(), org.assertj.core.data.Offset.offset(1e-6));
        List<Pt> aToDHead = points(((PathNode) shapes.dependencyGroups.get(1).children().get(1)).path());
        assertThat(aToDHead.get(1).x()).isCloseTo(d.x(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(aToDHead.get(1).y()).isCloseTo(d.centerY(), org.assertj.core.data.Offset.offset(1e-6));

        // 決定性
        DiagramLayout again = GanttLayout.layout(parse(SOURCE), ctx());
        Shapes shapes2 = collectShapes(again);
        assertThat(shapes2.bars).isEqualTo(shapes.bars);
        assertThat(shapes2.milestones).isEqualTo(shapes.milestones);
        assertThat(shapes2.dependencyGroups).hasSize(shapes.dependencyGroups.size());
        assertThat(again.width()).isEqualTo(layout.width());
        assertThat(again.height()).isEqualTo(layout.height());
    }
}
