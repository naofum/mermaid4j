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
package io.github.naofum.mermaid4j.internal.gitgraph;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.DiagramLayout;
import io.github.naofum.mermaid4j.internal.scene.EllipseNode;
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

import java.util.ArrayList;
import java.util.List;

/**
 * GitGraph のレイアウトとシーン構築。
 */
public final class GitGraphLayout {

    private static final double R = 8.0;
    private static final double MERGE_R = 9.0;
    private static final double DIAMOND_R = 9.0;
    private static final double HIGHLIGHT_W = 24.0;
    private static final double HIGHLIGHT_H = 16.0;
    private static final double SHAPE_EXTENT_X = 12.0;
    private static final double SHAPE_EXTENT_Y = 10.0;
    private static final double MIN_STEP_H = 72.0;
    private static final double MIN_LANE_H = 64.0;
    private static final double MIN_STEP_V = 56.0;
    private static final double LABEL_GAP = 6.0;
    private static final double EDGE_GAP = 16.0;
    private static final double BRANCH_LABEL_WRAP = 140.0;
    private static final double COMMIT_LABEL_WRAP = 160.0;
    private static final Rgba DARK_TEXT = Rgba.fromHex("#1a1a1a");
    private static final Rgba LIGHT_TEXT = Rgba.fromHex("#ffffff");

    private GitGraphLayout() {
    }

    /**
     * GitGraph をレイアウトする。
     */
    public static DiagramLayout layout(GitGraphModel model, RenderContext ctx) {
        return new Impl(model, ctx).run();
    }

    private static final class BranchLayout {
        GitBranch branch;
        Rgba color;
        Rgba dark;
        Rgba text;
        TextBlock block;
        double pillW;
        double pillH;
        double cx;
        double cy;
    }

    private static final class CommitLayout {
        GitCommit commit;
        BranchLayout branch;
        TextBlock idBlock;
        TextBlock tagBlock;
        double idBoxW;
        double idBoxH;
        double tagBoxW;
        double tagBoxH;
        double cx;
        double cy;
        double idBoxX;
        double idBoxY;
        double tagBoxX;
        double tagBoxY;
    }

    private static final class Impl {
        private final GitGraphModel model;
        private final RenderContext ctx;
        private final RenderConfig config;
        private final ThemePalette palette;
        private final TextMeasurer measurer;
        private final List<RenderWarning> warnings;
        private final String fontFamily;
        private final FontSpec branchFont;
        private final FontSpec commitLabelFont;
        private final FontSpec tagFont;
        private final BranchLayout[] branches;
        private final CommitLayout[] commits;

        Impl(GitGraphModel model, RenderContext ctx) {
            this.model = model;
            this.ctx = ctx;
            this.config = ctx.config();
            this.palette = ctx.palette();
            this.measurer = ctx.measurer();
            this.warnings = ctx.warnings();
            this.fontFamily = config.fontFamily();
            this.branchFont = new FontSpec(Math.min(96.0, config.fontSize()), true, false);
            this.commitLabelFont = new FontSpec(Math.max(10.0, config.fontSize() - 3.0), false, false);
            this.tagFont = new FontSpec(Math.max(10.0, config.fontSize() - 3.0), false, false);
            this.branches = new BranchLayout[model.branches().size()];
            this.commits = new CommitLayout[model.commits().size()];
        }

        DiagramLayout run() {
            prepare();
            List<SceneNode> scene = new ArrayList<>();
            List<SceneNode> edges = new ArrayList<>();
            for (CommitLayout cl : commits) {
                ctx.checkDeadline();
                for (int parentIdx : cl.commit.parents()) {
                    CommitLayout parent = commits[parentIdx];
                    Path path = connect(parent, cl);
                    Stroke stroke = new Stroke(cl.branch.color, 1.0, 3.0, List.of(), LineCap.ROUND, LineJoin.ROUND);
                    edges.add(new PathNode(path, null, stroke));
                }
            }
            for (CommitLayout cl : commits) {
                if (cl.commit.cherrySourceIndex() >= 0) {
                    CommitLayout source = commits[cl.commit.cherrySourceIndex()];
                    Path path = connect(source, cl);
                    Stroke stroke = new Stroke(source.branch.color, 1.0, 1.6, List.of(5.0, 4.0), LineCap.ROUND,
                            LineJoin.ROUND);
                    edges.add(new PathNode(path, null, stroke));
                }
            }
            if (!edges.isEmpty()) {
                scene.add(Group.of(edges));
            }
            for (CommitLayout cl : commits) {
                ctx.checkDeadline();
                scene.add(renderCommit(cl));
            }
            for (BranchLayout bl : branches) {
                ctx.checkDeadline();
                scene.add(renderBranchLabel(bl));
            }
            return SceneOps.normalize(scene);
        }

        private void prepare() {
            double maxIdBoxW = 0.0;
            double maxIdBoxH = 0.0;
            double maxTagBoxW = 0.0;
            double maxTagBoxH = 0.0;
            double maxPillW = 0.0;
            double maxPillH = 0.0;
            for (GitBranch branch : model.branches()) {
                BranchLayout bl = new BranchLayout();
                bl.branch = branch;
                bl.color = palette.pieColor(branch.index());
                bl.dark = darken(bl.color);
                bl.text = contrastText(bl.color);
                List<String> lines = LabelNormalizer.normalize(branch.name(), branch.line(), branch.column(),
                        warnings, measurer, branchFont, BRANCH_LABEL_WRAP, true);
                bl.block = TextBlock.measure(measurer, branchFont, lines);
                bl.pillW = bl.block.width() + 12.0;
                bl.pillH = bl.block.height() + 6.0;
                maxPillW = Math.max(maxPillW, bl.pillW);
                maxPillH = Math.max(maxPillH, bl.pillH);
                branches[branch.index()] = bl;
            }
            for (GitCommit commit : model.commits()) {
                ctx.checkDeadline();
                CommitLayout cl = new CommitLayout();
                cl.commit = commit;
                cl.branch = branches[commit.branchIndex()];
                List<String> idLines = LabelNormalizer.normalize(commit.id(), commit.line(), commit.column(),
                        warnings, measurer, commitLabelFont, COMMIT_LABEL_WRAP, true);
                cl.idBlock = TextBlock.measure(measurer, commitLabelFont, idLines);
                cl.idBoxW = cl.idBlock.width() + 8.0;
                cl.idBoxH = cl.idBlock.height() + 4.0;
                if (commit.tag() != null) {
                    List<String> tagLines = LabelNormalizer.normalize(commit.tag(), commit.line(), commit.column(),
                            warnings, measurer, tagFont, COMMIT_LABEL_WRAP, true);
                    cl.tagBlock = TextBlock.measure(measurer, tagFont, tagLines);
                    cl.tagBoxW = cl.tagBlock.width() + 8.0;
                    cl.tagBoxH = cl.tagBlock.height() + 4.0;
                }
                maxIdBoxW = Math.max(maxIdBoxW, cl.idBoxW);
                maxIdBoxH = Math.max(maxIdBoxH, cl.idBoxH);
                maxTagBoxW = Math.max(maxTagBoxW, cl.tagBoxW);
                maxTagBoxH = Math.max(maxTagBoxH, cl.tagBoxH);
                commits[commit.index()] = cl;
            }
            GitGraphOrientation orientation = model.orientation();
            double maxBoxW = Math.max(maxIdBoxW, maxTagBoxW);
            double stackAbove = maxIdBoxH / 2.0 + (maxTagBoxH > 0 ? maxTagBoxH + LABEL_GAP : 0.0);
            if (orientation.horizontal()) {
                double stepX = Math.max(MIN_STEP_H, Math.max(maxBoxW + 24.0, 2.0 * SHAPE_EXTENT_X + 24.0));
                double laneGapY = Math.max(MIN_LANE_H, Math.max(maxPillH + 16.0,
                        (SHAPE_EXTENT_Y + LABEL_GAP + maxTagBoxH)
                                + (SHAPE_EXTENT_Y + LABEL_GAP + maxIdBoxH) + EDGE_GAP));
                double pillRight = -maxBoxW / 2.0 - EDGE_GAP;
                for (CommitLayout cl : commits) {
                    cl.cx = cl.commit.index() * stepX;
                    cl.cy = cl.commit.branchIndex() * laneGapY;
                    positionDecorations(cl, orientation);
                }
                for (BranchLayout bl : branches) {
                    bl.cx = pillRight - bl.pillW / 2.0;
                    bl.cy = bl.branch.index() * laneGapY;
                }
            } else {
                double laneGapX = Math.max(MIN_STEP_H, Math.max(
                        Math.max(2.0 * SHAPE_EXTENT_X + 24.0 + maxBoxW, maxPillW + 24.0), 0.0));
                double stepY = Math.max(MIN_STEP_V, stackAbove + maxIdBoxH / 2.0 + 16.0);
                double startY;
                if (orientation == GitGraphOrientation.TB) {
                    startY = maxPillH + 16.0 + Math.max(SHAPE_EXTENT_Y, stackAbove);
                } else {
                    double bottomExtent = Math.max(SHAPE_EXTENT_Y, maxIdBoxH / 2.0);
                    startY = -(16.0 + bottomExtent);
                }
                for (CommitLayout cl : commits) {
                    cl.cx = cl.commit.branchIndex() * laneGapX;
                    double t = cl.commit.index() * stepY;
                    cl.cy = orientation == GitGraphOrientation.TB ? startY + t : startY - t;
                    positionDecorations(cl, orientation);
                }
                for (BranchLayout bl : branches) {
                    bl.cx = bl.branch.index() * laneGapX;
                    bl.cy = bl.pillH / 2.0;
                }
            }
        }

        private void positionDecorations(CommitLayout cl, GitGraphOrientation orientation) {
            if (orientation.horizontal()) {
                cl.idBoxX = cl.cx - cl.idBoxW / 2.0;
                cl.idBoxY = cl.cy + SHAPE_EXTENT_Y + LABEL_GAP;
                if (cl.tagBlock != null) {
                    cl.tagBoxX = cl.cx - cl.tagBoxW / 2.0;
                    cl.tagBoxY = cl.cy - SHAPE_EXTENT_Y - LABEL_GAP - cl.tagBoxH;
                }
            } else {
                cl.idBoxX = cl.cx + SHAPE_EXTENT_X + 8.0;
                cl.idBoxY = cl.cy - cl.idBoxH / 2.0;
                if (cl.tagBlock != null) {
                    cl.tagBoxX = cl.idBoxX;
                    cl.tagBoxY = cl.idBoxY - LABEL_GAP - cl.tagBoxH;
                }
            }
        }

        private Path connect(CommitLayout parent, CommitLayout child) {
            double px = parent.cx;
            double py = parent.cy;
            double cx = child.cx;
            double cy = child.cy;
            Path.Builder b = Path.builder().moveTo(px, py);
            if (parent.commit.branchIndex() == child.commit.branchIndex()) {
                b.lineTo(cx, cy);
            } else if (model.orientation().horizontal()) {
                double dx = cx - px;
                b.cubicTo(px + dx * 0.5, py, cx - dx * 0.5, cy, cx, cy);
            } else {
                double dy = cy - py;
                b.cubicTo(px, py + dy * 0.5, cx, cy - dy * 0.5, cx, cy);
            }
            return b.build();
        }

        private SceneNode renderCommit(CommitLayout cl) {
            List<SceneNode> items = new ArrayList<>();
            double cx = cl.cx;
            double cy = cl.cy;
            Fill fill = Fill.of(cl.branch.color);
            Stroke shapeStroke = new Stroke(cl.branch.dark, 1.0, 1.8, List.of(), LineCap.ROUND, LineJoin.ROUND);
            switch (cl.commit.type()) {
                case NORMAL, REVERSE -> {
                    items.add(new EllipseNode(cx, cy, R, R, fill, shapeStroke));
                    if (cl.commit.type() == GitCommitType.REVERSE) {
                        Stroke cross = new Stroke(cl.branch.text, 1.0, 1.8, List.of(), LineCap.ROUND,
                                LineJoin.ROUND);
                        double arm = 5.0;
                        Path p = Path.builder()
                                .moveTo(cx - arm, cy - arm).lineTo(cx + arm, cy + arm)
                                .moveTo(cx - arm, cy + arm).lineTo(cx + arm, cy - arm).build();
                        items.add(new PathNode(p, null, cross));
                    }
                }
                case HIGHLIGHT -> items.add(RectNode.rounded(cx - HIGHLIGHT_W / 2.0, cy - HIGHLIGHT_H / 2.0,
                        HIGHLIGHT_W, HIGHLIGHT_H, 3.0, fill, shapeStroke));
                case MERGE -> {
                    items.add(new EllipseNode(cx, cy, MERGE_R, MERGE_R, fill, shapeStroke));
                    Stroke inner = new Stroke(cl.branch.text, 1.0, 1.4, List.of(), LineCap.ROUND, LineJoin.ROUND);
                    items.add(new EllipseNode(cx, cy, 4.5, 4.5, null, inner));
                }
                case CHERRY_PICK -> {
                    Path.Builder b = Path.builder();
                    b.moveTo(cx, cy - DIAMOND_R);
                    b.lineTo(cx + DIAMOND_R, cy);
                    b.lineTo(cx, cy + DIAMOND_R);
                    b.lineTo(cx - DIAMOND_R, cy);
                    b.close();
                    items.add(new PathNode(b.build(), fill, shapeStroke));
                }
            }
            if (cl.tagBlock != null) {
                Fill tagFill = Fill.of(blendWithWhite(cl.branch.color, 0.78));
                Stroke tagStroke = new Stroke(cl.branch.dark, 1.0, 1.0, List.of(), LineCap.ROUND, LineJoin.ROUND);
                items.add(RectNode.rounded(cl.tagBoxX, cl.tagBoxY, cl.tagBoxW, cl.tagBoxH, 3.0, tagFill,
                        tagStroke));
                items.add(TextNode.fromBlock(cl.tagBoxX + cl.tagBoxW / 2.0,
                        cl.tagBoxY + (cl.tagBoxH - cl.tagBlock.height()) / 2.0, Anchor.MIDDLE, cl.tagBlock, tagFont,
                        fontFamily, Fill.of(DARK_TEXT)));
            }
            items.add(RectNode.rounded(cl.idBoxX, cl.idBoxY, cl.idBoxW, cl.idBoxH, 3.0,
                    Fill.of(palette.edgeLabelBackground()), null));
            items.add(TextNode.fromBlock(cl.idBoxX + cl.idBoxW / 2.0,
                    cl.idBoxY + (cl.idBoxH - cl.idBlock.height()) / 2.0, Anchor.MIDDLE, cl.idBlock,
                    commitLabelFont, fontFamily, Fill.of(palette.text())));
            return Group.identified(items);
        }

        private SceneNode renderBranchLabel(BranchLayout bl) {
            List<SceneNode> items = new ArrayList<>();
            double x = bl.cx - bl.pillW / 2.0;
            double y = bl.cy - bl.pillH / 2.0;
            Fill fill = Fill.of(bl.color);
            Stroke stroke = new Stroke(bl.dark, 1.0, 1.2, List.of(), LineCap.ROUND, LineJoin.ROUND);
            items.add(RectNode.rounded(x, y, bl.pillW, bl.pillH, 6.0, fill, stroke));
            items.add(TextNode.fromBlock(bl.cx, y + (bl.pillH - bl.block.height()) / 2.0, Anchor.MIDDLE, bl.block,
                    branchFont, fontFamily, Fill.of(bl.text)));
            return Group.identified(items);
        }

        private static Rgba darken(Rgba c) {
            return new Rgba((int) Math.round(c.r() * 0.72), (int) Math.round(c.g() * 0.72),
                    (int) Math.round(c.b() * 0.72), c.alpha());
        }

        private static Rgba blendWithWhite(Rgba c, double whiteRatio) {
            return new Rgba(
                    (int) Math.round(c.r() + (255 - c.r()) * whiteRatio),
                    (int) Math.round(c.g() + (255 - c.g()) * whiteRatio),
                    (int) Math.round(c.b() + (255 - c.b()) * whiteRatio),
                    1.0);
        }

        private static Rgba contrastText(Rgba background) {
            double luma = (0.2126 * background.r() + 0.7152 * background.g() + 0.0722 * background.b()) / 255.0;
            return luma >= 0.58 ? DARK_TEXT : LIGHT_TEXT;
        }
    }
}
