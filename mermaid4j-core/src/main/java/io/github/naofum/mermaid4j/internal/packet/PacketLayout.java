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
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.RectNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.SceneOps;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.ArrayList;
import java.util.List;

/**
 * Packet 図のレイアウトとシーン構築。
 */
public final class PacketLayout {

    private static final int BITS_PER_ROW = 32;
    private static final double BIT_WIDTH = 32.0;
    private static final double BLOCK_HEIGHT = 27.0;
    private static final double PAD_X = 5.0;
    private static final double BLOCK_TOP = 16.0;
    private static final double ROW_PITCH = 48.0;
    private static final double BIT_LABEL_TOP = 3.0;
    private static final double FIELD_FILL_OPACITY = 0.25;
    private static final double FIELD_STROKE = 1.2;

    private PacketLayout() {
    }

    /**
     * Packet 図をレイアウトする。
     */
    public static DiagramLayout layout(PacketModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final PacketModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec bitFont;
        private final FontSpec labelFont;
        private final Fill bitText;
        private final Fill labelText;

        Impl(PacketModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = ctx.config().fontFamily();
            double fontSize = ctx.config().fontSize();
            this.bitFont = new FontSpec(Math.max(9.0, fontSize - 6.0), false, false);
            this.labelFont = new FontSpec(Math.max(10.0, fontSize - 6.0), false, false);
            this.bitText = Fill.of(palette.line());
            this.labelText = Fill.of(palette.nodeText());
        }

        DiagramLayout run() {
            int maxEnd = 0;
            for (PacketField field : model.fields()) {
                maxEnd = Math.max(maxEnd, field.endBit());
            }
            int rows = maxEnd / BITS_PER_ROW + 1;
            List<SceneNode> scene = new ArrayList<>();
            for (int row = 0; row < rows; row++) {
                ctx.checkDeadline();
                List<SceneNode> bitNodes = new ArrayList<>(BITS_PER_ROW);
                double topY = row * ROW_PITCH + BIT_LABEL_TOP;
                for (int col = 0; col < BITS_PER_ROW; col++) {
                    int bit = row * BITS_PER_ROW + col;
                    List<String> lines = List.of(Integer.toString(bit));
                    TextBlock block = TextBlock.measure(measurer, bitFont, lines);
                    double x = col * BIT_WIDTH + BIT_WIDTH / 2.0;
                    bitNodes.add(TextNode.fromBlock(x, topY, Anchor.MIDDLE, block, bitFont,
                            fontFamily, bitText));
                }
                scene.add(Group.identified(bitNodes));
            }
            for (int index = 0; index < model.fields().size(); index++) {
                ctx.checkDeadline();
                PacketField field = model.fields().get(index);
                Rgba color = palette.pieColor(index);
                List<String> baseLines = LabelNormalizer.normalize(field.label(), field.line(),
                        field.column(), warnings, measurer, labelFont, 0.0, true);
                int firstRow = field.startBit() / BITS_PER_ROW;
                int lastRow = field.endBit() / BITS_PER_ROW;
                for (int row = firstRow; row <= lastRow; row++) {
                    ctx.checkDeadline();
                    int rowStart = row * BITS_PER_ROW;
                    int segStart = Math.max(field.startBit(), rowStart);
                    int segEnd = Math.min(field.endBit(), rowStart + BITS_PER_ROW - 1);
                    int bits = segEnd - segStart + 1;
                    int col = segStart - rowStart;
                    double x = col * BIT_WIDTH + PAD_X / 2.0;
                    double width = bits * BIT_WIDTH - PAD_X;
                    double y = row * ROW_PITCH + BLOCK_TOP;
                    Rect rect = new Rect(x, y, width, BLOCK_HEIGHT);
                    List<SceneNode> nodes = new ArrayList<>();
                    nodes.add(RectNode.plain(rect.x(), rect.y(), rect.width(), rect.height(),
                            Fill.of(color, FIELD_FILL_OPACITY), Stroke.of(color, FIELD_STROKE)));
                    List<String> wrapped = new ArrayList<>();
                    double wrapWidth = Math.max(10.0, width - 4.0);
                    for (String baseLine : baseLines) {
                        wrapped.addAll(LabelNormalizer.wrapLine(baseLine, wrapWidth, measurer, labelFont));
                    }
                    TextBlock block = TextBlock.measure(measurer, labelFont, wrapped);
                    if (block.width() <= width - 4.0 + 1e-9
                            && block.height() <= BLOCK_HEIGHT - 0.5 * labelFont.size() - 2.0 + 1e-9) {
                        double topY = rect.y() + (BLOCK_HEIGHT - block.height()) / 2.0;
                        nodes.add(TextNode.fromBlock(rect.centerX(), topY, Anchor.MIDDLE, block,
                                labelFont, fontFamily, labelText));
                    }
                    scene.add(Group.identified(nodes));
                }
            }
            return SceneOps.normalize(scene);
        }
    }
}
