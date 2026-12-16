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
package io.github.naofum.mermaid4j.internal.state;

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
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StateLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static StateModel parse(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        return StateParser.parse(pre, ctx());
    }

    private static final class RectBuckets {
        final List<Rect> states = new ArrayList<>();
        final List<Rect> composites = new ArrayList<>();
        final List<Rect> notes = new ArrayList<>();
    }

    private static void collect(SceneNode node, Fill nodeFill, Fill clusterFill, Fill noteFill, RectBuckets out) {
        if (node instanceof Group g) {
            for (SceneNode child : g.children()) {
                collect(child, nodeFill, clusterFill, noteFill, out);
            }
            return;
        }
        if (node instanceof RectNode r) {
            Rect rect = new Rect(r.x(), r.y(), r.width(), r.height());
            if (nodeFill.equals(r.fill())) {
                out.states.add(rect);
            } else if (clusterFill.equals(r.fill())) {
                out.composites.add(rect);
            } else if (noteFill.equals(r.fill())) {
                out.notes.add(rect);
            }
        }
    }

    private static boolean contains(Rect outer, Rect inner) {
        return outer.x() <= inner.x() + 1e-6 && outer.y() <= inner.y() + 1e-6
                && outer.right() >= inner.right() - 1e-6 && outer.bottom() >= inner.bottom() - 1e-6;
    }

    private static boolean disjoint(List<Rect> rects, Rect target) {
        for (Rect r : rects) {
            if (r.intersects(target)) {
                return false;
            }
        }
        return true;
    }

    @Test
    void nestedCompositesNotesAndStateRectsRespectLayoutInvariantsInAllDirections() {
        String source = """
                stateDiagram-v2
                  direction %s
                  [*] --> Idle
                  Idle --> Running : start
                  Running --> Running : tick
                  state Running {
                    direction %s
                    [*] --> Work
                    state Work {
                      [*] --> Deep
                      Deep --> [*]
                    }
                    Work --> Done
                    Done --> [*]
                  }
                  Running --> [*]
                  note right of Idle : right note
                  note left of Running : left note
                """;
        for (String dir : List.of("TB", "BT", "LR", "RL")) {
            String sourceForDir = source.formatted(dir, dir.equals("LR") ? "TB" : dir);
            StateModel model = parse(sourceForDir);
            RenderContext ctx = ctx();
            DiagramLayout layout = StateLayout.layout(model, ctx);
            ThemePalette palette = ctx.palette();
            RectBuckets buckets = new RectBuckets();
            Fill nodeFill = Fill.of(palette.nodeFill());
            Fill clusterFill = Fill.of(palette.clusterFill());
            Fill noteFill = Fill.of(palette.noteFill());
            for (SceneNode n : layout.nodes()) {
                collect(n, nodeFill, clusterFill, noteFill, buckets);
            }
            assertThat(buckets.states).hasSize(3);
            assertThat(buckets.composites).hasSize(2);
            assertThat(buckets.notes).hasSize(2);

            for (int i = 0; i < buckets.states.size(); i++) {
                Rect a = buckets.states.get(i);
                assertInsideCanvas(a, layout);
                for (int j = i + 1; j < buckets.states.size(); j++) {
                    assertThat(a.intersects(buckets.states.get(j))).as("state overlap: %s / %s", a,
                            buckets.states.get(j)).isFalse();
                }
            }
            for (Rect r : buckets.composites) {
                assertInsideCanvas(r, layout);
            }
            for (Rect r : buckets.notes) {
                assertInsideCanvas(r, layout);
            }

            // 2 つの複合状態は入れ子（外側が内側を内包し、重なり合わない）
            Rect first = buckets.composites.get(0);
            Rect second = buckets.composites.get(1);
            Rect outer = first.width() * first.height() >= second.width() * second.height() ? first : second;
            Rect inner = outer == first ? second : first;
            assertThat(outer.intersects(inner)).isTrue();
            assertThat(contains(outer, inner)).isTrue();
            assertThat(outer.width()).isGreaterThan(inner.width());
            assertThat(outer.height()).isGreaterThan(inner.height());

            int containedStates = 0;
            for (Rect state : buckets.states) {
                boolean contained = false;
                for (Rect comp : buckets.composites) {
                    if (state.intersects(comp)) {
                        assertThat(contains(comp, state)).as("state %s must be inside composite %s", state, comp)
                                .isTrue();
                    }
                    if (contains(comp, state)) {
                        contained = true;
                    }
                }
                if (contained) {
                    containedStates++;
                }
            }
            assertThat(containedStates).isEqualTo(2);

            for (Rect note : buckets.notes) {
                assertThat(disjoint(buckets.states, note)).as("note %s overlaps a state", note).isTrue();
                assertThat(disjoint(buckets.composites, note)).as("note %s overlaps a composite", note).isTrue();
            }

            // 決定性
            RenderContext ctx2 = ctx();
            DiagramLayout again = StateLayout.layout(parse(sourceForDir), ctx2);
            RectBuckets buckets2 = new RectBuckets();
            for (SceneNode n : again.nodes()) {
                collect(n, nodeFill, clusterFill, noteFill, buckets2);
            }
            assertThat(buckets2.states).isEqualTo(buckets.states);
            assertThat(buckets2.composites).isEqualTo(buckets.composites);
            assertThat(buckets2.notes).isEqualTo(buckets.notes);
            assertThat(again.width()).isEqualTo(layout.width());
            assertThat(again.height()).isEqualTo(layout.height());
        }
    }

    private static void assertInsideCanvas(Rect r, DiagramLayout layout) {
        assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
        assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
        assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
        assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
    }

    @Test
    void notesSitBesideStatesAndSelfLoopStaysOnTheRightInVerticalLayout() {
        String source = """
                stateDiagram-v2
                  state A : 状態AAAAAAAA
                  A --> A : loop
                  A --> B
                  note left of A : 左ノート
                  note right of A : 右ノート
                """;
        StateModel model = parse(source);
        RenderContext ctx = ctx();
        DiagramLayout layout = StateLayout.layout(model, ctx);
        Group aGroup = (Group) layout.nodes().get(0);
        RectNode stateNode = (RectNode) aGroup.children().get(0);
        Rect state = new Rect(stateNode.x(), stateNode.y(), stateNode.width(), stateNode.height());
        List<Rect> notes = new ArrayList<>();
        Fill noteFill = Fill.of(ctx.palette().noteFill());
        for (SceneNode child : aGroup.children()) {
            if (child instanceof Group g && !g.children().isEmpty()
                    && g.children().get(0) instanceof RectNode r && noteFill.equals(r.fill())) {
                notes.add(new Rect(r.x(), r.y(), r.width(), r.height()));
            }
        }
        assertThat(notes).hasSize(2);
        Rect left = notes.get(0);
        Rect right = notes.get(1);
        assertThat(left.right()).isCloseTo(state.x() - 14.0, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(right.x()).isCloseTo(state.right() + 14.0, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(left.centerY()).isCloseTo(state.centerY(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(right.centerY()).isCloseTo(state.centerY(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(left.intersects(state)).isFalse();
        assertThat(right.intersects(state)).isFalse();

        int nodeGroupCount = model.root().states().size();
        Group selfEdge = (Group) layout.nodes().get(nodeGroupCount);
        PathNode strokePath = (PathNode) selfEdge.children().get(0);
        Path.Segment first = strokePath.path().segments().get(0);
        Path.Segment last = strokePath.path().segments().get(strokePath.path().segments().size() - 1);
        assertThat(first).isInstanceOf(Path.MoveTo.class);
        assertThat(last).isInstanceOf(Path.CubicTo.class);
        Path.MoveTo start = (Path.MoveTo) first;
        Path.CubicTo end = (Path.CubicTo) last;
        assertThat(start.x()).isCloseTo(state.right(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(start.y()).isBetween(state.y(), state.bottom());
        assertThat(end.x()).isGreaterThanOrEqualTo(state.right() - 1e-6);
        assertThat(selfEdge.children()).hasSize(2); // 線 + 矢印
        PathNode arrow = (PathNode) selfEdge.children().get(1);
        Path.MoveTo tip = (Path.MoveTo) arrow.path().segments().get(0);
        assertThat(tip.x()).isCloseTo(state.right(), org.assertj.core.data.Offset.offset(1e-6));
        assertThat(tip.y()).isBetween(state.y(), state.bottom());
        assertThat(SceneBounds.ofPath(strokePath.path()).maxX()).isGreaterThan(state.right() + 10.0);
    }
}
