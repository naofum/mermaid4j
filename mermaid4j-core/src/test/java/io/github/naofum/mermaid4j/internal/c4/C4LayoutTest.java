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
package io.github.naofum.mermaid4j.internal.c4;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.color.Rgba;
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
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class C4LayoutTest {

    private static RenderContext ctx() {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), new ArrayList<RenderWarning>(), Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        C4Model model = C4Parser.parse(pre, ctx());
        return C4Layout.layout(model, ctx());
    }

    private static final Set<String> KIND_NAMES = new LinkedHashSet<>();

    static {
        for (C4ElementKind kind : C4ElementKind.values()) {
            KIND_NAMES.add(kind.displayName());
        }
    }

    private static final class ElementVis {
        String kind;
        String text;
        Rect rect;
        String fillHex;
        String strokeHex;
        boolean dashed;
        double radius;
        List<TextNode> texts;
    }

    private static final class BoundaryVis {
        String label;
        String text;
        Rect rect;
        String fillHex;
        String strokeHex;
        boolean dashed;
        List<TextNode> texts;
    }

    private static final class EdgeVis {
        PathNode strokePath;
        final List<PathNode> arrows = new ArrayList<>();
    }

    private static final class LabelVis {
        String text;
        Rect rect;
    }

    private static final class Infos {
        final List<ElementVis> elements = new ArrayList<>();
        final List<BoundaryVis> boundaries = new ArrayList<>();
        final List<EdgeVis> edges = new ArrayList<>();
        final List<LabelVis> labels = new ArrayList<>();

        ElementVis element(String name) {
            return elements.stream().filter(e -> e.text.contains(name)).findFirst().orElseThrow();
        }

        BoundaryVis boundary(String name) {
            return boundaries.stream().filter(b -> b.label.equals(name)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode rect = null;
            List<TextNode> texts = new ArrayList<>();
            List<PathNode> paths = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode r) {
                    rect = r;
                } else if (child instanceof TextNode t) {
                    texts.add(t);
                } else if (child instanceof PathNode p) {
                    paths.add(p);
                }
            }
            if (rect != null && !texts.isEmpty()) {
                String fillHex = rect.fill().color().hex();
                Rect box = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
                if (texts.size() == 1 && fillHex.equals(palette.edgeLabelBackground().hex())) {
                    LabelVis lv = new LabelVis();
                    lv.text = joinLines(texts.get(0));
                    lv.rect = box;
                    info.labels.add(lv);
                } else {
                    String first = firstLine(texts.get(0));
                    if (KIND_NAMES.contains(first)) {
                        ElementVis ev = new ElementVis();
                        ev.kind = first;
                        ev.rect = box;
                        ev.fillHex = fillHex;
                        ev.strokeHex = rect.stroke().color().hex();
                        ev.dashed = !rect.stroke().dash().isEmpty();
                        ev.radius = rect.rx();
                        ev.texts = texts;
                        ev.text = joinTexts(texts);
                        info.elements.add(ev);
                    } else {
                        BoundaryVis bv = new BoundaryVis();
                        bv.rect = box;
                        bv.fillHex = fillHex;
                        bv.strokeHex = rect.stroke().color().hex();
                        bv.dashed = !rect.stroke().dash().isEmpty();
                        bv.texts = texts;
                        bv.label = first;
                        bv.text = joinTexts(texts);
                        info.boundaries.add(bv);
                    }
                }
            } else if (!paths.isEmpty()) {
                EdgeVis ev = new EdgeVis();
                for (PathNode p : paths) {
                    if (p.fill() != null) {
                        ev.arrows.add(p);
                    } else {
                        ev.strokePath = p;
                    }
                }
                info.edges.add(ev);
            }
        }
        return info;
    }

    private static String firstLine(TextNode t) {
        return t.lines().isEmpty() ? "" : t.lines().get(0).text();
    }

    private static String joinLines(TextNode t) {
        StringBuilder sb = new StringBuilder();
        for (TextNode.Line line : t.lines()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(line.text());
        }
        return sb.toString();
    }

    private static String joinTexts(List<TextNode> texts) {
        StringBuilder sb = new StringBuilder();
        for (TextNode t : texts) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(joinLines(t));
        }
        return sb.toString();
    }

    private static String mixHex(Rgba color, Rgba background, double ratio) {
        double bgRatio = 1.0 - ratio;
        return String.format("#%02x%02x%02x",
                (int) Math.round(color.r() * ratio + background.r() * bgRatio),
                (int) Math.round(color.g() * ratio + background.g() * bgRatio),
                (int) Math.round(color.b() * ratio + background.b() * bgRatio));
    }

    private static String darkenHex(Rgba c) {
        return String.format("#%02x%02x%02x",
                (int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                (int) Math.round(c.b() * 0.72));
    }

    private static double[] firstPoint(Path path) {
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                return new double[] {m.x(), m.y()};
            }
        }
        throw new AssertionError("path has no MoveTo");
    }

    private static boolean contains(Rect outer, Rect inner) {
        return outer.x() <= inner.x() + 1e-6 && outer.y() <= inner.y() + 1e-6
                && outer.right() + 1e-6 >= inner.right() && outer.bottom() + 1e-6 >= inner.bottom();
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    private static boolean onBoundary(Rect rect, double x, double y) {
        if (x < rect.x() - 1e-6 || x > rect.right() + 1e-6 || y < rect.y() - 1e-6
                || y > rect.bottom() + 1e-6) {
            return false;
        }
        return Math.abs(x - rect.x()) < 1e-6 || Math.abs(x - rect.right()) < 1e-6
                || Math.abs(y - rect.y()) < 1e-6 || Math.abs(y - rect.bottom()) < 1e-6;
    }

    private static void assertNoOverlap(List<Rect> rects, String label) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertThat(overlaps(rects.get(i), rects.get(j)))
                        .as("%s %d overlaps %d", label, i, j).isFalse();
            }
        }
    }

    @Test
    void layoutDrawsElementsBoundariesEdgesAndLabels() {
        DiagramLayout layout = layout("""
                C4Context
                  Enterprise_Boundary(bank, "銀行") {
                    Person(customer, "顧客", "口座を持つ利用者")
                    System_Boundary(core, "基幹") {
                      System(banking, "インターネットバンキング", "残高照会")
                      SystemDb_Ext(mainframe, "メインフレーム", "勘定系")
                    }
                  }
                  System_Ext(ext, "外部API")
                  Rel(customer, banking, "利用する", "HTTPS")
                  BiRel(banking, mainframe, "照会する")
                  RelIndex(1, mainframe, ext, "通知", "SMTP")
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.elements).hasSize(4);
        assertThat(info.boundaries).hasSize(2);
        assertThat(info.edges).hasSize(3);
        assertThat(info.labels).hasSize(3);

        ElementVis customer = info.element("顧客");
        assertThat(customer.kind).isEqualTo("Person");
        assertThat(customer.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.18));
        assertThat(customer.strokeHex).isEqualTo(darkenHex(palette.pieColor(0)));
        assertThat(customer.dashed).isFalse();
        assertThat(customer.radius).isCloseTo(14.0, offset(1e-6));
        assertThat(customer.text).contains("Person", "顧客", "口座を持つ利用者");

        ElementVis banking = info.element("インターネットバンキング");
        assertThat(banking.kind).isEqualTo("System");
        assertThat(banking.fillHex).isEqualTo(mixHex(palette.pieColor(1), palette.background(), 0.18));
        assertThat(banking.dashed).isFalse();
        assertThat(banking.radius).isCloseTo(6.0, offset(1e-6));
        assertThat(banking.text).contains("System", "インターネットバンキング", "残高照会");

        ElementVis mainframe = info.element("メインフレーム");
        assertThat(mainframe.kind).isEqualTo("SystemDb_Ext");
        assertThat(mainframe.fillHex).isEqualTo(mixHex(palette.pieColor(1), palette.background(), 0.18));
        assertThat(mainframe.dashed).isTrue();
        assertThat(mainframe.text).contains("SystemDb_Ext", "メインフレーム", "勘定系");

        ElementVis ext = info.element("外部API");
        assertThat(ext.kind).isEqualTo("System_Ext");
        assertThat(ext.dashed).isTrue();

        BoundaryVis bank = info.boundary("銀行");
        BoundaryVis core = info.boundary("基幹");
        assertThat(bank.fillHex).isEqualTo(mixHex(palette.pieColor(4), palette.background(), 0.06));
        assertThat(bank.strokeHex).isEqualTo(darkenHex(palette.pieColor(4)));
        assertThat(bank.dashed).isTrue();
        assertThat(core.dashed).isTrue();
        assertThat(bank.text).contains("銀行");
        assertThat(core.text).contains("基幹");
        assertThat(contains(bank.rect, core.rect)).isTrue();
        assertThat(contains(bank.rect, customer.rect)).isTrue();
        assertThat(contains(core.rect, banking.rect)).isTrue();
        assertThat(contains(core.rect, mainframe.rect)).isTrue();
        assertThat(overlaps(core.rect, customer.rect)).isFalse();
        assertThat(overlaps(bank.rect, ext.rect)).isFalse();
        assertThat(customer.rect.y()).isGreaterThan(bank.texts.get(0).lines().get(0).baselineY());
        assertThat(banking.rect.y()).isGreaterThan(core.texts.get(0).lines().get(0).baselineY());

        assertThat(info.labels).extracting(l -> l.text).containsExactly("利用する\n[HTTPS]", "照会する", "通知\n[SMTP]");
        String[] edgeLabels = {"利用する", "照会する", "通知"};
        String[] sources = {"顧客", "インターネットバンキング", "メインフレーム"};
        String[] targets = {"インターネットバンキング", "メインフレーム", "外部API"};
        int[] arrowCounts = {1, 2, 1};
        for (int i = 0; i < 3; i++) {
            EdgeVis edge = info.edges.get(i);
            assertThat(edge.arrows).hasSize(arrowCounts[i]);
            assertThat(edge.strokePath.stroke().color().hex()).isEqualTo(palette.line().hex());
            Rect src = info.element(sources[i]).rect;
            Rect dst = info.element(targets[i]).rect;
            double[] start = firstPoint(edge.strokePath.path());
            double[] tip = firstPoint(edge.arrows.get(0).path());
            assertThat(onBoundary(dst, tip[0], tip[1])).as("target %d", i).isTrue();
            if (arrowCounts[i] == 2) {
                double[] backTip = firstPoint(edge.arrows.get(1).path());
                assertThat(onBoundary(src, backTip[0], backTip[1])).isTrue();
            } else {
                assertThat(onBoundary(src, start[0], start[1])).as("source %d", i).isTrue();
            }
        }
        List<Rect> elementRects = info.elements.stream().map(e -> e.rect).toList();
        List<Rect> labelRects = info.labels.stream().map(l -> l.rect).toList();
        assertNoOverlap(labelRects, "labels");
        for (LabelVis label : info.labels) {
            for (Rect e : elementRects) {
                assertThat(overlaps(label.rect, e)).isFalse();
            }
        }
        List<Rect> all = new ArrayList<>(elementRects);
        all.addAll(info.boundaries.stream().map(b -> b.rect).toList());
        all.addAll(labelRects);
        for (Rect r : all) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    @Test
    void rowWrappingHonorsDeclarationOrderAndEmptyBoundaryIsDrawn() {
        DiagramLayout layout = layout("""
                C4Context
                  Person(p0, "p0")
                  Person(p1, "p1")
                  Person(p2, "p2")
                  Person(p3, "p3")
                  Person(p4, "p4")
                  Person(p5, "p5")
                  System_Boundary(empty, "空") {
                  }
                """);
        Infos info = inspect(layout);
        assertThat(info.elements).hasSize(6);
        ElementVis p0 = info.element("p0");
        ElementVis p4 = info.element("p4");
        ElementVis p5 = info.element("p5");
        assertThat(p1(info, "p1").rect.y()).isCloseTo(p0.rect.y(), offset(1e-6));
        assertThat(p4.rect.y()).isCloseTo(p0.rect.y(), offset(1e-6));
        assertThat(p4.rect.x()).isGreaterThan(p0.rect.x());
        assertThat(p5.rect.y()).isGreaterThan(p0.rect.bottom() + 31.0);
        assertThat(p5.rect.x()).isCloseTo(p0.rect.x(), offset(1e-6));

        BoundaryVis empty = info.boundary("空");
        assertThat(empty.text).contains("空");
        assertThat(empty.rect.width()).isGreaterThanOrEqualTo(180.0 - 1e-6);
        assertThat(empty.rect.height()).isGreaterThan(10.0);
        assertThat(overlaps(empty.rect, p5.rect)).isFalse();
        for (Rect r : List.of(p0.rect, p5.rect, empty.rect)) {
            assertThat(r.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(r.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(r.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    private static ElementVis p1(Infos info, String name) {
        return info.element(name);
    }

    @Test
    void duplicateEdgesDistributePortsAndBidirectionalEdgesUseBothSides() {
        DiagramLayout layout = layout("""
                C4Context
                  System(a, "a")
                  System(b, "b")
                  System(c, "c")
                  System(d, "d")
                  System(e, "e")
                  System(f, "f")
                  Rel(a, b, "right")
                  Rel(a, b, "right2", "T")
                  BiRel(f, a, "up")
                """);
        Infos info = inspect(layout);
        assertThat(info.elements).hasSize(6);
        assertThat(info.edges).hasSize(3);
        assertThat(info.labels).extracting(l -> l.text).containsExactly("right", "right2\n[T]", "up");
        Rect a = info.element("a").rect;
        Rect b = info.element("b").rect;
        Rect f = info.element("f").rect;
        assertThat(b.x()).isGreaterThan(a.x());
        assertThat(f.y()).isGreaterThan(a.y());

        double[] tip0 = firstPoint(info.edges.get(0).arrows.get(0).path());
        double[] tip1 = firstPoint(info.edges.get(1).arrows.get(0).path());
        assertThat(tip0[0]).isCloseTo(b.x(), offset(1e-6));
        assertThat(tip1[0]).isCloseTo(b.x(), offset(1e-6));
        assertThat(Math.abs(tip0[1] - tip1[1])).isGreaterThan(1.0);
        double[] start0 = firstPoint(info.edges.get(0).strokePath.path());
        double[] start1 = firstPoint(info.edges.get(1).strokePath.path());
        assertThat(start0[0]).isCloseTo(a.right(), offset(1e-6));
        assertThat(start1[0]).isCloseTo(a.right(), offset(1e-6));
        assertThat(Math.abs(start0[1] - start1[1])).isGreaterThan(1.0);

        EdgeVis up = info.edges.get(2);
        assertThat(up.arrows).hasSize(2);
        double[] targetTip = firstPoint(up.arrows.get(0).path());
        assertThat(targetTip[0]).isCloseTo(a.centerX(), offset(1e-6));
        assertThat(targetTip[1]).isCloseTo(a.bottom(), offset(1e-6));
        double[] sourceTip = firstPoint(up.arrows.get(1).path());
        assertThat(sourceTip[0]).isCloseTo(f.centerX(), offset(1e-6));
        assertThat(sourceTip[1]).isCloseTo(f.y(), offset(1e-6));

        List<Rect> labelRects = info.labels.stream().map(l -> l.rect).toList();
        assertNoOverlap(labelRects, "labels");
        for (LabelVis label : info.labels) {
            for (ElementVis e : info.elements) {
                assertThat(overlaps(label.rect, e.rect)).isFalse();
            }
        }
    }

    @Test
    void deploymentDiagramNestsBoundariesAndAllCategoriesAndInvariantsHold() {
        DiagramLayout layout = layout("""
                C4Deployment
                  Deployment_Node(host, "Host", "Ubuntu", "データセンター") {
                    Deployment_Node(browser, "Browser", "Chrome") {
                      Container(spa, "SPA", "Angular", "画面")
                    }
                    Component(comp, "Comp", "Java")
                  }
                  System_Ext(api, "API")
                  Rel(spa, api, "calls", "HTTPS")
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.elements).hasSize(3);
        assertThat(info.boundaries).hasSize(2);
        BoundaryVis host = info.boundary("Host");
        BoundaryVis browser = info.boundary("Browser");
        assertThat(host.fillHex).isEqualTo(mixHex(palette.pieColor(4), palette.background(), 0.10));
        assertThat(host.dashed).isFalse();
        assertThat(host.text).contains("Host", "[Ubuntu]", "データセンター");
        assertThat(browser.dashed).isFalse();
        assertThat(contains(host.rect, browser.rect)).isTrue();
        ElementVis spa = info.element("SPA");
        ElementVis comp = info.element("Comp");
        assertThat(spa.fillHex).isEqualTo(mixHex(palette.pieColor(2), palette.background(), 0.18));
        assertThat(comp.fillHex).isEqualTo(mixHex(palette.pieColor(3), palette.background(), 0.18));
        assertThat(contains(browser.rect, spa.rect)).isTrue();
        assertThat(contains(host.rect, comp.rect)).isTrue();
        assertThat(overlaps(browser.rect, comp.rect)).isFalse();
        ElementVis api = info.element("API");
        assertThat(overlaps(host.rect, api.rect)).isFalse();
        assertThat(contains(host.rect, api.rect)).isFalse();
        double[] tip = firstPoint(info.edges.get(0).arrows.get(0).path());
        assertThat(onBoundary(api.rect, tip[0], tip[1])).isTrue();
        double[] start = firstPoint(info.edges.get(0).strokePath.path());
        assertThat(onBoundary(spa.rect, start[0], start[1])).isTrue();

        List<Object[]> items = new ArrayList<>();
        for (ElementVis e : info.elements) {
            items.add(new Object[] {e.rect, false, e.kind});
        }
        for (BoundaryVis b : info.boundaries) {
            items.add(new Object[] {b.rect, true, b.label});
        }
        for (int i = 0; i < items.size(); i++) {
            for (int j = i + 1; j < items.size(); j++) {
                Rect a = (Rect) items.get(i)[0];
                Rect b = (Rect) items.get(j)[0];
                boolean aBoundary = (boolean) items.get(i)[1];
                boolean bBoundary = (boolean) items.get(j)[1];
                if (overlaps(a, b)) {
                    boolean allowed = (aBoundary && contains(a, b)) || (bBoundary && contains(b, a));
                    assertThat(allowed).as("%s vs %s", items.get(i)[2], items.get(j)[2]).isTrue();
                }
            }
        }
        for (LabelVis label : info.labels) {
            for (ElementVis e : info.elements) {
                assertThat(overlaps(label.rect, e.rect)).isFalse();
            }
            assertThat(label.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(label.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(label.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(label.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }
}
