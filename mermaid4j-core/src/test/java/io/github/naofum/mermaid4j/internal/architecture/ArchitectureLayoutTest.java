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
import io.github.naofum.mermaid4j.internal.geom.Pt;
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
        Rect labelRect;
        Rect footprint;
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
                cv.labelRect = textBounds(text);
                cv.footprint = Rect.union(cv.rect, cv.labelRect);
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
        CardVis webCard = vis.cards.get("Web");
        CardVis appCard = vis.cards.get("App");
        CardVis dbCard = vis.cards.get("DB");
        CardVis cacheCard = vis.cards.get("Cache");
        CardVis gatewayCard = vis.cards.get("Gateway");
        Rect web = webCard.footprint;
        Rect app = appCard.footprint;
        Rect db = dbCard.footprint;
        Rect cache = cacheCard.footprint;
        Rect gateway = gatewayCard.footprint;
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
            assertThat(card.rect.width()).as(card.title).isCloseTo(64.0, offset(1e-9));
            assertThat(card.rect.height()).as(card.title).isCloseTo(64.0, offset(1e-9));
            assertThat(contains(card.footprint, card.rect)).as(card.title).isTrue();
            assertThat(contains(card.footprint, card.labelRect)).as(card.title).isTrue();
            assertThat(card.labelRect.y()).as(card.title).isGreaterThanOrEqualTo(card.rect.bottom() - 1e-6);
            assertThat(card.text.anchor()).isEqualTo(io.github.naofum.mermaid4j.internal.scene.Anchor.MIDDLE);
            assertThat(card.text.anchorX()).as(card.title).isCloseTo(card.rect.centerX(), offset(1e-6));
            assertThat(card.footprint.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.footprint.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.footprint.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(card.footprint.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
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
            assertThat(card.rect.width()).isCloseTo(64.0, offset(1e-9));
            assertThat(card.rect.height()).isCloseTo(64.0, offset(1e-9));
            assertThat(card.text.fill().color().hex()).isEqualTo(palette.nodeText().hex());
            assertThat(card.text.bold()).isFalse();
            assertThat(card.text.anchor()).isEqualTo(io.github.naofum.mermaid4j.internal.scene.Anchor.MIDDLE);
            assertThat(card.text.anchorX()).isCloseTo(card.rect.centerX(), offset(1e-6));
            assertThat(card.labelRect.y()).isGreaterThanOrEqualTo(card.rect.bottom() - 1e-6);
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

        for (EdgeVis edge : vis.edges) {
            assertOrthogonalBody(edge);
            assertAvoidsCardsAndHeaders(edge, vis);
            SceneBounds.Bounds bounds = SceneBounds.ofAll(edge.children);
            assertThat(bounds.minX()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(bounds.minY()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(bounds.maxX()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(bounds.maxY()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }

        // a:R and b:L have respectively 4 and 3 endpoints; ports are evenly distributed on the frame side.
        boolean[] sourceArrows = {false, false, true};
        boolean[] targetArrows = {false, true, true};
        List<Double> aRightPorts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Pt sourcePort = sourcePort(vis.edges.get(i), sourceArrows[i]);
            assertThat(sourcePort.x()).isCloseTo(a.right(), offset(1e-6));
            assertThat(sourcePort.y()).isBetween(a.y() + 1e-6, a.bottom() - 1e-6);
            aRightPorts.add(sourcePort.y());
        }
        Pt groupSourcePort = sourcePort(vis.edges.get(6), false);
        assertThat(groupSourcePort.x()).isCloseTo(a.right(), offset(1e-6));
        aRightPorts.add(groupSourcePort.y());
        aRightPorts.sort(Double::compare);
        for (int i = 1; i < aRightPorts.size(); i++) {
            assertThat(aRightPorts.get(i) - aRightPorts.get(i - 1)).isCloseTo(64.0 / 5.0, offset(1e-6));
        }
        List<Double> bLeftPorts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Pt targetPort = targetPort(vis.edges.get(i), targetArrows[i]);
            assertThat(targetPort.x()).isCloseTo(b.x(), offset(1e-6));
            assertThat(targetPort.y()).isBetween(b.y() + 1e-6, b.bottom() - 1e-6);
            bLeftPorts.add(targetPort.y());
        }
        bLeftPorts.sort(Double::compare);
        for (int i = 1; i < bLeftPorts.size(); i++) {
            assertThat(bLeftPorts.get(i) - bLeftPorts.get(i - 1)).isCloseTo(64.0 / 4.0, offset(1e-6));
        }

        // a:R -- L:b (no arrows): axis-aligned route between the specified sides.
        EdgeVis plain = vis.edges.get(0);
        Pt source0 = sourcePort(plain, false);
        Pt target0 = targetPort(plain, false);
        assertFirstDirection(plain, 1.0, 0.0);
        assertLastDirection(plain, 1.0, 0.0);
        assertThat(plain.children).hasSize(1);
        assertPoint(firstPoint(plain.body().path()), source0.x(), source0.y());
        assertPoint(lastPoint(plain.body().path()), target0.x(), target0.y());

        // a:R --> L:b: path is shortened on the target side and the triangle tip is on the port.
        EdgeVis targetArrow = vis.edges.get(1);
        Pt source1 = sourcePort(targetArrow, false);
        Pt target1 = targetPort(targetArrow, true);
        assertThat(targetArrow.children).hasSize(2);
        assertPoint(firstPoint(targetArrow.body().path()), source1.x(), source1.y());
        assertPoint(lastPoint(targetArrow.body().path()), target1.x() - 9.0, target1.y());
        assertTriangle(targetArrow.children.get(1), target1.x(), target1.y(),
                target1.x() - 9.0, target1.y());
        assertLastDirection(targetArrow, 1.0, 0.0);

        // a:R <--> L:b: both ends are shortened and both triangles point into the ports.
        EdgeVis bothArrows = vis.edges.get(2);
        Pt source2 = sourcePort(bothArrows, true);
        Pt target2 = targetPort(bothArrows, true);
        assertThat(bothArrows.children).hasSize(3);
        assertPoint(firstPoint(bothArrows.body().path()), source2.x() + 9.0, source2.y());
        assertPoint(lastPoint(bothArrows.body().path()), target2.x() - 9.0, target2.y());
        assertTriangle(bothArrows.children.get(1), source2.x(), source2.y(),
                source2.x() + 9.0, source2.y());
        assertTriangle(bothArrows.children.get(2), target2.x(), target2.y(),
                target2.x() - 9.0, target2.y());
        assertFirstDirection(bothArrows, 1.0, 0.0);
        assertLastDirection(bothArrows, 1.0, 0.0);

        // b:R <-- L:c: source-side arrow.
        EdgeVis sourceArrow = vis.edges.get(3);
        Pt source3 = sourcePort(sourceArrow, true);
        Pt target3 = targetPort(sourceArrow, false);
        assertThat(source3.x()).isCloseTo(b.right(), offset(1e-6));
        assertThat(target3.x()).isCloseTo(c.x(), offset(1e-6));
        assertThat(sourceArrow.children).hasSize(2);
        assertPoint(firstPoint(sourceArrow.body().path()), source3.x() + 9.0, source3.y());
        assertPoint(lastPoint(sourceArrow.body().path()), target3.x(), target3.y());
        assertTriangle(sourceArrow.children.get(1), source3.x(), source3.y(),
                source3.x() + 9.0, source3.y());

        // a:B --> T:j: the target is the junction circle top and the arrow is shortened upward.
        EdgeVis junctionArrow = vis.edges.get(4);
        Pt source4 = sourcePort(junctionArrow, false);
        Pt target4 = targetPort(junctionArrow, true);
        assertPoint(source4, a.centerX(), a.bottom());
        assertPoint(target4, jx, jy - jr);
        assertPoint(firstPoint(junctionArrow.body().path()), source4.x(), source4.y());
        assertPoint(lastPoint(junctionArrow.body().path()), jx, jy - jr - 9.0);
        assertTriangle(junctionArrow.children.get(1), jx, jy - jr, jx, jy - jr - 9.0);
        assertFirstDirection(junctionArrow, 0.0, 1.0);
        assertLastDirection(junctionArrow, 0.0, 1.0);

        // c:B -- T:j: no arrow, endpoint on the junction top.
        EdgeVis junctionPlain = vis.edges.get(5);
        Pt source5 = sourcePort(junctionPlain, false);
        Pt target5 = targetPort(junctionPlain, false);
        assertPoint(source5, c.centerX(), c.bottom());
        assertPoint(target5, jx, jy - jr);
        assertThat(junctionPlain.children).hasSize(1);
        assertFirstDirection(junctionPlain, 0.0, 1.0);
        assertLastDirection(junctionPlain, 0.0, 1.0);

        // a:R -- L:b{group}: the target port is on the parent group's left boundary.
        EdgeVis groupEdge = vis.edges.get(6);
        Pt source6 = sourcePort(groupEdge, false);
        Pt target6 = targetPort(groupEdge, false);
        assertThat(source6.x()).isCloseTo(a.right(), offset(1e-6));
        assertPoint(target6, left.x(), left.centerY());
        assertFirstDirection(groupEdge, 1.0, 0.0);
        assertLastDirection(groupEdge, 1.0, 0.0);
    }

    @Test
    void straightEdgesStayStraightAndAllSidePairsAreOrthogonal() {
        DiagramLayout straightLayout = layout("""
                architecture
                service a(server)[A]
                service b(server)[B]
                a:R -- L:b
                """);
        GraphVis straightVis = inspect(straightLayout);
        assertThat(straightVis.edges).hasSize(1);
        EdgeVis straightEdge = straightVis.edges.get(0);
        assertThat(straightEdge.body().path().segments()).hasSize(2);
        Rect sa = straightVis.cards.get("A").rect;
        Rect sb = straightVis.cards.get("B").rect;
        assertPoint(firstPoint(straightEdge.body().path()), sa.right(), sa.centerY());
        assertPoint(lastPoint(straightEdge.body().path()), sb.x(), sb.centerY());
        assertThat(firstPoint(straightEdge.body().path()).y())
                .isCloseTo(lastPoint(straightEdge.body().path()).y(), offset(1e-6));

        boolean foundBentRoute = false;
        for (ArchitectureSide sourceSide : ArchitectureSide.values()) {
            for (ArchitectureSide targetSide : ArchitectureSide.values()) {
                DiagramLayout layout = layout("""
                        architecture
                        service a(server)[A]
                        service b(server)[B]
                        a:%s -- %s:b
                        """.formatted(sideChar(sourceSide), sideChar(targetSide)));
                GraphVis vis = inspect(layout);
                assertThat(vis.edges).as("%s -> %s", sourceSide, targetSide).hasSize(1);
                EdgeVis edge = vis.edges.get(0);
                assertOrthogonalBody(edge);
                Rect a = vis.cards.get("A").rect;
                Rect b = vis.cards.get("B").rect;
                Pt start = firstPoint(edge.body().path());
                Pt end = lastPoint(edge.body().path());
                assertPoint(start, expectedPort(a, sourceSide).x(), expectedPort(a, sourceSide).y());
                assertPoint(end, expectedPort(b, targetSide).x(), expectedPort(b, targetSide).y());
                assertFirstDirection(edge, normalX(sourceSide), normalY(sourceSide));
                assertLastDirection(edge, -normalX(targetSide), -normalY(targetSide));
                assertDoesNotCrossInterior(edge.body().path(), a);
                assertDoesNotCrossInterior(edge.body().path(), b);
                SceneBounds.Bounds bounds = SceneBounds.ofAll(edge.children);
                assertThat(bounds.minX()).as("%s -> %s", sourceSide, targetSide)
                        .isGreaterThanOrEqualTo(-1e-6);
                assertThat(bounds.minY()).as("%s -> %s", sourceSide, targetSide)
                        .isGreaterThanOrEqualTo(-1e-6);
                assertThat(bounds.maxX()).as("%s -> %s", sourceSide, targetSide)
                        .isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(bounds.maxY()).as("%s -> %s", sourceSide, targetSide)
                        .isLessThanOrEqualTo(layout.height() + 1e-6);
                if (edge.body().path().segments().size() > 2) {
                    foundBentRoute = true;
                }
            }
        }
        assertThat(foundBentRoute).isTrue();
    }

    @Test
    void sideHintsControlPlacementAndAlignRowsAndColumns() {
        String template = """
                architecture
                service a(server)[A]
                service b(server)[B]
                %s
                """;
        String[][] cases = {
                {"a:R -- L:b", "right"},
                {"a:L -- R:b", "left"},
                {"a:B -- T:b", "below"},
                {"a:T -- B:b", "above"}
        };
        for (String[] testCase : cases) {
            GraphVis vis = inspect(layout(template.formatted(testCase[0])));
            Rect a = vis.cards.get("A").rect;
            Rect b = vis.cards.get("B").rect;
            switch (testCase[1]) {
                case "right" -> {
                    assertThat(b.x()).as(testCase[0]).isGreaterThan(a.right());
                    assertThat(b.y()).as(testCase[0]).isCloseTo(a.y(), offset(1e-6));
                }
                case "left" -> {
                    assertThat(b.right()).as(testCase[0]).isLessThan(a.x());
                    assertThat(b.y()).as(testCase[0]).isCloseTo(a.y(), offset(1e-6));
                }
                case "below" -> {
                    assertThat(b.y()).as(testCase[0]).isGreaterThan(a.bottom());
                    assertThat(b.x()).as(testCase[0]).isCloseTo(a.x(), offset(1e-6));
                }
                case "above" -> {
                    assertThat(b.bottom()).as(testCase[0]).isLessThan(a.y());
                    assertThat(b.x()).as(testCase[0]).isCloseTo(a.x(), offset(1e-6));
                }
                default -> throw new AssertionError(testCase[1]);
            }
        }

        DiagramLayout mixed = layout("""
                architecture
                service a(server)[A]
                service b(server)[B]
                service c(server)[C]
                service d(server)[D]
                a:R -- L:b
                a:B -- T:c
                b:B -- T:d
                """);
        GraphVis vis = inspect(mixed);
        Rect a = vis.cards.get("A").rect;
        Rect b = vis.cards.get("B").rect;
        Rect c = vis.cards.get("C").rect;
        Rect d = vis.cards.get("D").rect;
        assertThat(b.x()).isGreaterThan(a.right());
        assertThat(b.y()).isCloseTo(a.y(), offset(1e-6));
        assertThat(c.x()).isCloseTo(a.x(), offset(1e-6));
        assertThat(c.y()).isGreaterThan(a.bottom());
        assertThat(d.x()).isCloseTo(b.x(), offset(1e-6));
        assertThat(d.y()).isCloseTo(c.y(), offset(1e-6));
        assertThat(d.y()).isGreaterThan(b.bottom());
    }

    @Test
    void routesAvoidIntermediateNodesAndGroupHeadersWhileLabelsRenderOverLines() {
        DiagramLayout horizontal = layout("""
                architecture
                service a(server)[A]
                service b(server)[B]
                service c(server)[C]
                a:R -- L:b
                b:R -- L:c
                a:R -- L:c
                """);
        GraphVis horizontalVis = inspect(horizontal);
        assertThat(horizontalVis.edges).hasSize(3);
        Rect ha = horizontalVis.cards.get("A").rect;
        Rect hb = horizontalVis.cards.get("B").rect;
        Rect hc = horizontalVis.cards.get("C").rect;
        assertThat(hb.y()).isCloseTo(ha.y(), offset(1e-6));
        assertThat(hc.y()).isCloseTo(ha.y(), offset(1e-6));
        assertThat(hb.x()).isGreaterThan(ha.right());
        assertThat(hc.x()).isGreaterThan(hb.right());
        for (EdgeVis edge : horizontalVis.edges) {
            assertOrthogonalBody(edge);
            assertAvoidsCardsAndHeaders(edge, horizontalVis);
        }
        EdgeVis skipped = horizontalVis.edges.get(2);
        assertDoesNotCrossInterior(skipped.body().path(), horizontalVis.cards.get("B").rect);
        assertThat(skipped.body().path().segments().size()).isGreaterThan(2);

        DiagramLayout vertical = layout("""
                architecture
                service a(server)[A]
                service c(server)[C]
                a:B --> T:c
                """);
        GraphVis verticalVis = inspect(vertical);
        Rect va = verticalVis.cards.get("A").rect;
        Rect vc = verticalVis.cards.get("C").rect;
        assertThat(vc.x()).isCloseTo(va.x(), offset(1e-6));
        assertThat(vc.y()).isGreaterThan(va.bottom());
        assertThat(verticalVis.cards.get("A").text.lines().get(0).baselineY() - va.bottom())
                .isCloseTo(16.0, offset(1e-6));
        EdgeVis verticalEdge = verticalVis.edges.get(0);
        assertOrthogonalBody(verticalEdge);
        assertAvoidsCardsAndHeaders(verticalEdge, verticalVis);
        assertThat(crossesInterior(verticalEdge.body().path(), verticalVis.cards.get("A").labelRect)).isTrue();
        assertFirstDirection(verticalEdge, 0.0, 1.0);
        assertLastDirection(verticalEdge, 0.0, 1.0);
        assertThat(verticalEdge.body().path().segments()).hasSize(2);

        int edgeIndex = -1;
        int labelIndex = -1;
        List<SceneNode> sceneNodes = vertical.nodes();
        for (int i = 0; i < sceneNodes.size(); i++) {
            if (!(sceneNodes.get(i) instanceof Group group)) {
                continue;
            }
            boolean allPaths = !group.children().isEmpty();
            for (SceneNode child : group.children()) {
                if (!(child instanceof PathNode)) {
                    allPaths = false;
                }
                if (child instanceof TextNode text && "A".equals(joinText(text))) {
                    labelIndex = i;
                }
            }
            if (allPaths && edgeIndex < 0) {
                edgeIndex = i;
            }
        }
        assertThat(edgeIndex).isGreaterThanOrEqualTo(0);
        assertThat(labelIndex).isGreaterThan(edgeIndex);

        DiagramLayout headerLayout = layout("""
                architecture
                group g(cloud)[Header]
                service top(server)[Top] in g
                service bottom(server)[Bottom] in g
                bottom:T --> T:top
                """);
        GraphVis headerVis = inspect(headerLayout);
        Rect top = headerVis.cards.get("Top").rect;
        Rect bottom = headerVis.cards.get("Bottom").rect;
        assertThat(top.x()).isCloseTo(bottom.x(), offset(1e-6));
        assertThat(top.y()).isLessThan(bottom.y());
        EdgeVis headerEdge = headerVis.edges.get(0);
        assertOrthogonalBody(headerEdge);
        assertAvoidsCardsAndHeaders(headerEdge, headerVis);
        assertFirstDirection(headerEdge, 0.0, -1.0);
        assertLastDirection(headerEdge, 0.0, 1.0);
    }

    private static void assertAvoidsCardsAndHeaders(EdgeVis edge, GraphVis vis) {
        for (CardVis card : vis.cards.values()) {
            assertDoesNotCrossInterior(edge.body().path(), card.rect);
        }
        for (EllipseNode junction : vis.junctions) {
            assertDoesNotCrossInterior(edge.body().path(), ellipseRect(junction));
        }
        for (HeaderVis header : vis.headers.values()) {
            assertDoesNotCrossInterior(edge.body().path(), textBounds(header.text));
        }
    }

    private static String sideChar(ArchitectureSide side) {
        return switch (side) {
            case TOP -> "T";
            case BOTTOM -> "B";
            case LEFT -> "L";
            case RIGHT -> "R";
        };
    }

    private static double normalX(ArchitectureSide side) {
        return switch (side) {
            case LEFT -> -1.0;
            case RIGHT -> 1.0;
            default -> 0.0;
        };
    }

    private static double normalY(ArchitectureSide side) {
        return switch (side) {
            case TOP -> -1.0;
            case BOTTOM -> 1.0;
            default -> 0.0;
        };
    }

    private static Pt expectedPort(Rect rect, ArchitectureSide side) {
        return switch (side) {
            case TOP -> new Pt(rect.centerX(), rect.y());
            case BOTTOM -> new Pt(rect.centerX(), rect.bottom());
            case LEFT -> new Pt(rect.x(), rect.centerY());
            case RIGHT -> new Pt(rect.right(), rect.centerY());
        };
    }

    private static Pt sourcePort(EdgeVis edge, boolean arrow) {
        if (arrow) {
            Path.MoveTo tip = (Path.MoveTo) ((PathNode) edge.children.get(1)).path().segments().get(0);
            return new Pt(tip.x(), tip.y());
        }
        return firstPoint(edge.body().path());
    }

    private static Pt targetPort(EdgeVis edge, boolean arrow) {
        if (arrow) {
            Path.MoveTo tip = (Path.MoveTo) ((PathNode) edge.children.get(edge.children.size() - 1))
                    .path().segments().get(0);
            return new Pt(tip.x(), tip.y());
        }
        return lastPoint(edge.body().path());
    }

    private static Pt firstPoint(Path path) {
        Path.MoveTo move = (Path.MoveTo) path.segments().get(0);
        return new Pt(move.x(), move.y());
    }

    private static Pt lastPoint(Path path) {
        Path.Segment segment = path.segments().get(path.segments().size() - 1);
        if (segment instanceof Path.MoveTo move) {
            return new Pt(move.x(), move.y());
        }
        Path.LineTo line = (Path.LineTo) segment;
        return new Pt(line.x(), line.y());
    }

    private static void assertOrthogonalBody(EdgeVis edge) {
        List<Path.Segment> segments = edge.body().path().segments();
        assertThat(segments).isNotEmpty();
        assertThat(segments.get(0)).isInstanceOf(Path.MoveTo.class);
        Pt previous = firstPoint(edge.body().path());
        for (int i = 1; i < segments.size(); i++) {
            assertThat(segments.get(i)).isInstanceOf(Path.LineTo.class);
            Path.LineTo line = (Path.LineTo) segments.get(i);
            Pt current = new Pt(line.x(), line.y());
            double dx = Math.abs(current.x() - previous.x());
            double dy = Math.abs(current.y() - previous.y());
            assertThat(dx < 1e-6 || dy < 1e-6).as("axis-aligned segment %d", i).isTrue();
            assertThat(dx > 1e-6 || dy > 1e-6).as("non-empty segment %d", i).isTrue();
            previous = current;
        }
    }

    private static void assertFirstDirection(EdgeVis edge, double dx, double dy) {
        List<Path.Segment> segments = edge.body().path().segments();
        Path.MoveTo move = (Path.MoveTo) segments.get(0);
        Path.LineTo line = (Path.LineTo) segments.get(1);
        double vx = line.x() - move.x();
        double vy = line.y() - move.y();
        assertThat(Math.hypot(vx, vy)).isPositive();
        assertThat(vx * dy - vy * dx).as("first direction").isCloseTo(0.0, offset(1e-6));
        assertThat(vx * dx + vy * dy).as("first direction").isGreaterThan(0.0);
    }

    private static void assertLastDirection(EdgeVis edge, double dx, double dy) {
        List<Path.Segment> segments = edge.body().path().segments();
        Pt previous = previousPoint(segments, segments.size() - 2);
        Pt last = lastPoint(edge.body().path());
        double vx = last.x() - previous.x();
        double vy = last.y() - previous.y();
        assertThat(Math.hypot(vx, vy)).isPositive();
        assertThat(vx * dy - vy * dx).as("last direction").isCloseTo(0.0, offset(1e-6));
        assertThat(vx * dx + vy * dy).as("last direction").isGreaterThan(0.0);
    }

    private static Pt previousPoint(List<Path.Segment> segments, int index) {
        Path.Segment segment = segments.get(index);
        if (segment instanceof Path.MoveTo move) {
            return new Pt(move.x(), move.y());
        }
        Path.LineTo line = (Path.LineTo) segment;
        return new Pt(line.x(), line.y());
    }

    private static void assertDoesNotCrossInterior(Path path, Rect box) {
        assertThat(crossesInterior(path, box)).isFalse();
    }

    private static boolean crossesInterior(Path path, Rect box) {
        List<Path.Segment> segments = path.segments();
        Pt previous = firstPoint(path);
        for (int i = 1; i < segments.size(); i++) {
            Path.LineTo line = (Path.LineTo) segments.get(i);
            Pt current = new Pt(line.x(), line.y());
            if (Math.abs(previous.y() - current.y()) < 1e-6) {
                double minX = Math.min(previous.x(), current.x());
                double maxX = Math.max(previous.x(), current.x());
                if (previous.y() > box.y() + 1e-6 && previous.y() < box.bottom() - 1e-6
                        && maxX > box.x() + 1e-6 && minX < box.right() - 1e-6) {
                    return true;
                }
            } else {
                double minY = Math.min(previous.y(), current.y());
                double maxY = Math.max(previous.y(), current.y());
                if (previous.x() > box.x() + 1e-6 && previous.x() < box.right() - 1e-6
                        && maxY > box.y() + 1e-6 && minY < box.bottom() - 1e-6) {
                    return true;
                }
            }
            previous = current;
        }
        return false;
    }

    private static void assertPoint(Pt point, double x, double y) {
        assertThat(point.x()).isCloseTo(x, offset(1e-6));
        assertThat(point.y()).isCloseTo(y, offset(1e-6));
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
        assertThat(longCard.footprint.height()).isGreaterThan(64.0);
        Rect groupRect = vis.groupContainers.get(0);
        Rect headerRect = textBounds(vis.headers.get("基盤 層").text);
        assertThat(contains(groupRect, headerRect)).isTrue();

        List<Rect> allCards = new ArrayList<>();
        for (CardVis card : vis.cards.values()) {
            assertThat(contains(groupRect, card.footprint)).isEqualTo(card.title.contains("サービス")
                    || List.of("ログ保存", "監視").contains(card.title));
            assertThat(card.footprint.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.footprint.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(card.footprint.right()).isLessThanOrEqualTo(first.width() + 1e-6);
            assertThat(card.footprint.bottom()).isLessThanOrEqualTo(first.height() + 1e-6);
            allCards.add(card.footprint);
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
            assertThat(secondVis.cards.get(title).footprint).isEqualTo(vis.cards.get(title).footprint);
        }
        assertThat(secondVis.groupContainers).containsExactlyElementsOf(vis.groupContainers);
    }
}
