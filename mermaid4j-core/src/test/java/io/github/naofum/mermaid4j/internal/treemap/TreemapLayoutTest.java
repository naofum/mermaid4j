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
package io.github.naofum.mermaid4j.internal.treemap;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.StubTextMeasurer;
import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.Curve;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.style.Themes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class TreemapLayoutTest {

    private static RenderContext ctx(List<RenderWarning> warnings) {
        RenderConfig config = new RenderConfig(Theme.DEFAULT, "sans-serif", 16.0, "#ffffff", "m4j",
                Duration.ofSeconds(30), Curve.BASIS, 200.0);
        return new RenderContext(config, new StubTextMeasurer(), warnings, Long.MAX_VALUE);
    }

    private static DiagramLayout layout(String source) {
        PreprocessedSource pre = SourcePreprocessor.process(source);
        RenderContext ctx = ctx(new ArrayList<>());
        TreemapModel model = TreemapParser.parse(pre, ctx);
        return TreemapLayout.layout(model, ctx);
    }

    private static final class TextVis {
        String text;
        Rect rect;
        TextNode node;
    }

    private static final class NodeVis {
        String label;
        String value;
        Rect rect;
        String fillHex;
        String strokeHex;
        double strokeWidth;
        final List<TextVis> texts = new ArrayList<>();

        Rect textRect(int index) {
            return texts.get(index).rect;
        }
    }

    private static final class Infos {
        final List<NodeVis> nodes = new ArrayList<>();

        NodeVis node(String label) {
            return nodes.stream().filter(n -> n.label.equals(label)).findFirst().orElseThrow();
        }
    }

    private static Infos inspect(DiagramLayout layout) {
        Infos info = new Infos();
        for (SceneNode node : layout.nodes()) {
            if (!(node instanceof Group group)) {
                continue;
            }
            RectNode rect = null;
            List<TextNode> texts = new ArrayList<>();
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode r) {
                    rect = r;
                } else if (child instanceof TextNode t) {
                    texts.add(t);
                }
            }
            assertThat(rect).isNotNull();
            NodeVis nv = new NodeVis();
            nv.rect = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
            nv.fillHex = rect.fill().color().hex();
            nv.strokeHex = rect.stroke().color().hex();
            nv.strokeWidth = rect.stroke().width();
            if (!texts.isEmpty()) {
                List<TextVis> textList = new ArrayList<>();
                for (TextNode t : texts) {
                    TextVis tv = textVis(t);
                    nv.texts.add(tv);
                    textList.add(tv);
                }
                nv.label = textList.get(0).text.replace("\n", "");
                if (textList.size() > 1) {
                    nv.value = textList.get(1).text;
                }
            }
            info.nodes.add(nv);
        }
        return info;
    }

    private static TextVis textVis(TextNode t) {
        String text = joinLines(t);
        double width = t.lines().stream().mapToDouble(TextNode.Line::width).max().orElse(0.0);
        double top = t.lines().stream().mapToDouble(TextNode.Line::baselineY).min().orElse(0.0) - t.fontSize();
        double bottom = t.lines().stream().mapToDouble(TextNode.Line::baselineY).max().orElse(0.0)
                + t.fontSize() * 0.25;
        TextVis tv = new TextVis();
        tv.text = text;
        tv.node = t;
        tv.rect = new Rect(t.left(), top, width, bottom - top);
        return tv;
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

    private static boolean contains(Rect outer, Rect inner) {
        return outer.x() <= inner.x() + 1e-6 && outer.y() <= inner.y() + 1e-6
                && outer.right() + 1e-6 >= inner.right() && outer.bottom() + 1e-6 >= inner.bottom();
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.right() - 1e-6 && b.x() < a.right() - 1e-6
                && a.y() < b.bottom() - 1e-6 && b.y() < a.bottom() - 1e-6;
    }

    private static String mixHex(io.github.naofum.mermaid4j.internal.color.Rgba color,
                                 io.github.naofum.mermaid4j.internal.color.Rgba bg, double ratio) {
        double bgRatio = 1.0 - ratio;
        return String.format("#%02x%02x%02x",
                (int) Math.round(color.r() * ratio + bg.r() * bgRatio),
                (int) Math.round(color.g() * ratio + bg.g() * bgRatio),
                (int) Math.round(color.b() * ratio + bg.b() * bgRatio));
    }

    private static String darkenHex(io.github.naofum.mermaid4j.internal.color.Rgba c) {
        return String.format("#%02x%02x%02x",
                (int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                (int) Math.round(c.b() * 0.72));
    }

    @Test
    void tilesAreasProportionallyAndNestsSectionsWithColorsAndLabels() {
        DiagramLayout layout = layout("""
                treemap
                "Products"
                    "Electronics"
                        "Phones": 50
                        "Computers": 30
                    "Clothing"
                        "Men's": 40
                        "Women's": 40
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.nodes).hasSize(7);
        NodeVis products = info.node("Products");
        NodeVis electronics = info.node("Electronics");
        NodeVis clothing = info.node("Clothing");
        NodeVis phones = info.node("Phones");
        NodeVis computers = info.node("Computers");
        NodeVis mens = info.node("Men's");
        NodeVis womens = info.node("Women's");

        assertThat(products.rect.width()).isCloseTo(640.0, offset(1e-6));
        assertThat(products.rect.height()).isCloseTo(420.0, offset(1e-6));
        assertThat(products.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.08));
        assertThat(products.strokeHex).isEqualTo(darkenHex(palette.pieColor(0)));
        assertThat(products.strokeWidth).isCloseTo(1.2, offset(1e-6));
        assertThat(electronics.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.08));
        assertThat(clothing.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.08));
        assertThat(phones.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.42));
        assertThat(phones.strokeWidth).isCloseTo(1.0, offset(1e-6));
        assertThat(phones.value).isEqualTo("50");
        assertThat(computers.value).isEqualTo("30");
        assertThat(products.value).isNull();

        assertThat(contains(products.rect, electronics.rect)).isTrue();
        assertThat(contains(products.rect, clothing.rect)).isTrue();
        assertThat(overlaps(electronics.rect, clothing.rect)).isFalse();
        assertThat(contains(electronics.rect, phones.rect)).isTrue();
        assertThat(contains(electronics.rect, computers.rect)).isTrue();
        assertThat(overlaps(phones.rect, computers.rect)).isFalse();
        assertThat(contains(clothing.rect, mens.rect)).isTrue();
        assertThat(contains(clothing.rect, womens.rect)).isTrue();
        assertThat(overlaps(mens.rect, womens.rect)).isFalse();

        assertThat(electronics.rect.width() * electronics.rect.height())
                .isCloseTo(clothing.rect.width() * clothing.rect.height(), offset(1e-3));
        assertThat(area(phones)).isCloseTo(area(computers) * 50.0 / 30.0, offset(1e-5));
        assertThat(area(mens)).isCloseTo(area(womens), offset(1e-5));

        for (NodeVis node : info.nodes) {
            assertThat(node.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(node.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(node.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(node.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            for (TextVis t : node.texts) {
                assertThat(contains(node.rect, t.rect)).as("text %s inside %s", t.text, node.label).isTrue();
            }
        }
    }

    private static double area(NodeVis node) {
        return node.rect.width() * node.rect.height();
    }

    @Test
    void multipleRootsUseSequentialColorsAndTinyLabelsAreSkipped() {
        DiagramLayout layout = layout("""
                treemap
                "Alpha": 100
                "Beta"
                    "B1": 50
                    "B2": 50
                "Gamma"
                    "Big": 1000
                    "Small": 0.1
                """);
        Infos info = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(info.nodes).hasSize(7);
        NodeVis alpha = info.node("Alpha");
        NodeVis beta = info.node("Beta");
        NodeVis gamma = info.node("Gamma");
        NodeVis b1 = info.node("B1");
        assertThat(alpha.fillHex).isEqualTo(mixHex(palette.pieColor(0), palette.background(), 0.22));
        assertThat(beta.fillHex).isEqualTo(mixHex(palette.pieColor(1), palette.background(), 0.08));
        assertThat(b1.fillHex).isEqualTo(mixHex(palette.pieColor(1), palette.background(), 0.32));
        assertThat(gamma.fillHex).isEqualTo(mixHex(palette.pieColor(2), palette.background(), 0.08));
        List<Rect> roots = List.of(alpha.rect, beta.rect, gamma.rect);
        for (int i = 0; i < roots.size(); i++) {
            for (int j = i + 1; j < roots.size(); j++) {
                assertThat(overlaps(roots.get(i), roots.get(j))).isFalse();
            }
        }
        assertThat(area(alpha) / area(beta)).isCloseTo(100.0 / 100.0, offset(1e-4));
        assertThat(area(alpha) / area(gamma)).isCloseTo(100.0 / 1000.1, offset(1e-4));
        assertThat(info.nodes).anyMatch(n -> n.label == null);
        for (NodeVis node : info.nodes) {
            for (TextVis t : node.texts) {
                assertThat(contains(node.rect, t.rect)).as("text %s inside %s", t.text, node.label).isTrue();
            }
        }
    }

    @Test
    void htmlWarningsCjkWrappingAndDeepContainmentHold() {
        List<RenderWarning> warnings = new ArrayList<>();
        PreprocessedSource pre = SourcePreprocessor.process("""
                treemap
                "製品 <b>太字</b>"
                    "電子機器"
                        "スマートフォン": 50
                        "パソコン": 30
                    "衣類"
                        "メンズ": 40
                        "レディース": 40
                """);
        RenderContext ctx = ctx(warnings);
        TreemapModel model = TreemapParser.parse(pre, ctx);
        DiagramLayout layout = TreemapLayout.layout(model, ctx);
        Infos info = inspect(layout);
        assertThat(warnings).extracting(RenderWarning::code).contains(WarningCodes.HTML_IGNORED);
        assertThat(info.nodes).extracting(n -> n.label).contains("製品 太字", "電子機器", "衣類",
                "スマートフォン", "パソコン", "メンズ", "レディース");
        NodeVis root = info.node("製品 太字");
        NodeVis electronics = info.node("電子機器");
        NodeVis phones = info.node("スマートフォン");
        assertThat(contains(root.rect, electronics.rect)).isTrue();
        assertThat(contains(electronics.rect, phones.rect)).isTrue();
        for (NodeVis node : info.nodes) {
            for (TextVis t : node.texts) {
                assertThat(contains(node.rect, t.rect)).isTrue();
                assertThat(t.rect.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(t.rect.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(t.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(t.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            }
        }
    }

    @Test
    void layoutIsDeterministicAndValuesAreFormattedWithoutTrailingZeros() {
        String source = """
                treemap
                "Root"
                    "A": 0.1
                    "B": 0.2
                    "C": 1.25
                """;
        DiagramLayout first = layout(source);
        DiagramLayout second = layout(source);
        assertThat(first.width()).isEqualTo(second.width());
        assertThat(first.height()).isEqualTo(second.height());
        assertThat(first.nodes()).hasSameSizeAs(second.nodes());
        Infos info = inspect(first);
        assertThat(info.node("A").value).isEqualTo("0.1");
        assertThat(info.node("C").value).isEqualTo("1.25");
        assertThat(info.node("Root").rect.width()).isCloseTo(640.0, offset(1e-6));
        assertThat(info.node("Root").rect.height()).isCloseTo(420.0, offset(1e-6));
    }
}
