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
package io.github.naofum.mermaid4j.internal.gitgraph;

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
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GitGraphLayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        GitGraphModel model = GitGraphParser.parse(pre, ctx());
        return GitGraphLayout.layout(model, ctx());
    }

    private static final class CommitVisual {
        String id;
        String tag;
        double cx;
        double cy;
        SceneNode shape;
        List<SceneNode> children = new ArrayList<>();
        Rect bounds;
    }

    private static final class BranchLabelVisual {
        String name;
        Rect rect;
        String fillHex;
        String textFillHex;
        List<SceneNode> children = new ArrayList<>();
    }

    private static List<SceneNode> groupChildren(DiagramLayout layout) {
        List<SceneNode> out = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            if (node instanceof Group) {
                out.add(node);
            }
        }
        return out;
    }

    private static Map<String, CommitVisual> commits(DiagramLayout layout) {
        Map<String, CommitVisual> out = new LinkedHashMap<>();
        for (SceneNode node : groupChildren(layout)) {
            Group g = (Group) node;
            List<TextNode> texts = new ArrayList<>();
            for (SceneNode child : g.children()) {
                if (child instanceof TextNode t) {
                    texts.add(t);
                }
            }
            if (texts.isEmpty()) {
                continue;
            }
            // ブランチラベルは Rect + Text の 2 要素、コミットは図形を含む 3 要素以上
            if (g.children().size() <= 2) {
                continue;
            }
            CommitVisual cv = new CommitVisual();
            cv.children.addAll(g.children());
            cv.id = firstLine(texts.get(texts.size() - 1));
            if (texts.size() == 2) {
                cv.tag = firstLine(texts.get(0));
            }
            cv.shape = g.children().get(0);
            Rect shapeBounds = bounds(cv.shape);
            cv.cx = shapeBounds.centerX();
            cv.cy = shapeBounds.centerY();
            cv.bounds = boundsOfGroup(g);
            out.put(cv.id, cv);
        }
        return out;
    }

    private static List<BranchLabelVisual> branchLabels(DiagramLayout layout) {
        List<BranchLabelVisual> out = new ArrayList<>();
        for (SceneNode node : groupChildren(layout)) {
            Group g = (Group) node;
            if (g.children().size() == 2 && g.children().get(0) instanceof RectNode r
                    && g.children().get(1) instanceof TextNode t) {
                BranchLabelVisual bl = new BranchLabelVisual();
                bl.name = firstLine(t);
                bl.rect = new Rect(r.x(), r.y(), r.width(), r.height());
                bl.fillHex = r.fill().color().hex();
                bl.textFillHex = t.fill().color().hex();
                bl.children.addAll(g.children());
                out.add(bl);
            }
        }
        return out;
    }

    private static String firstLine(TextNode t) {
        return t.lines().isEmpty() ? "" : t.lines().get(0).text();
    }

    private static Rect bounds(SceneNode node) {
        if (node instanceof RectNode r) {
            return new Rect(r.x(), r.y(), r.width(), r.height());
        }
        if (node instanceof EllipseNode e) {
            return new Rect(e.cx() - e.rx(), e.cy() - e.ry(), 2 * e.rx(), 2 * e.ry());
        }
        if (node instanceof PathNode p) {
            double minX = Double.POSITIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            for (Path.Segment s : p.path().segments()) {
                double[] xs;
                double[] ys;
                if (s instanceof Path.MoveTo m) {
                    xs = new double[] {m.x()};
                    ys = new double[] {m.y()};
                } else if (s instanceof Path.LineTo l) {
                    xs = new double[] {l.x()};
                    ys = new double[] {l.y()};
                } else if (s instanceof Path.QuadTo q) {
                    xs = new double[] {q.cx(), q.x()};
                    ys = new double[] {q.cy(), q.y()};
                } else if (s instanceof Path.CubicTo c) {
                    xs = new double[] {c.c1x(), c.c2x(), c.x()};
                    ys = new double[] {c.c1y(), c.c2y(), c.y()};
                } else {
                    continue;
                }
                for (double x : xs) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
                for (double y : ys) {
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
            return new Rect(minX, minY, maxX - minX, maxY - minY);
        }
        throw new AssertionError("unexpected node " + node);
    }

    private static Rect boundsOfGroup(Group g) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (SceneNode child : g.children()) {
            if (child instanceof TextNode) {
                continue;
            }
            Rect r;
            if (child instanceof EllipseNode || child instanceof PathNode || child instanceof RectNode) {
                r = bounds(child);
            } else {
                continue;
            }
            minX = Math.min(minX, r.x());
            minY = Math.min(minY, r.y());
            maxX = Math.max(maxX, r.right());
            maxY = Math.max(maxY, r.bottom());
        }
        return new Rect(minX, minY, maxX - minX, maxY - minY);
    }

    private static void assertNoOverlap(List<Rect> rects, String label) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(rects.get(i).intersects(rects.get(j)))
                        .as("%s %d intersects %d: %s vs %s", label, i, j, rects.get(i), rects.get(j))
                        .isFalse();
            }
        }
    }

    @Test
    void lrLayoutUsesTimeAxisLanesShapesLabelsAndEdges() {
        String source = """
                gitGraph LR:
                  commit id: "init"
                  commit id: "feature" type: HIGHLIGHT tag: "v0.1"
                  branch develop
                  commit id: "dev-1"
                  commit id: "dev-2" type: REVERSE
                  checkout main
                  commit id: "main-1"
                  merge develop id: "merge-1" tag: "v0.2"
                  cherry-pick id: "dev-1"
                """;
        DiagramLayout layout = layout(source);
        Map<String, CommitVisual> commits = commits(layout);
        assertThat(commits.keySet()).containsExactly("init", "feature", "dev-1", "dev-2", "main-1", "merge-1",
                "C6");
        CommitVisual init = commits.get("init");
        CommitVisual feature = commits.get("feature");
        CommitVisual dev1 = commits.get("dev-1");
        CommitVisual dev2 = commits.get("dev-2");
        CommitVisual main1 = commits.get("main-1");
        CommitVisual merge = commits.get("merge-1");
        CommitVisual cherry = commits.get("C6");

        // 時間軸は作成順に等間隔で右へ進む
        double step = feature.cx - init.cx;
        assertThat(step).isGreaterThanOrEqualTo(72.0);
        assertThat(dev1.cx - feature.cx).isCloseTo(step, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(cherry.cx - merge.cx).isCloseTo(step, org.assertj.core.data.Offset.offset(1e-6));
        // main と develop のレーン
        assertThat(feature.cy).isCloseTo(init.cy, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(main1.cy).isCloseTo(init.cy, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(merge.cy).isCloseTo(init.cy, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(cherry.cy).isCloseTo(init.cy, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(dev1.cy).isCloseTo(dev2.cy, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(dev1.cy).isGreaterThan(init.cy);

        // 図形
        assertThat(init.shape).isInstanceOf(EllipseNode.class);
        assertThat(feature.shape).isInstanceOf(RectNode.class);
        RectNode highlight = (RectNode) feature.shape;
        assertThat(highlight.width()).isEqualTo(24.0);
        assertThat(highlight.height()).isEqualTo(16.0);
        assertThat(dev2.shape).isInstanceOf(EllipseNode.class);
        assertThat(dev2.children.stream().filter(c -> c instanceof PathNode).count()).isEqualTo(1);
        assertThat(merge.shape).isInstanceOf(EllipseNode.class);
        assertThat(merge.children.stream().filter(c -> c instanceof EllipseNode).count()).isEqualTo(2);
        assertThat(cherry.shape).isInstanceOf(PathNode.class);
        assertThat(feature.tag).isEqualTo("v0.1");
        assertThat(merge.tag).isEqualTo("v0.2");

        // エッジ: 親 7 本 + チェリー破線 1 本
        Group edgeGroup = (Group) layout.nodes().get(0);
        assertThat(edgeGroup.children()).hasSize(8);
        long dashed = edgeGroup.children().stream()
                .filter(c -> c instanceof PathNode p && !p.stroke().dash().isEmpty()).count();
        assertThat(dashed).isEqualTo(1);

        // ブランチラベル
        var palette = Themes.of(Theme.DEFAULT);
        List<BranchLabelVisual> labels = branchLabels(layout);
        assertThat(labels).extracting(l -> l.name).containsExactly("main", "develop");
        assertThat(labels.get(0).fillHex).isEqualTo(palette.pieColor(0).hex());
        assertThat(labels.get(1).fillHex).isEqualTo(palette.pieColor(1).hex());
        assertThat(labels.get(0).rect.right()).isLessThan(commits.get("init").cx);

        // 重なりなし
        List<Rect> rects = new ArrayList<>();
        for (CommitVisual cv : commits.values()) {
            rects.add(cv.bounds);
        }
        for (BranchLabelVisual bl : labels) {
            rects.add(bl.rect);
        }
        assertNoOverlap(rects, "lr");
        for (Rect r : rects) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    @Test
    void tbAndBtOrientationsPlaceTimeVerticallyAndBranchesHorizontally() {
        String body = """
                  commit id: "a"
                  branch dev
                  commit id: "b"
                  checkout main
                  commit id: "c"
                """;
        DiagramLayout lr = layout("gitGraph LR:\n" + body);
        DiagramLayout tb = layout("gitGraph TB:\n" + body);
        DiagramLayout bt = layout("gitGraph BT:\n" + body);
        Map<String, CommitVisual> lrC = commits(lr);
        Map<String, CommitVisual> tbC = commits(tb);
        Map<String, CommitVisual> btC = commits(bt);
        assertThat(lrC.get("b").cx).isGreaterThan(lrC.get("a").cx);
        assertThat(lrC.get("b").cy).isGreaterThan(lrC.get("a").cy);
        assertThat(tbC.get("b").cx).isGreaterThan(tbC.get("a").cx);
        assertThat(tbC.get("a").cx).isCloseTo(tbC.get("c").cx, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(tbC.get("a").cy).isLessThan(tbC.get("b").cy);
        assertThat(tbC.get("b").cy).isLessThan(tbC.get("c").cy);
        assertThat(btC.get("b").cx).isGreaterThan(btC.get("a").cx);
        assertThat(btC.get("a").cy).isGreaterThan(btC.get("b").cy);
        assertThat(btC.get("b").cy).isGreaterThan(btC.get("c").cy);

        // ブランチラベルは時間軸の開始側
        BranchLabelVisual lrLabel = branchLabels(lr).get(0);
        assertThat(lrLabel.rect.right()).isLessThan(lrC.get("a").cx);
        BranchLabelVisual tbLabel = branchLabels(tb).get(0);
        assertThat(tbLabel.rect.bottom()).isLessThan(tbC.get("a").cy);
        BranchLabelVisual btLabel = branchLabels(bt).get(0);
        assertThat(btLabel.rect.y()).isGreaterThan(btC.get("a").cy);
    }

    @Test
    void longBranchNamesWidenLanesAndDoNotOverlap() {
        String source = """
                gitGraph LR:
                  commit id: "a"
                  branch "feature long branch name across lines"
                  commit id: "b"
                  branch "another very long branch name here"
                  commit id: "c"
                  checkout main
                  commit id: "d"
                """;
        DiagramLayout layout = layout(source);
        Map<String, CommitVisual> commits = commits(layout);
        List<BranchLabelVisual> labels = branchLabels(layout);
        assertThat(labels).hasSize(3);
        List<Rect> rects = new ArrayList<>();
        for (CommitVisual cv : commits.values()) {
            rects.add(cv.bounds);
        }
        for (BranchLabelVisual bl : labels) {
            rects.add(bl.rect);
        }
        assertNoOverlap(rects, "long-branch");
        for (Rect r : rects) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    @Test
    void longLabelsWidenSpacingAndDoNotOverlap() {
        String source = """
                gitGraph TB:
                  commit id: "very-long-commit-identifier-number-one" tag: "release/2026.12"
                  branch "feature/very-long-branch-name"
                  commit id: "very-long-commit-identifier-number-two"
                  checkout main
                  commit id: "short"
                """;
        DiagramLayout layout = layout(source);
        Map<String, CommitVisual> commits = commits(layout);
        List<Rect> rects = new ArrayList<>();
        for (CommitVisual cv : commits.values()) {
            rects.add(cv.bounds);
        }
        List<BranchLabelVisual> labels = branchLabels(layout);
        assertThat(labels).hasSize(2);
        for (BranchLabelVisual bl : labels) {
            rects.add(bl.rect);
        }
        assertNoOverlap(rects, "long");
        for (Rect r : rects) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }
}
