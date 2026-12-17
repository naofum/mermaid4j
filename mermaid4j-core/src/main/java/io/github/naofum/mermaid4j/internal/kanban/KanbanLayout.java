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
package io.github.naofum.mermaid4j.internal.kanban;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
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
 * Kanban 図のレイアウトとシーン構築。
 */
public final class KanbanLayout {

    private static final double COLUMN_WIDTH = 280.0;
    private static final double COLUMN_GAP = 24.0;
    private static final double COLUMN_PAD = 12.0;
    private static final double COLUMN_TITLE_WRAP = 256.0;
    private static final double COLUMN_RADIUS = 10.0;
    private static final double HEADER_GAP = 8.0;
    private static final double CONTENT_GAP = 12.0;
    private static final double SEPARATOR_WIDTH = 1.0;
    private static final double CARD_WIDTH = 256.0;
    private static final double CARD_PAD = 12.0;
    private static final double CARD_WRAP = 232.0;
    private static final double CARD_RADIUS = 6.0;
    private static final double CARD_GAP = 12.0;
    private static final double META_GAP = 4.0;
    private static final double BOX_STROKE = 1.2;

    private KanbanLayout() {
    }

    private static final class TaskLayout {
        KanbanTask task;
        TextBlock titleBlock;
        final List<TextBlock> metadataBlocks = new ArrayList<>();
        double height;
        double offsetY;
    }

    private static final class ColumnLayout {
        KanbanColumn column;
        TextBlock titleBlock;
        final List<TaskLayout> tasks = new ArrayList<>();
        double separatorY;
        double tasksTop;
        double naturalHeight;
    }

    /**
     * Kanban 図をレイアウトする。
     */
    public static DiagramLayout layout(KanbanModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class Impl {
        private final KanbanModel model;
        private final RenderContext ctx;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec baseFont;
        private final FontSpec headerFont;
        private final FontSpec metaFont;
        private final Fill clusterFill;
        private final Fill clusterText;
        private final Fill nodeFill;
        private final Fill nodeText;
        private final Fill metaText;
        private final Stroke clusterStroke;
        private final Stroke separatorStroke;
        private final Stroke nodeStroke;

        Impl(KanbanModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = ctx.config().fontFamily();
            this.baseFont = ctx.baseFont();
            this.headerFont = ctx.baseFont().withBold(true);
            this.metaFont = new FontSpec(Math.max(10.0, ctx.config().fontSize() - 4.0), false, false);
            this.clusterFill = Fill.of(palette.clusterFill());
            this.clusterText = Fill.of(palette.clusterText());
            this.nodeFill = Fill.of(palette.nodeFill());
            this.nodeText = Fill.of(palette.nodeText());
            this.metaText = Fill.of(palette.text());
            this.clusterStroke = Stroke.of(palette.clusterStroke(), BOX_STROKE);
            this.separatorStroke = Stroke.of(palette.clusterStroke(), SEPARATOR_WIDTH);
            this.nodeStroke = Stroke.of(palette.nodeStroke(), BOX_STROKE);
        }

        DiagramLayout run() {
            List<ColumnLayout> columns = new ArrayList<>(model.columns().size());
            double boardHeight = 0.0;
            for (KanbanColumn column : model.columns()) {
                ctx.checkDeadline();
                ColumnLayout layout = measureColumn(column);
                columns.add(layout);
                boardHeight = Math.max(boardHeight, layout.naturalHeight);
            }
            List<SceneNode> scene = new ArrayList<>();
            for (int index = 0; index < columns.size(); index++) {
                ctx.checkDeadline();
                ColumnLayout column = columns.get(index);
                double x = index * (COLUMN_WIDTH + COLUMN_GAP);
                renderColumn(scene, column, x, boardHeight);
            }
            return SceneOps.normalize(scene);
        }

        private ColumnLayout measureColumn(KanbanColumn column) {
            ctx.checkDeadline();
            ColumnLayout layout = new ColumnLayout();
            layout.column = column;
            List<String> titleLines = LabelNormalizer.normalize(column.title(), column.line(), column.column(),
                    warnings, measurer, headerFont, COLUMN_TITLE_WRAP, true);
            layout.titleBlock = TextBlock.measure(measurer, headerFont, titleLines);
            layout.separatorY = COLUMN_PAD + layout.titleBlock.height() + HEADER_GAP;
            layout.tasksTop = layout.separatorY + CONTENT_GAP;
            double cursor = 0.0;
            for (int i = 0; i < column.tasks().size(); i++) {
                ctx.checkDeadline();
                KanbanTask task = column.tasks().get(i);
                TaskLayout taskLayout = new TaskLayout();
                taskLayout.task = task;
                List<String> lines = LabelNormalizer.normalize(task.title(), task.line(), task.column(),
                        warnings, measurer, baseFont, CARD_WRAP, true);
                taskLayout.titleBlock = TextBlock.measure(measurer, baseFont, lines);
                double metadataHeight = 0.0;
                for (KanbanMetadata metadata : task.metadata()) {
                    String display = metadata.key() + ": " + metadata.value();
                    List<String> metaLines = LabelNormalizer.normalize(display, task.line(), task.column(),
                            warnings, measurer, metaFont, CARD_WRAP, true);
                    TextBlock block = TextBlock.measure(measurer, metaFont, metaLines);
                    taskLayout.metadataBlocks.add(block);
                    metadataHeight += block.height();
                }
                if (!taskLayout.metadataBlocks.isEmpty()) {
                    metadataHeight += META_GAP + META_GAP * (taskLayout.metadataBlocks.size() - 1);
                }
                taskLayout.height = 2.0 * CARD_PAD + taskLayout.titleBlock.height() + metadataHeight;
                taskLayout.offsetY = cursor;
                cursor += taskLayout.height;
                if (i + 1 < column.tasks().size()) {
                    cursor += CARD_GAP;
                }
                layout.tasks.add(taskLayout);
            }
            layout.naturalHeight = layout.tasksTop + cursor + COLUMN_PAD;
            return layout;
        }

        private void renderColumn(List<SceneNode> scene, ColumnLayout column, double x, double height) {
            List<SceneNode> columnNodes = new ArrayList<>();
            columnNodes.add(RectNode.rounded(x, 0.0, COLUMN_WIDTH, height, COLUMN_RADIUS,
                    clusterFill, clusterStroke));
            columnNodes.add(TextNode.fromBlock(x + COLUMN_PAD, COLUMN_PAD, Anchor.START,
                    column.titleBlock, headerFont, fontFamily, clusterText));
            Path separator = Path.builder()
                    .moveTo(x + COLUMN_PAD, column.separatorY)
                    .lineTo(x + COLUMN_WIDTH - COLUMN_PAD, column.separatorY)
                    .build();
            columnNodes.add(new PathNode(separator, null, separatorStroke));
            scene.add(Group.identified(columnNodes));
            for (TaskLayout task : column.tasks) {
                ctx.checkDeadline();
                double cardX = x + COLUMN_PAD;
                double cardY = column.tasksTop + task.offsetY;
                List<SceneNode> cardNodes = new ArrayList<>();
                cardNodes.add(RectNode.rounded(cardX, cardY, CARD_WIDTH, task.height, CARD_RADIUS,
                        nodeFill, nodeStroke));
                double textX = cardX + CARD_PAD;
                double textY = cardY + CARD_PAD;
                cardNodes.add(TextNode.fromBlock(textX, textY, Anchor.START, task.titleBlock, baseFont,
                        fontFamily, nodeText));
                textY += task.titleBlock.height();
                for (TextBlock block : task.metadataBlocks) {
                    textY += META_GAP;
                    cardNodes.add(TextNode.fromBlock(textX, textY, Anchor.START, block, metaFont,
                            fontFamily, metaText));
                    textY += block.height();
                }
                scene.add(Group.identified(cardNodes));
            }
        }
    }
}
