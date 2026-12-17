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
package io.github.naofum.mermaid4j.internal.scene;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderConfig;
import io.github.naofum.mermaid4j.internal.style.ThemePalette;
import io.github.naofum.mermaid4j.internal.text.AwtTextMeasurer;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.LabelNormalizer;
import io.github.naofum.mermaid4j.internal.text.TextBlock;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;

import java.util.ArrayList;
import java.util.List;

/**
 * タイトル、余白、背景を付加して最終シーンを組み立てる。
 */
public final class SceneComposer {

    /** 合成結果。 */
    public record Composed(Scene scene, String documentTitle, String description) {
    }

    private static final double TITLE_GAP = 12.0;

    private SceneComposer() {
    }

    /**
     * レイアウト結果を最終シーンに合成する。
     *
     * @param layout    図種別レイアウト
     * @param rawTitle  タイトル（null 可）
     * @param config    解決済み設定
     * @param palette   テーマパレット
     * @param measurer  テキスト計測器
     * @param warnings  警告の追加先
     * @return 合成結果
     */
    public static Composed compose(DiagramLayout layout, String rawTitle, RenderConfig config,
                                   ThemePalette palette, TextMeasurer measurer, List<RenderWarning> warnings) {
        return compose(layout, rawTitle, null, null, config, palette, measurer, warnings);
    }

    /**
     * アクセシビリティ用タイトル・説明を併せてシーンを合成する。
     *
     * @param layout    図種別レイアウト
     * @param rawTitle  視覚的なタイトル（null 可）
     * @param accTitle  アクセシブルタイトル（null 可）
     * @param accDescr  アクセシブル説明（null 可）
     * @param config    解決済み設定
     * @param palette   テーマパレット
     * @param measurer  テキスト計測器
     * @param warnings  警告の追加先
     * @return 合成結果
     */
    public static Composed compose(DiagramLayout layout, String rawTitle, String accTitle, String accDescr,
                                   RenderConfig config, ThemePalette palette, TextMeasurer measurer,
                                   List<RenderWarning> warnings) {
        double padding = Limits.DEFAULT_PADDING;
        FontSpec titleFont = new FontSpec(Math.min(96.0, config.fontSize() + 4.0), true, false);
        List<String> titleLines = List.of();
        TextBlock titleBlock = null;
        if (rawTitle != null && !rawTitle.isBlank()) {
            List<String> normalized = LabelNormalizer.normalize(rawTitle, 0, 0, warnings, measurer, titleFont, 0);
            boolean any = normalized.stream().anyMatch(s -> !s.isEmpty());
            if (any) {
                titleLines = normalized;
                titleBlock = TextBlock.measure(measurer, titleFont, titleLines);
            }
        }
        String documentTitle = titleBlock == null ? null : String.join(" ", titleLines).trim();
        if (accTitle != null && !accTitle.isBlank()) {
            List<String> normalized = LabelNormalizer.normalize(accTitle, 0, 0, warnings, measurer, titleFont, 0, true);
            String joined = joinNonEmpty(normalized, " ");
            if (!joined.isEmpty()) {
                documentTitle = joined;
            }
        }
        String description = null;
        if (accDescr != null && !accDescr.isBlank()) {
            List<String> normalized = LabelNormalizer.normalize(accDescr, 0, 0, warnings, measurer,
                    FontSpec.normal(config.fontSize()), 0, true);
            String joined = joinNonEmpty(normalized, "\n");
            if (!joined.isEmpty()) {
                description = joined;
            }
        }
        double contentW = Math.max(1.0, layout.width());
        double contentH = Math.max(1.0, layout.height());
        double innerW = Math.max(contentW, titleBlock == null ? 0.0 : titleBlock.width());
        double titleHeight = titleBlock == null ? 0.0 : titleBlock.height();
        double titleBand = titleBlock == null ? 0.0 : titleHeight + TITLE_GAP;
        double totalW = innerW + 2.0 * padding;
        double totalH = padding + titleBand + contentH + padding;
        if (totalW > Limits.MAX_LOGICAL_DIMENSION || totalH > Limits.MAX_LOGICAL_DIMENSION) {
            throw new MermaidRenderException("Diagram canvas exceeds maximum dimension of "
                    + (int) Limits.MAX_LOGICAL_DIMENSION + " px");
        }
        int finalW = (int) Math.ceil(totalW);
        int finalH = (int) Math.ceil(totalH);
        List<SceneNode> roots = new ArrayList<>();
        if (!"transparent".equals(config.backgroundColor())) {
            Rgba bg = Rgba.fromHex(config.backgroundColor());
            roots.add(RectNode.plain(0, 0, finalW, finalH, Fill.of(bg), null));
        }
        if (titleBlock != null) {
            TextNode titleNode = TextNode.fromBlock(padding + innerW / 2.0, padding, Anchor.MIDDLE, titleBlock,
                    titleFont, config.fontFamily(), Fill.of(palette.title()));
            roots.add(Group.identified(List.of(titleNode)));
        }
        double contentLeft = padding + (innerW - contentW) / 2.0;
        double contentTop = padding + titleBand;
        List<SceneNode> content = new ArrayList<>(layout.nodes().size());
        for (SceneNode node : layout.nodes()) {
            content.add(SceneOps.translate(node, contentLeft, contentTop));
        }
        roots.add(new Group(content, false));
        Scene scene = new Scene(finalW, finalH, new Group(roots, false));
        return new Composed(scene, documentTitle, description);
    }

    private static String joinNonEmpty(List<String> lines, String separator) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(separator);
            }
            sb.append(line);
        }
        return sb.toString();
    }

    /** フォールバック警告を追加するためのヘルパー。 */
    public static void addFontFallbackWarningIfNeeded(TextMeasurer measurer, List<RenderWarning> warnings,
                                                      String code, String message) {
        if (measurer instanceof AwtTextMeasurer awt && awt.fallback()) {
            warnings.add(new RenderWarning(code, 0, 0, message + ": " + awt.requestedFamilyList()));
        }
    }
}
