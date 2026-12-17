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
package io.github.naofum.mermaid4j.internal.gantt;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Pt;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.Group;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gantt 図のレイアウトとシーン構築。
 */
public final class GanttLayout {

    private static final double LEFT_PAD_X = 12.0;
    private static final double MIN_LEFT_WIDTH = 120.0;
    private static final double AXIS_BOTTOM_PAD = 12.0;
    private static final double PLOT_PAD_X = 24.0;
    private static final double PIXELS_PER_DAY = 34.0;
    private static final double MIN_PLOT_WIDTH = 360.0;
    private static final double MAX_PLOT_WIDTH = 1400.0;
    private static final double TASK_ROW_MIN = 30.0;
    private static final double SECTION_ROW_MIN = 24.0;
    private static final double TASK_BAR_HEIGHT = 16.0;
    private static final double MILESTONE_RADIUS = 7.5;

    private static final long[] TICK_STEPS = {
            1L, 10L, 100L, 1_000L, 5_000L, 15_000L, 30_000L,
            60_000L, 300_000L, 900_000L, 1_800_000L, 3_600_000L, 7_200_000L, 10_800_000L,
            21_600_000L, 43_200_000L, WorkingCalendar.DAY_MS, 2L * WorkingCalendar.DAY_MS,
            3L * WorkingCalendar.DAY_MS, 5L * WorkingCalendar.DAY_MS, 7L * WorkingCalendar.DAY_MS,
            10L * WorkingCalendar.DAY_MS, 14L * WorkingCalendar.DAY_MS, 21L * WorkingCalendar.DAY_MS,
            28L * WorkingCalendar.DAY_MS, 30L * WorkingCalendar.DAY_MS, 60L * WorkingCalendar.DAY_MS,
            90L * WorkingCalendar.DAY_MS, 180L * WorkingCalendar.DAY_MS, 365L * WorkingCalendar.DAY_MS,
            730L * WorkingCalendar.DAY_MS, 1_095L * WorkingCalendar.DAY_MS, 1_825L * WorkingCalendar.DAY_MS,
            3_650L * WorkingCalendar.DAY_MS, 7_300L * WorkingCalendar.DAY_MS, 18_250L * WorkingCalendar.DAY_MS,
            36_500L * WorkingCalendar.DAY_MS
    };

    private GanttLayout() {
    }

    /**
     * Gantt 図をレイアウトする。
     */
    public static DiagramLayout layout(GanttModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class SectionLayout {
        GanttSection section;
        TextBlock nameBlock;
        double headerHeight;
        double headerY;
        final List<Integer> taskIndices = new ArrayList<>();
    }

    private static final class TaskLayout {
        GanttTask task;
        TextBlock titleBlock;
        double rowHeight;
        double rowY;
        double centerY;
    }

    private record Tick(long axisMillis, double x, String label, TextBlock block, double labelLeft) {
    }

    private static final class TaskGeometry {
        boolean milestone;
        double startX;
        double endX;
        double centerY;
        double barTop;
        double barHeight;
    }

    private static final class Impl {
        private final GanttModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final WorkingCalendar calendar;
        private final FontSpec taskFont;
        private final FontSpec sectionFont;
        private final FontSpec axisFont;

        private final List<SectionLayout> sections = new ArrayList<>();
        private final List<TaskLayout> tasks = new ArrayList<>();
        private final Map<String, Integer> taskIndexById = new LinkedHashMap<>();

        private double leftWidth;
        private double plotWidth;
        private double totalWidth;
        private double axisHeight;
        private double totalHeight;
        private long axisStart;
        private long axisEnd;
        private double contentLeft;
        private double contentRight;

        Impl(GanttModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.calendar = model.calendar();
            this.taskFont = ctx.baseFont();
            this.sectionFont = new FontSpec(config.fontSize(), true, false);
            this.axisFont = new FontSpec(Math.max(10.0, config.fontSize() - 2.0), false, false);
        }

        DiagramLayout run() {
            measure();
            layoutRows();
            computeTimeRange();
            List<Tick> ticks = buildTicks();
            return render(ticks);
        }

        private void measure() {
            double maxLabelWidth = 0.0;
            for (GanttSection section : model.sections()) {
                ctx.checkDeadline();
                SectionLayout sl = new SectionLayout();
                sl.section = section;
                if (!section.name().isEmpty()) {
                    List<String> lines = LabelNormalizer.normalize(section.name(), section.line(),
                            section.column(), warnings, measurer, sectionFont, 0);
                    sl.nameBlock = TextBlock.measure(measurer, sectionFont, lines);
                    sl.headerHeight = Math.max(SECTION_ROW_MIN, sl.nameBlock.height() + 8.0);
                    maxLabelWidth = Math.max(maxLabelWidth, sl.nameBlock.width());
                }
                sections.add(sl);
            }
            for (GanttTask task : model.tasks()) {
                ctx.checkDeadline();
                TaskLayout tl = new TaskLayout();
                tl.task = task;
                List<String> lines = LabelNormalizer.normalize(task.title(), task.line(), task.column(),
                        warnings, measurer, taskFont, 0);
                tl.titleBlock = TextBlock.measure(measurer, taskFont, lines);
                tl.rowHeight = Math.max(TASK_ROW_MIN, tl.titleBlock.height() + 12.0);
                maxLabelWidth = Math.max(maxLabelWidth, tl.titleBlock.width());
                tasks.add(tl);
                if (task.id() != null) {
                    taskIndexById.put(task.id(), task.index());
                }
                if (task.sectionIndex() < 0 || task.sectionIndex() >= sections.size()) {
                    throw new IllegalStateException("Unknown gantt section index: " + task.sectionIndex());
                }
                sections.get(task.sectionIndex()).taskIndices.add(task.index());
            }
            leftWidth = Math.ceil(Math.max(MIN_LEFT_WIDTH, maxLabelWidth + 2 * LEFT_PAD_X));
            TextBlock axisSample = TextBlock.measure(measurer, axisFont, List.of("Mg"));
            axisHeight = Math.ceil(axisSample.height() + AXIS_BOTTOM_PAD);
        }

        private void layoutRows() {
            double y = axisHeight;
            for (SectionLayout sl : sections) {
                if (sl.headerHeight > 0) {
                    sl.headerY = y;
                    y += sl.headerHeight;
                }
                for (int taskIndex : sl.taskIndices) {
                    TaskLayout tl = tasks.get(taskIndex);
                    tl.rowY = y;
                    tl.centerY = y + tl.rowHeight / 2.0;
                    y += tl.rowHeight;
                }
            }
            totalHeight = y;
        }

        private void computeTimeRange() {
            long start = Long.MAX_VALUE;
            long end = Long.MIN_VALUE;
            for (GanttTask task : model.tasks()) {
                long s = calendar.axisMillis(task.start());
                long e = calendar.axisMillis(task.end());
                start = Math.min(start, s);
                end = Math.max(end, e);
            }
            if (start == Long.MAX_VALUE) {
                throw new MermaidRenderException("Gantt chart has no tasks");
            }
            if (end <= start) {
                end = start + WorkingCalendar.DAY_MS;
            }
            long span = end - start;
            if (span > Limits.MAX_GANTT_SPAN_DAYS * WorkingCalendar.DAY_MS) {
                throw new MermaidRenderException("Gantt chart date span exceeds maximum of "
                        + Limits.MAX_GANTT_SPAN_DAYS + " days");
            }
            axisStart = start;
            axisEnd = end;
            double spanDays = span / (double) WorkingCalendar.DAY_MS;
            plotWidth = spanDays * PIXELS_PER_DAY;
            if (plotWidth < MIN_PLOT_WIDTH) {
                plotWidth = MIN_PLOT_WIDTH;
            }
            if (plotWidth > MAX_PLOT_WIDTH) {
                plotWidth = MAX_PLOT_WIDTH;
            }
            totalWidth = leftWidth + plotWidth;
            contentLeft = leftWidth + PLOT_PAD_X;
            contentRight = totalWidth - PLOT_PAD_X;
        }

        private List<Tick> buildTicks() {
            LocalDateTime startDateTime = calendar.fromAxisMillis(axisStart);
            String sampleLabel = model.axisFormat().format(startDateTime);
            TextBlock sampleBlock = TextBlock.measure(measurer, axisFont, List.of(sampleLabel));
            double spacing = Math.max(78.0, sampleBlock.width() + 22.0);
            double contentWidth = contentRight - contentLeft;
            int intervals = (int) Math.floor(contentWidth / spacing);
            intervals = Math.max(1, Math.min(11, intervals));
            long span = axisEnd - axisStart;
            long desired = Math.max(1L, span / intervals);
            long step = niceStep(desired);
            List<Tick> ticks = new ArrayList<>();
            long t = axisStart;
            for (int guard = 0; guard < 40 && t <= axisEnd; guard++) {
                LocalDateTime dt = calendar.fromAxisMillis(t);
                String label = model.axisFormat().format(dt);
                TextBlock block = TextBlock.measure(measurer, axisFont, List.of(label));
                double x = xForAxis(t);
                double labelLeft = Math.max(leftWidth + 4.0,
                        Math.min(totalWidth - block.width() - 4.0, x - block.width() / 2.0));
                ticks.add(new Tick(t, x, label, block, labelLeft));
                if (t > axisEnd - step) {
                    break;
                }
                t += step;
            }
            return ticks;
        }

        private static long niceStep(long desired) {
            for (long step : TICK_STEPS) {
                if (step >= desired) {
                    return step;
                }
            }
            return desired;
        }

        private double xForAxis(long axis) {
            return contentLeft + (axis - axisStart) / (double) (axisEnd - axisStart)
                    * (contentRight - contentLeft);
        }

        private DiagramLayout render(List<Tick> ticks) {
            List<SceneNode> scene = new ArrayList<>();

            // 行背景（セクション帯とタスク行の交互塗り）
            for (SectionLayout sl : sections) {
                if (sl.headerHeight > 0) {
                    scene.add(RectNode.plain(0, sl.headerY, totalWidth, sl.headerHeight,
                            Fill.of(palette.clusterFill()), null));
                }
                for (int taskIndex : sl.taskIndices) {
                    TaskLayout tl = tasks.get(taskIndex);
                    if ((taskIndex & 1) == 1) {
                        scene.add(RectNode.plain(0, tl.rowY, totalWidth, tl.rowHeight,
                                Fill.of(palette.actorFill(), 0.35), null));
                    }
                }
            }

            // 目盛りの縦線
            Stroke gridStroke = new Stroke(palette.blockStroke(), 0.25, 1.0, List.of(),
                    LineCap.BUTT, LineJoin.MITER);
            for (Tick tick : ticks) {
                scene.add(line(tick.x, axisHeight, tick.x, totalHeight, gridStroke));
            }

            // 軸線・列区切り・セクション区切り
            Stroke axisStroke = new Stroke(palette.blockStroke(), 1.0, 1.0, List.of(),
                    LineCap.BUTT, LineJoin.MITER);
            scene.add(line(0, axisHeight, totalWidth, axisHeight, axisStroke));
            scene.add(line(leftWidth, 0, leftWidth, totalHeight,
                    new Stroke(palette.blockStroke(), 0.6, 1.0, List.of(), LineCap.BUTT, LineJoin.MITER)));
            for (SectionLayout sl : sections) {
                if (sl.headerHeight > 0) {
                    scene.add(line(0, sl.headerY + sl.headerHeight, totalWidth,
                            sl.headerY + sl.headerHeight,
                            new Stroke(palette.blockStroke(), 0.5, 1.0, List.of(),
                                    LineCap.BUTT, LineJoin.MITER)));
                }
            }

            // タスクバー・マイルストーン
            List<TaskGeometry> geometries = new ArrayList<>(tasks.size());
            List<SceneNode> barGroups = new ArrayList<>(tasks.size());
            for (TaskLayout tl : tasks) {
                ctx.checkDeadline();
                RenderedTask rendered = renderTaskBar(tl);
                geometries.add(rendered.geometry());
                barGroups.add(rendered.node());
            }
            scene.addAll(barGroups);

            // 依存矢印
            for (TaskLayout tl : tasks) {
                for (String depId : tl.task.dependsOn()) {
                    Integer fromIndex = taskIndexById.get(depId);
                    if (fromIndex == null) {
                        continue;
                    }
                    scene.add(renderDependency(geometries.get(fromIndex), geometries.get(tl.task.index())));
                }
            }

            // セクション名・タスク名
            for (SectionLayout sl : sections) {
                if (sl.headerHeight > 0) {
                    double top = sl.headerY + (sl.headerHeight - sl.nameBlock.height()) / 2.0;
                    scene.add(TextNode.fromBlock(LEFT_PAD_X, top, Anchor.START, sl.nameBlock, sectionFont,
                            fontFamily, Fill.of(palette.clusterText())));
                }
            }
            for (TaskLayout tl : tasks) {
                double top = tl.rowY + (tl.rowHeight - tl.titleBlock.height()) / 2.0;
                scene.add(TextNode.fromBlock(LEFT_PAD_X, top, Anchor.START, tl.titleBlock, taskFont,
                        fontFamily, Fill.of(palette.text())));
            }

            // 目盛りと軸ラベル
            Stroke tickStroke = new Stroke(palette.blockStroke(), 0.8, 1.0, List.of(),
                    LineCap.BUTT, LineJoin.MITER);
            for (Tick tick : ticks) {
                scene.add(line(tick.x, axisHeight - 5.0, tick.x, axisHeight, tickStroke));
                double top = (axisHeight - tick.block.height()) / 2.0;
                scene.add(TextNode.fromBlock(tick.labelLeft, top, Anchor.START, tick.block, axisFont,
                        fontFamily, Fill.of(palette.text())));
            }
            return SceneOps.normalize(scene);
        }

        private record RenderedTask(TaskGeometry geometry, SceneNode node) {
        }

        private RenderedTask renderTaskBar(TaskLayout tl) {
            GanttTask task = tl.task;
            TaskGeometry g = new TaskGeometry();
            SceneNode node;
            g.milestone = task.milestone();
            g.centerY = tl.centerY;
            g.barHeight = TASK_BAR_HEIGHT;
            g.barTop = tl.centerY - TASK_BAR_HEIGHT / 2.0;
            long startAxis = calendar.axisMillis(task.start());
            long endAxis = calendar.axisMillis(task.end());
            double x1 = xForAxis(startAxis);
            double x2 = xForAxis(endAxis);
            Rgba fillColor;
            Rgba strokeColor;
            double strokeWidth = 1.2;
            if (task.done()) {
                fillColor = palette.ganttDoneFill();
                strokeColor = palette.ganttDoneStroke();
            } else if (task.active()) {
                fillColor = palette.ganttActiveFill();
                strokeColor = palette.ganttActiveStroke();
            } else {
                fillColor = palette.nodeFill();
                strokeColor = palette.nodeStroke();
            }
            if (task.critical()) {
                if (!task.done() && !task.active()) {
                    fillColor = palette.ganttCritFill();
                }
                strokeColor = palette.ganttCritStroke();
                strokeWidth = 2.0;
            }
            if (task.milestone()) {
                g.startX = x1;
                g.endX = x1;
                if (task.done()) {
                    fillColor = palette.ganttDoneFill();
                    strokeColor = palette.ganttDoneStroke();
                } else if (task.active()) {
                    fillColor = palette.ganttActiveFill();
                    strokeColor = palette.ganttActiveStroke();
                } else if (task.critical()) {
                    fillColor = palette.ganttCritFill();
                    strokeColor = palette.ganttCritStroke();
                } else {
                    fillColor = palette.line();
                    strokeColor = palette.line();
                }
                Path.Builder b = Path.builder();
                b.moveTo(x1, tl.centerY - MILESTONE_RADIUS);
                b.lineTo(x1 + MILESTONE_RADIUS, tl.centerY);
                b.lineTo(x1, tl.centerY + MILESTONE_RADIUS);
                b.lineTo(x1 - MILESTONE_RADIUS, tl.centerY);
                b.close();
                Stroke stroke = new Stroke(strokeColor, 1.0, 1.4, List.of(),
                        LineCap.ROUND, LineJoin.ROUND);
                List<SceneNode> items = new ArrayList<>();
                items.add(new PathNode(b.build(), Fill.of(fillColor), stroke));
                node = Group.identified(items);
            } else {
                double width = Math.max(2.0, x2 - x1);
                g.startX = x1;
                g.endX = x1 + width;
                Stroke stroke = new Stroke(strokeColor, 1.0, strokeWidth, List.of(),
                        LineCap.ROUND, LineJoin.ROUND);
                List<SceneNode> items = new ArrayList<>();
                items.add(RectNode.rounded(x1, g.barTop, width, TASK_BAR_HEIGHT, 3.0,
                        Fill.of(fillColor), stroke));
                node = Group.identified(items);
            }
            return new RenderedTask(g, node);
        }

        private SceneNode renderDependency(TaskGeometry from, TaskGeometry to) {
            double startX = from.milestone ? from.startX + MILESTONE_RADIUS : from.endX;
            double startY = from.centerY;
            double targetX = to.milestone ? to.startX - MILESTONE_RADIUS : to.startX;
            double targetY = to.centerY;
            double dx = targetX - startX;
            List<Pt> pts = new ArrayList<>();
            pts.add(new Pt(startX, startY));
            double channelX = startX + 8.0;
            double tipX;
            double tipY;
            double dirX;
            if (dx >= 8.0) {
                pts.add(new Pt(channelX, startY));
                pts.add(new Pt(channelX, targetY));
                pts.add(new Pt(targetX, targetY));
                tipX = targetX;
                tipY = targetY;
                dirX = 1.0;
            } else {
                double topY = targetY - (to.milestone ? MILESTONE_RADIUS : TASK_BAR_HEIGHT / 2.0);
                pts.add(new Pt(channelX, startY));
                pts.add(new Pt(channelX, topY));
                pts.add(new Pt(targetX, topY));
                tipX = targetX;
                tipY = topY;
                dirX = -1.0;
            }
            Path.Builder pb = Path.builder();
            pb.moveTo(pts.get(0).x(), pts.get(0).y());
            for (int i = 1; i < pts.size(); i++) {
                Pt p = pts.get(i);
                pb.lineTo(p.x(), p.y());
            }
            Stroke stroke = new Stroke(palette.line(), 1.0, 1.2, List.of(),
                    LineCap.ROUND, LineJoin.ROUND);
            Path.Builder head = Path.builder();
            double baseX = tipX - dirX * 7.0;
            double wing = 3.5;
            head.moveTo(baseX, tipY - wing);
            head.lineTo(tipX, tipY);
            head.lineTo(baseX, tipY + wing);
            List<SceneNode> items = new ArrayList<>();
            items.add(new PathNode(pb.build(), null, stroke));
            items.add(new PathNode(head.build(), null, stroke));
            return Group.identified(items);
        }

        private PathNode line(double x1, double y1, double x2, double y2, Stroke stroke) {
            Path path = Path.builder().moveTo(x1, y1).lineTo(x2, y2).build();
            return new PathNode(path, null, stroke);
        }
    }
}
