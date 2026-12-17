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
package io.github.naofum.mermaid4j.internal.packet;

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
import io.github.naofum.mermaid4j.internal.scene.SceneBounds;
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

class PacketLayoutTest {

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
        PacketModel model = PacketParser.parse(pre, ctx);
        return PacketLayout.layout(model, ctx);
    }

    private static final class RowVis {
        final List<TextNode> bits = new ArrayList<>();
    }

    private static final class SegmentVis {
        Rect rect;
        RectNode node;
        TextNode text;
    }

    private static final class GraphVis {
        final List<RowVis> rows = new ArrayList<>();
        final List<SegmentVis> segments = new ArrayList<>();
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
            boolean allText = !group.children().isEmpty();
            for (SceneNode child : group.children()) {
                if (!(child instanceof TextNode)) {
                    allText = false;
                }
            }
            if (allText) {
                RowVis row = new RowVis();
                for (SceneNode child : group.children()) {
                    row.bits.add((TextNode) child);
                }
                vis.rows.add(row);
                continue;
            }
            SegmentVis segment = new SegmentVis();
            for (SceneNode child : group.children()) {
                if (child instanceof RectNode rect) {
                    segment.node = rect;
                    segment.rect = new Rect(rect.x(), rect.y(), rect.width(), rect.height());
                } else if (child instanceof TextNode text) {
                    segment.text = text;
                }
            }
            if (segment.rect != null) {
                vis.segments.add(segment);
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

    @Test
    void splitsFieldsAcrossRowsWithBitNumbersProportionalWidthsAndColors() {
        DiagramLayout layout = layout("""
                packet
                title Test
                0-15: "A"
                16-47: "Multi"
                48: "B"
                """);
        GraphVis vis = inspect(layout);
        ThemePalette palette = Themes.of(Theme.DEFAULT);
        assertThat(vis.rows).hasSize(2);
        assertThat(vis.rows.get(0).bits).hasSize(32);
        assertThat(vis.rows.get(1).bits).hasSize(32);
        assertThat(vis.rows.get(0).bits).extracting(PacketLayoutTest::joinText)
                .containsExactlyElementsOf(numbers(0, 32));
        assertThat(vis.rows.get(1).bits).extracting(PacketLayoutTest::joinText)
                .containsExactlyElementsOf(numbers(32, 32));
        assertThat(vis.segments).hasSize(4);

        SegmentVis field0 = vis.segments.get(0);
        SegmentVis field1Row0 = vis.segments.get(1);
        SegmentVis field1Row1 = vis.segments.get(2);
        SegmentVis field2 = vis.segments.get(3);
        assertThat(field0.rect.width()).isCloseTo(16.0 * 32.0 - 5.0, offset(1e-6));
        assertThat(field1Row0.rect.width()).isCloseTo(16.0 * 32.0 - 5.0, offset(1e-6));
        assertThat(field1Row1.rect.width()).isCloseTo(16.0 * 32.0 - 5.0, offset(1e-6));
        assertThat(field2.rect.width()).isCloseTo(32.0 - 5.0, offset(1e-6));
        for (SegmentVis segment : vis.segments) {
            assertThat(segment.rect.height()).isCloseTo(27.0, offset(1e-6));
            assertThat(segment.text).isNotNull();
        }
        assertThat(field1Row0.rect.x() - field0.rect.x()).isCloseTo(16.0 * 32.0, offset(1e-6));
        assertThat(field1Row1.rect.x()).isCloseTo(field0.rect.x(), offset(1e-6));
        assertThat(field1Row1.rect.y() - field1Row0.rect.y()).isCloseTo(48.0, offset(1e-6));
        assertThat(field2.rect.y()).isCloseTo(field1Row1.rect.y(), offset(1e-6));
        assertThat(field2.rect.x() - field1Row1.rect.x()).isCloseTo(16.0 * 32.0, offset(1e-6));

        assertThat(field0.node.fill().color().hex()).isEqualTo(palette.pieColor(0).hex());
        assertThat(field0.node.fill().effectiveAlpha()).isCloseTo(0.25, offset(1e-9));
        assertThat(field0.node.stroke().color().hex()).isEqualTo(palette.pieColor(0).hex());
        assertThat(field0.node.stroke().width()).isCloseTo(1.2, offset(1e-9));
        assertThat(field1Row0.node.fill().color().hex()).isEqualTo(palette.pieColor(1).hex());
        assertThat(field1Row1.node.fill().color().hex()).isEqualTo(palette.pieColor(1).hex());
        assertThat(field2.node.fill().color().hex()).isEqualTo(palette.pieColor(2).hex());
        assertThat(field0.node.fill().effectiveAlpha()).isCloseTo(0.25, offset(1e-9));

        assertThat(joinText(field0.text)).isEqualTo("A");
        assertThat(joinText(field1Row0.text)).isEqualTo("Multi");
        assertThat(joinText(field1Row1.text)).isEqualTo("Multi");
        assertThat(joinText(field2.text)).isEqualTo("B");
        assertThat(field0.text.fill().color().hex()).isEqualTo(palette.nodeText().hex());
        assertThat(field0.text.fontSize()).isCloseTo(10.0, offset(1e-9));
        assertThat(vis.rows.get(0).bits.get(0).fill().color().hex()).isEqualTo(palette.line().hex());
        assertThat(vis.rows.get(0).bits.get(0).fontSize()).isCloseTo(10.0, offset(1e-9));
        assertThat(vis.rows.get(0).bits.get(1).anchorX() - vis.rows.get(0).bits.get(0).anchorX())
                .isCloseTo(32.0, offset(1e-6));
        assertThat(vis.rows.get(0).bits.get(0).anchorX() - field0.rect.x())
                .isCloseTo(16.0 - 2.5, offset(1e-6));

        for (int i = 0; i < vis.segments.size(); i++) {
            SegmentVis segment = vis.segments.get(i);
            assertThat(contains(segment.rect, textBounds(segment.text))).isTrue();
            assertThat(segment.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(segment.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(segment.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
            assertThat(segment.rect.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            for (int j = i + 1; j < vis.segments.size(); j++) {
                assertThat(overlaps(segment.rect, vis.segments.get(j).rect)).isFalse();
            }
            for (RowVis row : vis.rows) {
                for (TextNode bit : row.bits) {
                    assertThat(overlaps(segment.rect, textBounds(bit))).isFalse();
                }
            }
        }
        for (RowVis row : vis.rows) {
            for (TextNode bit : row.bits) {
                Rect bounds = textBounds(bit);
                assertThat(bounds.x()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(bounds.y()).isGreaterThanOrEqualTo(-1e-6);
                assertThat(bounds.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
                assertThat(bounds.bottom()).isLessThanOrEqualTo(layout.height() + 1e-6);
            }
        }
    }

    private static List<String> numbers(int start, int count) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(Integer.toString(start + i));
        }
        return out;
    }

    @Test
    void labelsAreDrawnOnlyWhenTheyFitTheirSegment() {
        DiagramLayout layout = layout("""
                packet
                0: "A very long label"
                +1: "A"
                +1: "これは非常に長いラベルです"
                +1: "短"
                """);
        GraphVis vis = inspect(layout);
        assertThat(vis.segments).hasSize(4);
        for (int i = 0; i < 4; i++) {
            assertThat(vis.segments.get(i).rect.width()).isCloseTo(27.0, offset(1e-6));
            assertThat(vis.segments.get(i).rect.x() - vis.segments.get(0).rect.x())
                    .isCloseTo(i * 32.0, offset(1e-6));
        }
        assertThat(vis.segments.get(0).text).isNull();
        assertThat(joinText(vis.segments.get(1).text)).isEqualTo("A");
        assertThat(vis.segments.get(2).text).isNull();
        assertThat(joinText(vis.segments.get(3).text)).isEqualTo("短");
        assertThat(contains(vis.segments.get(1).rect, textBounds(vis.segments.get(1).text))).isTrue();
        assertThat(contains(vis.segments.get(3).rect, textBounds(vis.segments.get(3).text))).isTrue();
        for (SegmentVis segment : vis.segments) {
            assertThat(segment.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(segment.rect.right()).isLessThanOrEqualTo(layout.width() + 1e-6);
        }
    }

    @Test
    void normalizesFieldOnceAndKeepsCjkAndDeterminism() {
        String source = """
                packet
                title Check
                0-47: "Label <b>Bold</b> 送信元"
                48-95: "短い"
                """;
        List<RenderWarning> warnings = new ArrayList<>();
        DiagramLayout first = layout(source, warnings);
        assertThat(warnings).extracting(RenderWarning::code).containsExactly(WarningCodes.HTML_IGNORED);
        GraphVis vis = inspect(first);
        assertThat(vis.rows).hasSize(3);
        assertThat(vis.segments).hasSize(4);
        assertThat(joinText(vis.segments.get(0).text)).isEqualTo("Label Bold 送信元");
        assertThat(joinText(vis.segments.get(1).text)).isEqualTo("Label Bold 送信元");
        assertThat(joinText(vis.segments.get(2).text)).isEqualTo("短い");
        assertThat(joinText(vis.segments.get(3).text)).isEqualTo("短い");
        for (SegmentVis segment : vis.segments) {
            assertThat(contains(segment.rect, textBounds(segment.text))).isTrue();
            assertThat(segment.rect.x()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(segment.rect.y()).isGreaterThanOrEqualTo(-1e-6);
            assertThat(segment.rect.right()).isLessThanOrEqualTo(first.width() + 1e-6);
            assertThat(segment.rect.bottom()).isLessThanOrEqualTo(first.height() + 1e-6);
        }
        DiagramLayout second = layout(source, new ArrayList<>());
        assertThat(second.width()).isEqualTo(first.width());
        assertThat(second.height()).isEqualTo(first.height());
        GraphVis secondVis = inspect(second);
        assertThat(secondVis.segments).hasSameSizeAs(vis.segments);
        for (int i = 0; i < vis.segments.size(); i++) {
            assertThat(secondVis.segments.get(i).rect).isEqualTo(vis.segments.get(i).rect);
            assertThat(secondVis.segments.get(i).text).isNotNull();
            assertThat(joinText(secondVis.segments.get(i).text))
                    .isEqualTo(joinText(vis.segments.get(i).text));
        }
        assertThat(secondVis.rows).hasSameSizeAs(vis.rows);
        for (int r = 0; r < vis.rows.size(); r++) {
            assertThat(secondVis.rows.get(r).bits).hasSize(32);
            for (int c = 0; c < 32; c++) {
                assertThat(secondVis.rows.get(r).bits.get(c).anchorX())
                        .isCloseTo(vis.rows.get(r).bits.get(c).anchorX(), offset(1e-9));
            }
        }
    }

    @Test
    void gapsRemainBlankAndHighestBitDeterminesRows() {
        DiagramLayout layout = layout("""
                packet
                64-95: "Upper"
                96-97: "Single"
                """);
        GraphVis vis = inspect(layout);
        assertThat(vis.rows).hasSize(4);
        int bitCount = 0;
        for (RowVis row : vis.rows) {
            bitCount += row.bits.size();
        }
        assertThat(bitCount).isEqualTo(128);
        assertThat(vis.rows.get(3).bits).extracting(PacketLayoutTest::joinText)
                .containsExactlyElementsOf(numbers(96, 32));
        assertThat(vis.segments).hasSize(2);
        SegmentVis upper = vis.segments.get(0);
        SegmentVis single = vis.segments.get(1);
        assertThat(upper.rect.width()).isCloseTo(32.0 * 32.0 - 5.0, offset(1e-6));
        assertThat(single.rect.width()).isCloseTo(2.0 * 32.0 - 5.0, offset(1e-6));
        assertThat(single.rect.y() - upper.rect.y()).isCloseTo(48.0, offset(1e-6));
        assertThat(single.rect.x()).isCloseTo(upper.rect.x(), offset(1e-6));
        assertThat(joinText(upper.text)).isEqualTo("Upper");
        assertThat(joinText(single.text)).isEqualTo("Single");
        assertThat(vis.rows.get(0).bits).allSatisfy(bit ->
                assertThat(textBounds(bit).bottom()).isLessThan(upper.rect.y()));
    }
}
