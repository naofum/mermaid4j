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
package io.github.naofum.mermaid4j.internal.architecture;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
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
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class ArchitectureLayoutTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        return layout(source, new ArrayList<>());
    }

    private static DiagramLayout layout(String source, List<RenderWarning> warnings) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx(warnings);
        ArchitectureModel model = ArchitectureParser.parse(pre, ctx);
        return ArchitectureLayout.layout(model, ctx);
    }

    private static final class CardVis {
        String title;
        Rect rect;
        TextNode text;
        RectNode card;
        final List<SceneNode> iconNodes = new ArrayList<>();
    }

    private static final class HeaderVis {
        String title;
        TextNode text;
        final List<SceneNode> iconNodes = new ArrayList<>();
    }

    private static final class EdgeVis {
        final List<SceneNode> children = new ArrayList<>();

        PathNode body() {
            return (PathNode) children.get(0);
        }
    }

    private static final class GraphVis {
        final List<Rect> groupContainers = new ArrayList<>();
        final Map<String, CardVis> cards = new LinkedHashMap<>();
        final Map<String, HeaderVis> headers = new LinkedHashMap<>();
        final List<EllipseNode> junctions = new ArrayList<>();
        final List<EdgeVis> edges = new ArrayList<>();
    }

    private static String joinText(TextNode text) {
        StringBuilder sb = new StringBuilder();
        for (TextNode.Line line : text.lines()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(line.text());
        }
        return sb.toString();
    }

    private static Rect textBounds(TextNode text) {
        double top = Double.POSITIVE_INFINITY;
        double bottom = Double.NEGATIVE_INFINITY;
        double left = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        for (TextNode.Line line : text.lines()) {
            top = Math.min(top, line.baselineY() - text.fontSize());
            bottom = Math.max(bottom, line.baselineY() + text.fontSize() * 0.25);
            left = Math.min(left, text.leftX(line));
            right = Math.max(right, text.leftX(line) + line.width());
        }
        return new Rect(left, top, right - left, bottom - top);
    }

    private static GraphVis inspect(DiagramLayout layout) {
        GraphVis vis = new GraphVis();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            TextNode text = null;
            RectNode card = null;
            RectNode container = null;
            List<RectNode> rects = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof TextNode t && text == null) {
                    text = t;
                } else if (child instanceof RectNode r) {
                    rects.add(r);
                    if (r.rx() == 8.0 && r.ry() == 8.0) {
                        card = r;
                    }
                    if (r.rx() == 10.0 && r.ry() == 10.0) {
                        container = r;
                    }
                }
            }
            if (text != null && card != null) {
                CardVis cv = new CardVis();
                cv.title = joinText(text);
                cv.text = text;
                cv.card = card;
                cv.rect = new Rect(card.x(), card.y(), card.width(), card.height());
                for (SceneNode child : group.children()) {
                    if (child != text && child != card) {
                        cv.iconNodes.add(child);
                    }
                }
                vis.cards.put(cv.title, cv);
                continue;
            }
            if (container != null && text == null) {
                vis.groupContainers.add(new Rect(container.x(), container.y(), container.width(), container.height()));
                continue;
            }
            if (text != null) {
                HeaderVis hv = new HeaderVis();
                hv.title = joinText(text);
                hv.text = text;
                for (SceneNode child : group.children()) {
                    if (child != text) {
                        hv.iconNodes.add(child);
                    }
                }
                vis.headers.put(hv.title, hv);
                continue;
            }
            if (group.children().size() == 1 && group.children().get(0) instanceof EllipseNode ellipse) {
                vis.junctions.add(ellipse);
                continue;
            }
            boolean allPath = !group.children().isEmpty();
            for (SceneNode child : group.children()) {
                if (!(child instanceof PathNode)) {
                    allPath = false;
                }
            }
            if (allPath) {
                EdgeVis ev = new EdgeVis();
                ev.children.addAll(group.children());
                vis.edges.add(ev);
            }
        }
        return vis;
    }

    private static boolean contains(Rect outer, Rect inner) {
        return outer.x() <= inner.x() + 1e-6 && outer.y() <= inner.y() + 1e-6
                && outer.right() + 1e-6 >= inner.right() && outer.bottom() + 1e-6 >= inner.bottom();
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    private static Rect ellipseRect(EllipseNode ellipse) {
        return new Rect(ellipse.cx() - ellipse.rx(), ellipse.cy() - ellipse.ry(),
                ellipse.rx() * 2.0, ellipse.ry() * 2.0);
    }

    @Test
    void nestedGroupsPlaceItemsAndKeepContainment() {
        DiagramLayout layout = layout("""
                architecture-beta
                group api(cloud)[API]
                group data(database)[データ層] in api
                service web(server)[Web] in api
                service app(server)[App] in api
                service db(database)[DB] in data
                service cache(disk)[Cache] in data
                service gateway(internet)[Gateway]
                junction j1 in api
                """);
        GraphVis vis = inspect(layout);
        assertThat(vis.groupContainers).hasSize(2);
        assertThat(vis.headers).containsOnlyKeys("API", "データ層");
        assertThat(vis.cards.keySet()).containsExactly("Web", "App", "DB", "Cache", "Gateway");
        assertThat(vis.junctions).hasSize(1);

        Rect api = vis.groupContainers.get(0);
        Rect data = vis.groupContainers.get(1);
        Rect web = vis.cards.get("Web").rect;
        Rect app = vis.cards.get("App").rect;
        Rect db = vis.cards.get("DB").rect;
        Rect cache = vis.cards.get("Cache").rect;
        Rect gateway = vis.cards.get("Gateway").rect;
        Rect junction = ellipseRect(vis.junctions.get(0));

        assertThat(contains(api, data)).isTrue();
        assertThat(contains(api, web)).isTrue();
        assertThat(contains(api, app)).isTrue();
        assertThat(contains(api, junction)).isTrue();
        assertThat(contains(data, db)).isTrue();
        assertThat(contains(data, cache)).isTrue();
        assertThat(overlaps(api, gateway)).isFalse();

        for (Rect child : List.of(data, web, app, junction)) {
            for (Rect other : List.of(data, web, app, junction)) {
                if (child != other) {
                    assertThat(overlaps(child, other)).isFalse();
                }
            }
        }
        assertThat(overlaps(db, cache)).isFalse();
        assertThat(vis.junctions.get(0).rx()).isCloseTo(7.0, offset(1e-9));
        assertThat(vis.junctions.get(0).ry()).isCloseTo(7.0, offset(1e-9));

        Rect apiHeader = textBounds(vis.headers.get("API").text);
        Rect dataHeader = textBounds(vis.headers.get("データ層").text);
        assertThat(contains(api, apiHeader)).isTrue();
        assertThat(contains(data, dataHeader)).isTrue();
        for (Rect child : List.of(data, web, app, junction)) {
            assertThat(overlaps(apiHeader, child)).isFalse();
        }
        assertThat(overlaps(dataHeader, db)).isFalse();
        assertThat(overlaps(dataHeader, cache)).isFalse();

        for (CardVis card : vis.cards.values()) {
            assertThat(contains(card.rect, textBounds(card.text))).as(card.title).isTrue();
            assertThat(card.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(card.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        for (Rect rect : vis.groupContainers) {
            assertThat(rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        assertThat(web.x()).isLessThan(app.x());
        assertThat(api.width()).isGreaterThanOrEqualTo(web.width() + app.width());
    }

    @Test
    void iconsUseThemeColorsAndDistinctVectorGeometry() {
        DiagramLayout layout = layout("""
                architecture
                group gcloud(cloud)[Cloud]
                service sserver(server)[Server] in gcloud
                service sdb(database)[Database] in gcloud
                service sdisk(disk)[Disk] in gcloud
                service sinet(internet)[Internet] in gcloud
                service scloud(cloud)[CloudSvc] in gcloud
                """);
        GraphVis vis = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(vis.groupContainers).hasSize(1);
        Rect groupRect = vis.groupContainers.get(0);
        HeaderVis header = vis.headers.get("Cloud");
        assertThat(header.text.bold()).isTrue();
        assertThat(header.text.fill().color().hex()).isEqualTo(palette.clusterText().hex());
        assertThat(header.iconNodes).hasSize(1);
        assertThat(header.iconNodes.get(0)).isInstanceOf(PathNode.class);
        SceneBounds.Bounds headerIconBounds = SceneBounds.ofAll(header.iconNodes);
        assertThat(headerIconBounds.minX()).isGreaterThanOrEqualTo(groupRect.x());
        assertThat(headerIconBounds.minY()).isGreaterThanOrEqualTo(groupRect.y());
        assertThat(headerIconBounds.maxX()).isLessThanOrEqualTo(groupRect.right());
        assertThat(headerIconBounds.maxY()).isLessThanOrEqualTo(groupRect.bottom());

        Map<String, Integer> expectedIconCounts = Map.of(
                "Server", 2, "Database", 2, "Disk", 2, "Internet", 3, "CloudSvc", 1);
        for (Map.Entry<String, Integer> entry : expectedIconCounts.entrySet()) {
            CardVis card = vis.cards.get(entry.getKey());
            assertThat(card).as(entry.getKey()).isNotNull();
            assertThat(card.iconNodes).as(entry.getKey()).hasSize(entry.getValue());
            assertThat(card.card.fill().color().hex()).isEqualTo(palette.nodeFill().hex());
            assertThat(card.card.stroke().color().hex()).isEqualTo(palette.nodeStroke().hex());
            assertThat(card.card.stroke().width()).isCloseTo(1.2, offset(1e-9));
            assertThat(card.card.rx()).isCloseTo(8.0, offset(1e-9));
            assertThat(card.text.fill().color().hex()).isEqualTo(palette.nodeText().hex());
            assertThat(card.text.bold()).isFalse();
            SceneBounds.Bounds bounds = SceneBounds.ofAll(card.iconNodes);
            assertThat(bounds.minX()).isGreaterThanOrEqualTo(card.rect.x());
            assertThat(bounds.minY()).isGreaterThanOrEqualTo(card.rect.y());
            assertThat(bounds.maxX()).isLessThanOrEqualTo(card.rect.right());
            assertThat(bounds.maxY()).isLessThanOrEqualTo(card.rect.bottom());
            for (SceneNode icon : card.iconNodes) {
                io.github.naofum.mermaid4j.internal.scene.Stroke stroke = null;
                io.github.naofum.mermaid4j.internal.scene.Fill fill = null;
                if (icon instanceof RectNode rect) {
                    stroke = rect.stroke();
                    fill = rect.fill();
                } else if (icon instanceof PathNode path) {
                    stroke = path.stroke();
                    fill = path.fill();
                } else if (icon instanceof EllipseNode ellipse) {
                    stroke = ellipse.stroke();
                    fill = ellipse.fill();
                }
                assertThat(stroke).isNotNull();
                assertThat(stroke.color().hex()).isEqualTo(palette.nodeStroke().hex());
                assertThat(stroke.width()).isCloseTo(1.4, offset(1e-9));
                if (fill != null) {
                    assertThat(fill.color().hex()).isEqualTo(palette.nodeStroke().hex());
                    assertThat(fill.effectiveAlpha()).isCloseTo(0.16, offset(1e-9));
                }
            }
        }
        assertThat(vis.cards.get("Server").iconNodes).allMatch(n -> n instanceof RectNode);
        assertThat(vis.cards.get("Database").iconNodes).anyMatch(n -> n instanceof PathNode);
        assertThat(vis.cards.get("Database").iconNodes).anyMatch(n -> n instanceof EllipseNode);
        assertThat(vis.cards.get("Disk").iconNodes).anyMatch(n -> n instanceof RectNode);
        assertThat(vis.cards.get("Disk").iconNodes).anyMatch(n -> n instanceof EllipseNode);
        assertThat(vis.cards.get("Internet").iconNodes).allMatch(n -> n instanceof EllipseNode);
        assertThat(vis.cards.get("CloudSvc").iconNodes).allMatch(n -> n instanceof PathNode);
    }

    @Test
    void edgesHonorSidesEvenPortsGroupBoundariesAndArrowShortening() {
        DiagramLayout layout = layout("""
                architecture
                group left(cloud)[Left]
                service a(server)[A] in left
                service b(server)[B] in left
                service c(server)[C]
                junction j
                a:R -- L:b
                a:R --> L:b
                a:R <--> L:b
                b:R <-- L:c
                a:B --> T:j
                c:B -- T:j
                a:R -- L:b{group}
                """);
        GraphVis vis = inspect(layout);
        assertThat(vis.groupContainers).hasSize(1);
        assertThat(vis.edges).hasSize(7);
        Rect left = vis.groupContainers.get(0);
        Rect a = vis.cards.get("A").rect;
        Rect b = vis.cards.get("B").rect;
        Rect c = vis.cards.get("C").rect;
        EllipseNode junction = vis.junctions.get(0);
        double jx = junction.cx();
        double jy = junction.cy();
        double jr = 7.0;
        double ax = a.right();
        double bx = b.x();
        double cx = c.x();
        double bRight = b.right();

        assertThat(left.centerY()).isLessThan(b.centerY());

        Path.MoveTo m0 = move(vis.edges.get(0));
        Path.CubicTo c0 = cubic(vis.edges.get(0));
        double frac0a = 2.0 / 5.0;
        double frac0b = 1.0 / 4.0;
        assertPort(m0, ax, a.y() + a.height() * frac0a);
        assertPort(c0, bx, b.y() + b.height() * frac0b);
        assertControl(c0, ax + 24.0, a.y() + a.height() * frac0a, bx - 24.0,
                b.y() + b.height() * frac0b);
        assertThat(vis.edges.get(0).children).hasSize(1);

        Path.MoveTo m1 = move(vis.edges.get(1));
        Path.CubicTo c1 = cubic(vis.edges.get(1));
        double frac1a = 3.0 / 5.0;
        double frac1b = 2.0 / 4.0;
        assertPort(m1, ax, a.y() + a.height() * frac1a);
        assertPort(c1, bx - 9.0, b.y() + b.height() * frac1b);
        assertThat(vis.edges.get(1).children).hasSize(2);
        assertTriangle(vis.edges.get(1).children.get(1), bx, b.y() + b.height() * frac1b,
                bx - 9.0, b.y() + b.height() * frac1b);

        Path.MoveTo m2 = move(vis.edges.get(2));
        Path.CubicTo c2 = cubic(vis.edges.get(2));
        double frac2a = 4.0 / 5.0;
        double frac2b = 3.0 / 4.0;
        assertPort(m2, ax + 9.0, a.y() + a.height() * frac2a);
        assertPort(c2, bx - 9.0, b.y() + b.height() * frac2b);
        assertThat(vis.edges.get(2).children).hasSize(3);
        assertTriangle(vis.edges.get(2).children.get(1), ax, a.y() + a.height() * frac2a,
                ax + 9.0, a.y() + a.height() * frac2a);
        assertTriangle(vis.edges.get(2).children.get(2), bx, b.y() + b.height() * frac2b,
                bx - 9.0, b.y() + b.height() * frac2b);

        Path.MoveTo m3 = move(vis.edges.get(3));
        Path.CubicTo c3 = cubic(vis.edges.get(3));
        assertPort(m3, bRight + 9.0, b.centerY());
        assertPort(c3, cx, c.centerY());
        assertThat(vis.edges.get(3).children).hasSize(2);
        assertTriangle(vis.edges.get(3).children.get(1), bRight, b.centerY(),
                bRight + 9.0, b.centerY());

        Path.MoveTo m4 = move(vis.edges.get(4));
        Path.CubicTo c4 = cubic(vis.edges.get(4));
        assertPort(m4, a.centerX(), a.bottom());
        assertPort(c4, jx, jy - jr - 9.0);
        assertControl(c4, a.centerX(), a.bottom() + 24.0, jx, jy - jr - 24.0);
        assertThat(vis.edges.get(4).children).hasSize(2);
        assertTriangle(vis.edges.get(4).children.get(1), jx, jy - jr, jx, jy - jr - 9.0);

        Path.MoveTo m5 = move(vis.edges.get(5));
        Path.CubicTo c5 = cubic(vis.edges.get(5));
        assertPort(m5, c.centerX(), c.bottom());
        assertPort(c5, jx, jy - jr);
        assertControl(c5, c.centerX(), c.bottom() + 24.0, jx, jy - jr - 24.0);
        assertThat(vis.edges.get(5).children).hasSize(1);

        Path.MoveTo m6 = move(vis.edges.get(6));
        Path.CubicTo c6 = cubic(vis.edges.get(6));
        double frac6a = 1.0 / 5.0;
        assertPort(m6, ax, a.y() + a.height() * frac6a);
        assertPort(c6, left.x(), left.y() + left.height() / 2.0);
        assertControl(c6, ax + 24.0, a.y() + a.height() * frac6a, left.x() - 24.0,
                left.y() + left.height() / 2.0);
        assertThat(vis.edges.get(6).children).hasSize(1);

        for (EdgeVis edge : vis.edges) {
            SceneBounds.Bounds bounds = SceneBounds.ofAll(edge.children);
            assertThat(bounds.minX()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(bounds.minY()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(bounds.maxX()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(bounds.maxY()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
    }

    private static Path.MoveTo move(EdgeVis edge) {
        return (Path.MoveTo) edge.body().path().segments().get(0);
    }

    private static Path.CubicTo cubic(EdgeVis edge) {
        return (Path.CubicTo) edge.body().path().segments().get(1);
    }

    private static void assertPort(Path.MoveTo move, double x, double y) {
        assertThat(move.x()).isCloseTo(x, offset(1e-6));
        assertThat(move.y()).isCloseTo(y, offset(1e-6));
    }

    private static void assertPort(Path.CubicTo cubic, double x, double y) {
        assertThat(cubic.x()).isCloseTo(x, offset(1e-6));
        assertThat(cubic.y()).isCloseTo(y, offset(1e-6));
    }

    private static void assertControl(Path.CubicTo cubic, double c1x, double c1y, double c2x, double c2y) {
        assertThat(cubic.c1x()).isCloseTo(c1x, offset(1e-6));
        assertThat(cubic.c1y()).isCloseTo(c1y, offset(1e-6));
        assertThat(cubic.c2x()).isCloseTo(c2x, offset(1e-6));
        assertThat(cubic.c2y()).isCloseTo(c2y, offset(1e-6));
    }

    private static void assertTriangle(SceneNode node, double tipX, double tipY,
                                       double baseX, double baseY) {
        assertThat(node).isInstanceOf(PathNode.class);
        PathNode triangle = (PathNode) node;
        assertThat(triangle.stroke()).isNull();
        assertThat(triangle.fill().color().hex()).isEqualTo(Themes.of(Theme.DEFAULT).line().hex());
        assertThat(triangle.path().segments()).hasSize(4);
        Path.MoveTo tip = (Path.MoveTo) triangle.path().segments().get(0);
        Path.LineTo p1 = (Path.LineTo) triangle.path().segments().get(1);
        Path.LineTo p2 = (Path.LineTo) triangle.path().segments().get(2);
        assertThat(tip.x()).isCloseTo(tipX, offset(1e-6));
        assertThat(tip.y()).isCloseTo(tipY, offset(1e-6));
        assertThat((p1.x() + p2.x()) / 2.0).isCloseTo(baseX, offset(1e-6));
        assertThat((p1.y() + p2.y()) / 2.0).isCloseTo(baseY, offset(1e-6));
        assertThat(Math.hypot(p1.x() - p2.x(), p1.y() - p2.y())).isCloseTo(9.0, offset(1e-6));
    }

    @Test
    void htmlWarningsCjkWrappingShelfPackingAndDeterminismHold() {
        String source = """
                architecture-beta
                group 基盤(cloud)[基盤 <b>層</b>]
                service 認証(server)[認証サービス] in 基盤
                service 決済(server)[決済サービス] in 基盤
                service 通知(server)[通知サービス] in 基盤
                service ログ(database)[ログ保存] in 基盤
                service 監視(internet)[監視] in 基盤
                service 詳細(server)[とても長いサービス名で幅を超えて折り返されるラベル] in 基盤
                service 外部(disk)[外部連携]
                service 予備(server)[予備]
                service 開発(server)[開発]
                service 検証(server)[検証]
                service 本番(server)[本番]
                """;
        List<RenderWarning> warnings = new ArrayList<>();
        DiagramLayout first = layout(source, warnings);
        assertThat(warnings).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        GraphVis vis = inspect(first);
        assertThat(vis.headers).containsKey("基盤 層");
        assertThat(vis.cards).hasSize(11);
        assertThat(vis.cards.keySet()).contains("認証サービス", "決済サービス", "通知サービス",
                "ログ保存", "監視", "外部連携", "予備", "開発", "検証", "本番");
        CardVis longCard = vis.cards.values().stream()
                .filter(card -> card.title.startsWith("とても長いサービス名"))
                .findFirst()
                .orElseThrow();
        assertThat(longCard.text.lines()).hasSizeGreaterThan(1);
        assertThat(longCard.rect.height()).isGreaterThan(56.0);
        Rect groupRect = vis.groupContainers.get(0);
        Rect headerRect = textBounds(vis.headers.get("基盤 層").text);
        assertThat(contains(groupRect, headerRect)).isTrue();

        List<Rect> allCards = new ArrayList<>();
        for (CardVis card : vis.cards.values()) {
            assertThat(contains(groupRect, card.rect)).isEqualTo(card.title.contains("サービス")
                    || List.of("ログ保存", "監視").contains(card.title));
            assertThat(card.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.rect.right()).isLessThanOrEqualTo(first.width() + 1e-6);
            assertThat(card.rect.bottom()).isLessThanOrEqualTo(first.height() + 1e-6);
            allCards.add(card.rect);
        }
        for (int i = 0; i < allCards.size(); i++) {
            for (int j = i + 1; j < allCards.size(); j++) {
                assertThat(overlaps(allCards.get(i), allCards.get(j))).isFalse();
            }
        }
        long maxRight = (long) allCards.stream().mapToDouble(Rect::right).max().orElse(0.0);
        assertThat(first.width()).isGreaterThanOrEqualTo((int) maxRight);
        DiagramLayout second = layout(source, new ArrayList<>());
        assertThat(second.width()).isEqualTo(first.width());
        assertThat(second.height()).isEqualTo(first.height());
        GraphVis secondVis = inspect(second);
        for (String title : vis.cards.keySet()) {
            assertThat(secondVis.cards.get(title).rect).isEqualTo(vis.cards.get(title).rect);
        }
        assertThat(secondVis.groupContainers).containsExactlyElementsOf(vis.groupContainers);
    }
}
