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
package io.github.naofum.mermaid4j;

import io.github.naofum.mermaid4j.Look;
import io.github.naofum.mermaid4j.internal.ascii.FlowchartAsciiLayout;
import io.github.naofum.mermaid4j.internal.ascii.SequenceAsciiLayout;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.ApiOptions;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.handdrawn.HandDrawnScene;
import io.github.naofum.mermaid4j.internal.architecture.ArchitectureLayout;
import io.github.naofum.mermaid4j.internal.architecture.ArchitectureModel;
import io.github.naofum.mermaid4j.internal.architecture.ArchitectureParser;
import io.github.naofum.mermaid4j.internal.block.BlockLayout;
import io.github.naofum.mermaid4j.internal.block.BlockModel;
import io.github.naofum.mermaid4j.internal.block.BlockParser;
import io.github.naofum.mermaid4j.internal.c4.C4Layout;
import io.github.naofum.mermaid4j.internal.c4.C4Model;
import io.github.naofum.mermaid4j.internal.c4.C4Parser;
import io.github.naofum.mermaid4j.internal.classdiagram.ClassLayout;
import io.github.naofum.mermaid4j.internal.classdiagram.ClassModel;
import io.github.naofum.mermaid4j.internal.classdiagram.ClassParser;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.er.ErLayout;
import io.github.naofum.mermaid4j.internal.er.ErModel;
import io.github.naofum.mermaid4j.internal.er.ErParser;
import io.github.naofum.mermaid4j.internal.flowchart.FlowchartLayout;
import io.github.naofum.mermaid4j.internal.flowchart.FlowchartModel;
import io.github.naofum.mermaid4j.internal.flowchart.FlowchartParser;
import io.github.naofum.mermaid4j.internal.gantt.GanttLayout;
import io.github.naofum.mermaid4j.internal.gantt.GanttModel;
import io.github.naofum.mermaid4j.internal.gantt.GanttParser;
import io.github.naofum.mermaid4j.internal.gitgraph.GitGraphLayout;
import io.github.naofum.mermaid4j.internal.gitgraph.GitGraphModel;
import io.github.naofum.mermaid4j.internal.gitgraph.GitGraphParser;
import io.github.naofum.mermaid4j.internal.journey.JourneyLayout;
import io.github.naofum.mermaid4j.internal.journey.JourneyModel;
import io.github.naofum.mermaid4j.internal.journey.JourneyParser;
import io.github.naofum.mermaid4j.internal.kanban.KanbanLayout;
import io.github.naofum.mermaid4j.internal.kanban.KanbanModel;
import io.github.naofum.mermaid4j.internal.kanban.KanbanParser;
import io.github.naofum.mermaid4j.internal.mindmap.MindmapLayout;
import io.github.naofum.mermaid4j.internal.mindmap.MindmapModel;
import io.github.naofum.mermaid4j.internal.mindmap.MindmapParser;
import io.github.naofum.mermaid4j.internal.packet.PacketLayout;
import io.github.naofum.mermaid4j.internal.packet.PacketModel;
import io.github.naofum.mermaid4j.internal.packet.PacketParser;
import io.github.naofum.mermaid4j.internal.pie.PieLayout;
import io.github.naofum.mermaid4j.internal.pie.PieModel;
import io.github.naofum.mermaid4j.internal.pie.PieParser;
import io.github.naofum.mermaid4j.internal.preprocess.DiagramDetector;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourcePreprocessor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.Scene;
import io.github.naofum.mermaid4j.internal.scene.SceneComposer;
import io.github.naofum.mermaid4j.internal.sequence.SequenceLayout;
import io.github.naofum.mermaid4j.internal.sequence.SequenceModel;
import io.github.naofum.mermaid4j.internal.sequence.SequenceParser;
import io.github.naofum.mermaid4j.internal.state.StateLayout;
import io.github.naofum.mermaid4j.internal.state.StateModel;
import io.github.naofum.mermaid4j.internal.state.StateParser;
import io.github.naofum.mermaid4j.internal.svg.SvgWriter;
import io.github.naofum.mermaid4j.internal.quadrant.QuadrantLayout;
import io.github.naofum.mermaid4j.internal.quadrant.QuadrantModel;
import io.github.naofum.mermaid4j.internal.quadrant.QuadrantParser;
import io.github.naofum.mermaid4j.internal.radar.RadarLayout;
import io.github.naofum.mermaid4j.internal.radar.RadarModel;
import io.github.naofum.mermaid4j.internal.radar.RadarParser;
import io.github.naofum.mermaid4j.internal.requirement.RequirementLayout;
import io.github.naofum.mermaid4j.internal.requirement.RequirementModel;
import io.github.naofum.mermaid4j.internal.requirement.RequirementParser;
import io.github.naofum.mermaid4j.internal.sankey.SankeyLayout;
import io.github.naofum.mermaid4j.internal.sankey.SankeyModel;
import io.github.naofum.mermaid4j.internal.sankey.SankeyParser;
import io.github.naofum.mermaid4j.internal.xychart.XychartLayout;
import io.github.naofum.mermaid4j.internal.xychart.XychartModel;
import io.github.naofum.mermaid4j.internal.xychart.XychartParser;
import io.github.naofum.mermaid4j.internal.text.AwtTextMeasurer;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;
import io.github.naofum.mermaid4j.internal.timeline.TimelineLayout;
import io.github.naofum.mermaid4j.internal.timeline.TimelineModel;
import io.github.naofum.mermaid4j.internal.timeline.TimelineParser;
import io.github.naofum.mermaid4j.internal.treemap.TreemapLayout;
import io.github.naofum.mermaid4j.internal.treemap.TreemapModel;
import io.github.naofum.mermaid4j.internal.treemap.TreemapParser;

import java.util.ArrayList;
import java.util.List;

/**
 * 公開ファサードから内部パイプラインへの橋渡し。
 */
final class MermaidPipeline {

    private MermaidPipeline() {
    }

    static MermaidDiagram render(MermaidRenderer renderer, String source) {
        return render(renderer, source, null);
    }

    /**
     * テスト用にテキスト計測器を差し替えられる描画。
     *
     * @param renderer         レンダラー
     * @param source           ソース
     * @param measurerOverride 計測器（null なら AWT 実装）
     * @return 描画結果
     */
    static MermaidDiagram render(MermaidRenderer renderer, String source, TextMeasurer measurerOverride) {
        long start = System.nanoTime();
        long deadline = deadline(start, renderer.timeout());
        try {
            PreprocessedSource pre = SourcePreprocessor.process(source);
            List<RenderWarning> warnings = new ArrayList<>(pre.warnings());
            ApiOptions api = new ApiOptions(renderer.apiTheme(), renderer.apiFontFamily(), renderer.apiFontSize(),
                    renderer.apiWrappingWidth(), renderer.apiLook(), renderer.apiBackgroundColor(), renderer.idPrefix(),
                    renderer.timeout());
            RenderConfig config = RenderConfig.resolve(pre, api, warnings);
            TextMeasurer measurer = measurerOverride != null ? measurerOverride : new AwtTextMeasurer(config.fontFamily());
            if (measurerOverride == null && measurer instanceof AwtTextMeasurer awt && awt.fallback()) {
                warnings.add(new RenderWarning(WarningCodes.FONT_FALLBACK, 0, 0,
                        "No requested font family is available; using SansSerif for measurement and PNG: "
                                + awt.requestedFamilyList()));
            }
            RenderContext ctx = new RenderContext(config, measurer, warnings, deadline, renderer.iconPacks());
            DiagramType type = DiagramDetector.detect(pre);
            DiagramLayout layout;
            String title;
            String accTitle = null;
            String accDescr = null;
            switch (type) {
                case FLOWCHART -> {
                    FlowchartModel model = FlowchartParser.parse(pre, ctx);
                    layout = FlowchartLayout.layout(model, ctx);
                    title = pre.title();
                    accTitle = model.accTitle();
                    accDescr = model.accDescr();
                }
                case SEQUENCE -> {
                    SequenceModel model = SequenceParser.parse(pre, ctx);
                    layout = SequenceLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case PIE -> {
                    PieModel model = PieParser.parse(pre, ctx);
                    layout = PieLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case CLASS -> {
                    ClassModel model = ClassParser.parse(pre, ctx);
                    layout = ClassLayout.layout(model, ctx);
                    title = pre.title();
                }
                case STATE -> {
                    StateModel model = StateParser.parse(pre, ctx);
                    layout = StateLayout.layout(model, ctx);
                    title = pre.title();
                }
                case ER -> {
                    ErModel model = ErParser.parse(pre, ctx);
                    layout = ErLayout.layout(model, ctx);
                    title = pre.title();
                }
                case GANTT -> {
                    GanttModel model = GanttParser.parse(pre, ctx);
                    layout = GanttLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case MINDMAP -> {
                    MindmapModel model = MindmapParser.parse(pre, ctx);
                    layout = MindmapLayout.layout(model, ctx);
                    title = pre.title();
                }
                case JOURNEY -> {
                    JourneyModel model = JourneyParser.parse(pre, ctx);
                    layout = JourneyLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case GITGRAPH -> {
                    GitGraphModel model = GitGraphParser.parse(pre, ctx);
                    layout = GitGraphLayout.layout(model, ctx);
                    title = pre.title();
                }
                case TIMELINE -> {
                    TimelineModel model = TimelineParser.parse(pre, ctx);
                    layout = TimelineLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case QUADRANTCHART -> {
                    QuadrantModel model = QuadrantParser.parse(pre, ctx);
                    layout = QuadrantLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case REQUIREMENT -> {
                    RequirementModel model = RequirementParser.parse(pre, ctx);
                    layout = RequirementLayout.layout(model, ctx);
                    title = pre.title();
                }
                case C4 -> {
                    C4Model model = C4Parser.parse(pre, ctx);
                    layout = C4Layout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case SANKEY -> {
                    SankeyModel model = SankeyParser.parse(pre, ctx);
                    layout = SankeyLayout.layout(model, ctx);
                    title = pre.title();
                }
                case XYCHART -> {
                    XychartModel model = XychartParser.parse(pre, ctx);
                    layout = XychartLayout.layout(model, ctx);
                    title = model.title() != null ? model.title().text() : pre.title();
                }
                case RADAR -> {
                    RadarModel model = RadarParser.parse(pre, ctx);
                    layout = RadarLayout.layout(model, ctx);
                    title = model.title() != null ? model.title().text() : pre.title();
                }
                case TREEMAP -> {
                    TreemapModel model = TreemapParser.parse(pre, ctx);
                    layout = TreemapLayout.layout(model, ctx);
                    title = pre.title();
                }
                case BLOCK -> {
                    BlockModel model = BlockParser.parse(pre, ctx);
                    layout = BlockLayout.layout(model, ctx);
                    title = pre.title();
                }
                case ARCHITECTURE -> {
                    ArchitectureModel model = ArchitectureParser.parse(pre, ctx);
                    layout = ArchitectureLayout.layout(model, ctx);
                    title = pre.title();
                }
                case PACKET -> {
                    PacketModel model = PacketParser.parse(pre, ctx);
                    layout = PacketLayout.layout(model, ctx);
                    title = model.title() != null ? model.title() : pre.title();
                }
                case KANBAN -> {
                    KanbanModel model = KanbanParser.parse(pre, ctx);
                    layout = KanbanLayout.layout(model, ctx);
                    title = pre.title();
                }
                default -> throw new UnsupportedDiagramException(type.name());
            }
            SceneComposer.Composed composed = SceneComposer.compose(layout, title, accTitle, accDescr, config,
                    ctx.palette(), measurer, warnings);
            ctx.checkDeadline();
            Scene scene = composed.scene();
            if (config.look() == Look.HAND_DRAWN) {
                if (supportsHandDrawn(type)) {
                    scene = HandDrawnScene.apply(scene);
                } else {
                    warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                            "look=handDrawn is not supported for diagram type " + type.name() + "; using classic"));
                }
            }
            String svg = SvgWriter.write(scene, composed.documentTitle(), composed.description(),
                    config.idPrefix());
            return new MermaidDiagram(svg, scene.width(), scene.height(), type,
                    List.copyOf(warnings), scene, measurer);
        } catch (InternalParseException e) {
            throw new MermaidParseException(e.line(), e.column(), e.getMessage());
        }
    }

    static AsciiDiagram renderAscii(MermaidRenderer renderer, String source, AsciiOptions options) {
        long start = System.nanoTime();
        long deadline = deadline(start, renderer.timeout());
        try {
            PreprocessedSource pre = SourcePreprocessor.process(source);
            List<RenderWarning> warnings = new ArrayList<>(pre.warnings());
            ApiOptions api = new ApiOptions(renderer.apiTheme(), renderer.apiFontFamily(), renderer.apiFontSize(),
                    renderer.apiWrappingWidth(), renderer.apiLook(), renderer.apiBackgroundColor(), renderer.idPrefix(),
                    renderer.timeout());
            RenderConfig config = RenderConfig.resolve(pre, api, warnings);
            RenderContext ctx = new RenderContext(config, null, warnings, deadline, renderer.iconPacks());
            DiagramType type = DiagramDetector.detect(pre);
            String text = switch (type) {
                case FLOWCHART -> {
                    FlowchartModel model = FlowchartParser.parse(pre, ctx);
                    yield FlowchartAsciiLayout.render(model, pre.title(), options.charset(), ctx);
                }
                case SEQUENCE -> {
                    SequenceModel model = SequenceParser.parse(pre, ctx);
                    String title = model.title() != null ? model.title() : pre.title();
                    yield SequenceAsciiLayout.render(model, title, options.charset(), ctx);
                }
                default -> throw new UnsupportedDiagramException(asciiKeyword(type),
                        "Unsupported diagram type for ASCII output: " + asciiKeyword(type));
            };
            ctx.checkDeadline();
            return new AsciiDiagram(text, type, List.copyOf(warnings));
        } catch (InternalParseException e) {
            throw new MermaidParseException(e.line(), e.column(), e.getMessage());
        }
    }

    private static String asciiKeyword(DiagramType type) {
        return switch (type) {
            case FLOWCHART -> "flowchart";
            case SEQUENCE -> "sequenceDiagram";
            case PIE -> "pie";
            case CLASS -> "classDiagram";
            case STATE -> "stateDiagram";
            case ER -> "erDiagram";
            case GANTT -> "gantt";
            case MINDMAP -> "mindmap";
            case JOURNEY -> "journey";
            case GITGRAPH -> "gitGraph";
            case TIMELINE -> "timeline";
            case QUADRANTCHART -> "quadrantChart";
            case REQUIREMENT -> "requirementDiagram";
            case C4 -> "C4";
            case SANKEY -> "sankey-beta";
            case XYCHART -> "xychart-beta";
            case RADAR -> "radar-beta";
            case TREEMAP -> "treemap-beta";
            case BLOCK -> "block-beta";
            case ARCHITECTURE -> "architecture-beta";
            case PACKET -> "packet-beta";
            case KANBAN -> "kanban-beta";
        };
    }

    private static boolean supportsHandDrawn(DiagramType type) {
        return switch (type) {
            case FLOWCHART, SEQUENCE, CLASS, STATE, ER -> true;
            default -> false;
        };
    }

    private static long deadline(long startNanos, java.time.Duration timeout) {
        try {
            long delta = timeout.toNanos();
            if (delta > 0 && delta <= Long.MAX_VALUE - startNanos) {
                return startNanos + delta;
            }
        } catch (ArithmeticException ignored) {
            return Long.MAX_VALUE;
        }
        return Long.MAX_VALUE;
    }
}
