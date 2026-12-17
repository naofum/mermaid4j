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
package io.github.naofum.mermaid4j.internal.block;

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

class BlockLayoutTest {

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
        BlockModel model = BlockParser.parse(pre, ctx);
        return BlockLayout.layout(model, ctx);
    }

    private static final class BlockVis {
        String label;
        Rect rect;
        RectNode container;
        Group group;
        TextNode text;
        final List<SceneNode> graphics = new ArrayList<>();
    }

    private static final class LinkLabelVis {
        String text;
        Rect rect;
        RectNode background;
        TextNode node;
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

    private static List<BlockVis> blocks(DiagramLayout layout) {
        List<BlockVis> result = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            TextNode text = null;
            RectNode container = null;
            RectNode labelBackground = null;
            List<RectNode> rects = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof TextNode t && text == null) {
                    text = t;
                } else if (child instanceof RectNode r) {
                    rects.add(r);
                    if (r.rx() == 6.0 && r.ry() == 6.0) {
                        container = r;
                    }
                    if (r.rx() == 3.0 && r.ry() == 3.0) {
                        labelBackground = r;
                    }
                }
            }
            if (text == null || labelBackground != null) {
                continue;
            }
            BlockVis vis = new BlockVis();
            vis.label = joinText(text);
            vis.text = text;
            vis.container = container;
            vis.group = group;
            RectNode shapeRect = container != null ? container : (rects.isEmpty() ? null : rects.get(0));
            if (shapeRect != null) {
                vis.rect = new Rect(shapeRect.x(), shapeRect.y(), shapeRect.width(), shapeRect.height());
            }
            for (SceneNode child : group.children()) {
                if (child != text) {
                    vis.graphics.add(child);
                }
            }
            result.add(vis);
        }
        return result;
    }

    private static Map<String, BlockVis> byLabel(List<BlockVis> blocks) {
        Map<String, BlockVis> map = new LinkedHashMap<>();
        for (BlockVis block : blocks) {
            map.put(block.label, block);
        }
        return map;
    }

    private static List<Group> edgeGroups(DiagramLayout layout) {
        List<Group> result = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            boolean hasText = false;
            for (SceneNode child : group.children()) {
                if (child instanceof TextNode) {
                    hasText = true;
                }
            }
            if (!hasText) {
                result.add(group);
            }
        }
        return result;
    }

    private static List<LinkLabelVis> linkLabels(DiagramLayout layout) {
        List<LinkLabelVis> result = new ArrayList<>();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            TextNode text = null;
            RectNode background = null;
            for (SceneNode child : group.children()) {
                if (child instanceof TextNode t) {
                    text = t;
                } else if (child instanceof RectNode r && r.rx() == 3.0 && r.ry() == 3.0) {
                    background = r;
                }
            }
            if (text != null && background != null) {
                LinkLabelVis vis = new LinkLabelVis();
                vis.text = joinText(text);
                vis.node = text;
                vis.background = background;
                vis.rect = new Rect(background.x(), background.y(), background.width(), background.height());
                result.add(vis);
            }
        }
        return result;
    }

    private static boolean contains(Rect outer, Rect inner) {
        return outer.x() <= inner.x() + 1e-6 && outer.y() <= inner.y() + 1e-6
                && outer.right() + 1e-6 >= inner.right() && outer.bottom() + 1e-6 >= inner.bottom();
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    @Test
    void gridPlacementWrapsSpacesNestsCompositesAndUsesUniformColumnWidth() {
        DiagramLayout layout = layout("""
                block
                  columns 4
                  a["A"] b:2
                  block:group:2
                    columns 2
                    x["X"] y["Y"] z["Z"]
                  end
                  space:2
                """);
        List<BlockVis> blockList = blocks(layout);
        assertThat(blockList).hasSize(6);
        Map<String, BlockVis> map = byLabel(blockList);
        BlockVis a = map.get("A");
        BlockVis b = map.get("b");
        BlockVis group = map.get("group");
        BlockVis x = map.get("X");
        BlockVis y = map.get("Y");
        BlockVis z = map.get("Z");

        assertThat(group.container).isNotNull();
        assertThat(a.rect.x()).isCloseTo(0.0, offset(1e-6));
        assertThat(a.rect.y()).isCloseTo(0.0, offset(1e-6));
        assertThat(a.rect.width()).isCloseTo(90.0, offset(1e-6));
        assertThat(a.rect.height()).isCloseTo(44.0, offset(1e-6));
        assertThat(b.rect.x()).isCloseTo(102.0, offset(1e-6));
        assertThat(b.rect.y()).isCloseTo(0.0, offset(1e-6));
        assertThat(b.rect.width()).isCloseTo(192.0, offset(1e-6));
        assertThat(b.rect.height()).isCloseTo(44.0, offset(1e-6));
        assertThat(group.rect.x()).isCloseTo(0.0, offset(1e-6));
        assertThat(group.rect.y()).isCloseTo(56.0, offset(1e-6));
        assertThat(group.rect.width()).isCloseTo(192.0, offset(1e-6));
        assertThat(group.rect.height()).isCloseTo(136.0, offset(1e-6));

        assertThat(x.rect.x()).isCloseTo(10.0, offset(1e-6));
        assertThat(x.rect.y()).isCloseTo(82.0, offset(1e-6));
        assertThat(x.rect.width()).isCloseTo(80.0, offset(1e-6));
        assertThat(x.rect.height()).isCloseTo(44.0, offset(1e-6));
        assertThat(y.rect.x()).isCloseTo(102.0, offset(1e-6));
        assertThat(y.rect.y()).isCloseTo(82.0, offset(1e-6));
        assertThat(z.rect.x()).isCloseTo(10.0, offset(1e-6));
        assertThat(z.rect.y()).isCloseTo(138.0, offset(1e-6));

        assertThat(contains(group.rect, x.rect)).isTrue();
        assertThat(contains(group.rect, y.rect)).isTrue();
        assertThat(contains(group.rect, z.rect)).isTrue();
        assertThat(overlaps(x.rect, y.rect)).isFalse();
        assertThat(overlaps(y.rect, z.rect)).isFalse();
        assertThat(overlaps(a.rect, b.rect)).isFalse();
        assertThat(overlaps(a.rect, group.rect)).isFalse();
        assertThat(overlaps(b.rect, group.rect)).isFalse();

        Rect header = textBounds(group.text);
        assertThat(overlaps(header, x.rect)).isFalse();
        assertThat(overlaps(header, y.rect)).isFalse();
        assertThat(overlaps(header, z.rect)).isFalse();
        assertThat(contains(group.rect, header)).isTrue();

        for (BlockVis block : blockList) {
            assertThat(block.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(block.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(block.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(block.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        }
        assertThat(layout.width()).isCloseTo(294.0, offset(1e-6));
        assertThat(layout.height()).isCloseTo(192.0, offset(1e-6));
    }

    @Test
    void allTwelveShapesAndCompositesUseThemeColorsAndGeometry() {
        String source = """
                block
                columns 4
                r["矩形"] ro("角丸") st(["スタジアム"]) sub[["サブルーチン"]]
                cy[("円柱")] ci(("円")) dci((("二重円"))) di{"菱形"}
                he{{"六角形"}} as>"非対称"] pr[/"平行右"/] pl[\\"平行左"\\]
                block:grp
                  k["内側"]
                end
                """;
        DiagramLayout layout = layout(source);
        List<BlockVis> blockList = blocks(layout);
        assertThat(blockList).hasSize(14);
        Map<String, BlockVis> map = byLabel(blockList);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        Map<String, Integer> geometryCounts = Map.ofEntries(
                Map.entry("矩形", 1), Map.entry("角丸", 1), Map.entry("スタジアム", 1),
                Map.entry("サブルーチン", 3), Map.entry("円柱", 2), Map.entry("円", 1),
                Map.entry("二重円", 2), Map.entry("菱形", 1), Map.entry("六角形", 1),
                Map.entry("非対称", 1), Map.entry("平行右", 1), Map.entry("平行左", 1));
        for (Map.Entry<String, Integer> entry : geometryCounts.entrySet()) {
            BlockVis block = map.get(entry.getKey());
            assertThat(block).as(entry.getKey()).isNotNull();
            assertThat(block.graphics).as(entry.getKey()).hasSize(entry.getValue());
            assertThat(block.container).isNull();
            assertThat(block.text.fill().color().hex()).isEqualTo(palette.nodeText().hex());
            assertThat(block.text.fontSize()).isCloseTo(16.0, offset(1e-9));
            assertThat(block.text.bold()).isFalse();
            boolean hasFill = false;
            for (SceneNode graphic : block.graphics) {
                io.github.naofum.mermaid4j.internal.scene.Fill fill = null;
                io.github.naofum.mermaid4j.internal.scene.Stroke stroke = null;
                if (graphic instanceof RectNode rect) {
                    fill = rect.fill();
                    stroke = rect.stroke();
                } else if (graphic instanceof PathNode path) {
                    fill = path.fill();
                    stroke = path.stroke();
                } else if (graphic instanceof EllipseNode ellipse) {
                    fill = ellipse.fill();
                    stroke = ellipse.stroke();
                }
                assertThat(graphic).isInstanceOfAny(RectNode.class, PathNode.class, EllipseNode.class);
                assertThat(stroke).isNotNull();
                assertThat(stroke.color().hex()).isEqualTo(palette.nodeStroke().hex());
                assertThat(stroke.width()).isCloseTo(1.2, offset(1e-9));
                if (fill != null) {
                    assertThat(fill.color().hex()).isEqualTo(palette.nodeFill().hex());
                    hasFill = true;
                }
            }
            assertThat(hasFill).as(entry.getKey()).isTrue();
        }

        BlockVis grp = map.get("grp");
        BlockVis inner = map.get("内側");
        assertThat(grp.container).isNotNull();
        assertThat(grp.container.rx()).isCloseTo(6.0, offset(1e-9));
        assertThat(grp.container.ry()).isCloseTo(6.0, offset(1e-9));
        assertThat(grp.container.fill().color().hex()).isEqualTo(palette.clusterFill().hex());
        assertThat(grp.container.stroke().color().hex()).isEqualTo(palette.clusterStroke().hex());
        assertThat(grp.container.stroke().width()).isCloseTo(1.2, offset(1e-9));
        assertThat(grp.text.fill().color().hex()).isEqualTo(palette.clusterText().hex());
        assertThat(grp.text.bold()).isTrue();
        assertThat(grp.graphics).hasSize(1);
        assertThat(contains(grp.rect, inner.rect)).isTrue();
        assertThat(overlaps(textBounds(grp.text), inner.rect)).isFalse();
    }

    @Test
    void linksUseEvenPortsOutwardStubsArrowsAndAvoidingLabels() {
        DiagramLayout layout = layout("""
                block
                columns 2
                a["A"] b["B"]
                a --> b
                a --> b
                a -- "ラベル" --> b
                a --- b
                """);
        Map<String, BlockVis> blocks = byLabel(blocks(layout));
        BlockVis a = blocks.get("A");
        BlockVis b = blocks.get("B");
        assertThat(a.rect.y()).isCloseTo(b.rect.y(), offset(1e-6));
        assertThat(a.rect.x()).isLessThan(b.rect.x());

        List<Group> edges = edgeGroups(layout);
        assertThat(edges).hasSize(4);
        double[] fractions = {0.2, 0.4, 0.6, 0.8};
        for (int i = 0; i < 4; i++) {
            Group edge = edges.get(i);
            boolean arrow = i < 3;
            assertThat(edge.children()).hasSize(arrow ? 2 : 1);
            PathNode body = (PathNode) edge.children().get(0);
            assertThat(body.fill()).isNull();
            assertThat(body.stroke().color().hex()).isEqualTo(Themes.of(Theme.DEFAULT).line().hex());
            assertThat(body.stroke().width()).isCloseTo(1.4, offset(1e-9));
            assertThat(body.path().segments()).hasSize(2);
            Path.MoveTo move = (Path.MoveTo) body.path().segments().get(0);
            Path.CubicTo cubic = (Path.CubicTo) body.path().segments().get(1);
            double expectedY = a.rect.y() + a.rect.height() * fractions[i];
            assertThat(move.x()).isCloseTo(a.rect.right(), offset(1e-6));
            assertThat(move.y()).isCloseTo(expectedY, offset(1e-6));
            assertThat(cubic.c1x()).isCloseTo(a.rect.right() + 24.0, offset(1e-6));
            assertThat(cubic.c1y()).isCloseTo(expectedY, offset(1e-6));
            assertThat(cubic.c2x()).isCloseTo(b.rect.x() - 24.0, offset(1e-6));
            assertThat(cubic.c2y()).isCloseTo(expectedY, offset(1e-6));
            if (arrow) {
                assertThat(cubic.x()).isCloseTo(b.rect.x() - 9.0, offset(1e-6));
                assertThat(cubic.y()).isCloseTo(expectedY, offset(1e-6));
                PathNode triangle = (PathNode) edge.children().get(1);
                assertThat(triangle.fill().color().hex()).isEqualTo(Themes.of(Theme.DEFAULT).line().hex());
                assertThat(triangle.stroke()).isNull();
                Path.MoveTo tip = (Path.MoveTo) triangle.path().segments().get(0);
                assertThat(tip.x()).isCloseTo(b.rect.x(), offset(1e-6));
                assertThat(tip.y()).isCloseTo(expectedY, offset(1e-6));
                assertThat(triangle.path().segments()).hasSize(4);
            } else {
                assertThat(cubic.x()).isCloseTo(b.rect.x(), offset(1e-6));
                assertThat(cubic.y()).isCloseTo(expectedY, offset(1e-6));
            }
        }

        List<LinkLabelVis> labels = linkLabels(layout);
        assertThat(labels).hasSize(1);
        LinkLabelVis label = labels.get(0);
        assertThat(label.text).isEqualTo("ラベル");
        assertThat(label.background.fill().color().hex())
                .isEqualTo(Themes.of(Theme.DEFAULT).edgeLabelBackground().hex());
        assertThat(label.background.rx()).isCloseTo(3.0, offset(1e-9));
        assertThat(label.node.fill().color().hex()).isEqualTo(Themes.of(Theme.DEFAULT).text().hex());
        assertThat(overlaps(label.rect, a.rect)).isFalse();
        assertThat(overlaps(label.rect, b.rect)).isFalse();
        assertThat(label.rect.x()).isGreaterThanOrEqualTo(-1e-6);
        assertThat(label.rect.y()).isGreaterThanOrEqualTo(-1e-6);
        assertThat(label.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
        assertThat(label.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
        assertThat(contains(label.rect, textBounds(label.node))).isTrue();

        DiagramLayout vertical = layout("""
                block
                columns 1
                a["A"]
                b["B"]
                a --> b
                """);
        Map<String, BlockVis> vblocks = byLabel(blocks(vertical));
        BlockVis va = vblocks.get("A");
        BlockVis vb = vblocks.get("B");
        assertThat(va.rect.centerX()).isCloseTo(vb.rect.centerX(), offset(1e-6));
        assertThat(va.rect.y()).isLessThan(vb.rect.y());
        Group vedge = edgeGroups(vertical).get(0);
        PathNode vbody = (PathNode) vedge.children().get(0);
        Path.MoveTo vmove = (Path.MoveTo) vbody.path().segments().get(0);
        Path.CubicTo vcubic = (Path.CubicTo) vbody.path().segments().get(1);
        assertThat(vmove.x()).isCloseTo(va.rect.centerX(), offset(1e-6));
        assertThat(vmove.y()).isCloseTo(va.rect.bottom(), offset(1e-6));
        assertThat(vcubic.c1x()).isCloseTo(vmove.x(), offset(1e-6));
        assertThat(vcubic.c1y()).isCloseTo(vmove.y() + 24.0, offset(1e-6));
        assertThat(vcubic.c2x()).isCloseTo(vb.rect.centerX(), offset(1e-6));
        assertThat(vcubic.c2y()).isCloseTo(vb.rect.y() - 24.0, offset(1e-6));
        assertThat(vcubic.x()).isCloseTo(vb.rect.centerX(), offset(1e-6));
        assertThat(vcubic.y()).isCloseTo(vb.rect.y() - 9.0, offset(1e-6));
    }

    @Test
    void htmlWarningsMultipleLinkLabelsAndDeterminismHold() {
        String source = """
                block
                columns 2
                a["開始 <b>処理</b>"] b["終了"]
                a -- "データ<br>送信" --> b
                a -- "確認" --> b
                block:g
                  x["内部"]
                end
                """;
        List<RenderWarning> warnings = new ArrayList<>();
        DiagramLayout first = layout(source, warnings);
        assertThat(warnings).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        Map<String, BlockVis> blocks = byLabel(blocks(first));
        assertThat(blocks.keySet()).contains("開始 処理", "終了", "g", "内部");
        List<LinkLabelVis> labels = linkLabels(first);
        assertThat(labels).extracting(l -> l.text).containsExactly("データ\n送信", "確認");
        List<Rect> blockRects = new ArrayList<>();
        for (BlockVis block : blocks.values()) {
            blockRects.add(block.rect);
        }
        for (int i = 0; i < labels.size(); i++) {
            LinkLabelVis label = labels.get(i);
            for (Rect blockRect : blockRects) {
                assertThat(overlaps(label.rect, blockRect)).isFalse();
            }
            for (int j = i + 1; j < labels.size(); j++) {
                assertThat(overlaps(label.rect, labels.get(j).rect)).isFalse();
            }
            assertThat(label.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(label.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(label.rect.right()).isLessThanOrEqualTo(first.width() + 1e-6);
            assertThat(label.rect.bottom()).isLessThanOrEqualTo(first.height() + 1e-6);
            assertThat(contains(label.rect, textBounds(label.node))).isTrue();
        }
        BlockVis g = blocks.get("g");
        assertThat(contains(g.rect, blocks.get("内部").rect)).isTrue();
        assertThat(overlaps(textBounds(g.text), blocks.get("内部").rect)).isFalse();

        DiagramLayout second = layout(source, new ArrayList<>());
        assertThat(second.width()).isEqualTo(first.width());
        assertThat(second.height()).isEqualTo(first.height());
        Map<String, BlockVis> secondBlocks = byLabel(blocks(second));
        for (String label : blocks.keySet()) {
            assertThat(secondBlocks.get(label).rect).isEqualTo(blocks.get(label).rect);
        }
        List<LinkLabelVis> secondLabels = linkLabels(second);
        assertThat(secondLabels).extracting(l -> l.rect)
                .containsExactlyElementsOf(labels.stream().map(l -> l.rect).toList());
    }
}
