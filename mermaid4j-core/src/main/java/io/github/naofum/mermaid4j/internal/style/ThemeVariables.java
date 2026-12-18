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
package io.github.naofum.mermaid4j.internal.style;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.ColorParser;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@code themeVariables} の安全な許可リストを {@link ThemePalette} に適用する。
 *
 * <p>色トークンだけを受理し、フォント・サイズ・派生色計算・任意 CSS は扱わない。</p>
 */
public final class ThemeVariables {

    private enum Target {
        BACKGROUND, TEXT, TITLE, LINE, EDGE_LABEL_BACKGROUND,
        NODE_FILL, NODE_STROKE, NODE_TEXT,
        CLUSTER_FILL, CLUSTER_STROKE, CLUSTER_TEXT,
        NOTE_FILL, NOTE_STROKE,
        ACTOR_FILL, ACTOR_STROKE, ACTIVATION_FILL,
        BLOCK_FILL, BLOCK_STROKE,
        GANTT_DONE_FILL, GANTT_DONE_STROKE,
        GANTT_ACTIVE_FILL, GANTT_ACTIVE_STROKE,
        GANTT_CRIT_FILL, GANTT_CRIT_STROKE,
        PIE
    }

    private ThemeVariables() {
    }

    /**
     * 基底パレットに {@code themeVariables} を適用する。
     *
     * @param base     テーマのパレット
     * @param raw      {@code themeVariables} の値（マップを期待する）
     * @param warnings 警告の追加先
     * @return 上書き後のパレット。不正な指定は無視する
     */
    public static ThemePalette resolve(ThemePalette base, Object raw, List<RenderWarning> warnings) {
        if (!(raw instanceof Map<?, ?> map)) {
            warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                    "themeVariables must be a mapping; ignored"));
            return base;
        }
        Rgba background = base.background();
        Rgba text = base.text();
        Rgba title = base.title();
        Rgba line = base.line();
        Rgba edgeLabelBackground = base.edgeLabelBackground();
        Rgba nodeFill = base.nodeFill();
        Rgba nodeStroke = base.nodeStroke();
        Rgba nodeText = base.nodeText();
        Rgba clusterFill = base.clusterFill();
        Rgba clusterStroke = base.clusterStroke();
        Rgba clusterText = base.clusterText();
        Rgba noteFill = base.noteFill();
        Rgba noteStroke = base.noteStroke();
        Rgba actorFill = base.actorFill();
        Rgba actorStroke = base.actorStroke();
        Rgba activationFill = base.activationFill();
        Rgba blockFill = base.blockFill();
        Rgba blockStroke = base.blockStroke();
        Rgba ganttDoneFill = base.ganttDoneFill();
        Rgba ganttDoneStroke = base.ganttDoneStroke();
        Rgba ganttActiveFill = base.ganttActiveFill();
        Rgba ganttActiveStroke = base.ganttActiveStroke();
        Rgba ganttCritFill = base.ganttCritFill();
        Rgba ganttCritStroke = base.ganttCritStroke();
        List<Rgba> pieColors = new ArrayList<>(base.pieColors());

        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey());
            Target target = targetOf(key);
            if (target == null) {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_UNKNOWN_KEY, 0, 0,
                        "Unknown theme variable ignored: " + key));
                continue;
            }
            Rgba color = parseOpaqueColor(entry.getValue());
            if (color == null) {
                warnings.add(new RenderWarning(WarningCodes.CONFIG_VALUE_IGNORED, 0, 0,
                        "Invalid color for themeVariables." + key + "; ignored"));
                continue;
            }
            switch (target) {
                case BACKGROUND -> background = color;
                case TEXT -> text = color;
                case TITLE -> title = color;
                case LINE -> line = color;
                case EDGE_LABEL_BACKGROUND -> edgeLabelBackground = color;
                case NODE_FILL -> nodeFill = color;
                case NODE_STROKE -> nodeStroke = color;
                case NODE_TEXT -> nodeText = color;
                case CLUSTER_FILL -> clusterFill = color;
                case CLUSTER_STROKE -> clusterStroke = color;
                case CLUSTER_TEXT -> clusterText = color;
                case NOTE_FILL -> noteFill = color;
                case NOTE_STROKE -> noteStroke = color;
                case ACTOR_FILL -> actorFill = color;
                case ACTOR_STROKE -> actorStroke = color;
                case ACTIVATION_FILL -> activationFill = color;
                case BLOCK_FILL -> blockFill = color;
                case BLOCK_STROKE -> blockStroke = color;
                case GANTT_DONE_FILL -> ganttDoneFill = color;
                case GANTT_DONE_STROKE -> ganttDoneStroke = color;
                case GANTT_ACTIVE_FILL -> ganttActiveFill = color;
                case GANTT_ACTIVE_STROKE -> ganttActiveStroke = color;
                case GANTT_CRIT_FILL -> ganttCritFill = color;
                case GANTT_CRIT_STROKE -> ganttCritStroke = color;
                case PIE -> pieColors.set(pieIndex(key), color);
            }
        }
        return new ThemePalette(background, text, nodeFill, nodeStroke, nodeText, line, edgeLabelBackground,
                clusterFill, clusterStroke, clusterText, noteFill, noteStroke, actorFill, actorStroke,
                activationFill, blockFill, blockStroke, title, List.copyOf(pieColors),
                ganttDoneFill, ganttDoneStroke, ganttActiveFill, ganttActiveStroke,
                ganttCritFill, ganttCritStroke, base.journeyScoreColors());
    }

    private static Target targetOf(String key) {
        return switch (key) {
            case "background" -> Target.BACKGROUND;
            case "textColor" -> Target.TEXT;
            case "titleColor" -> Target.TITLE;
            case "lineColor" -> Target.LINE;
            case "edgeLabelBackground" -> Target.EDGE_LABEL_BACKGROUND;
            case "primaryColor", "mainBkg" -> Target.NODE_FILL;
            case "primaryBorderColor", "nodeBorder" -> Target.NODE_STROKE;
            case "primaryTextColor", "nodeTextColor" -> Target.NODE_TEXT;
            case "secondaryColor", "clusterBkg" -> Target.CLUSTER_FILL;
            case "secondaryBorderColor", "clusterBorder" -> Target.CLUSTER_STROKE;
            case "secondaryTextColor" -> Target.CLUSTER_TEXT;
            case "tertiaryColor", "noteBkgColor" -> Target.NOTE_FILL;
            case "tertiaryBorderColor", "noteBorderColor" -> Target.NOTE_STROKE;
            case "actorBkg" -> Target.ACTOR_FILL;
            case "actorBorder" -> Target.ACTOR_STROKE;
            case "activationBkgColor" -> Target.ACTIVATION_FILL;
            case "labelBoxBkgColor" -> Target.BLOCK_FILL;
            case "labelBoxBorderColor" -> Target.BLOCK_STROKE;
            case "doneTaskBkgColor" -> Target.GANTT_DONE_FILL;
            case "doneTaskBorderColor" -> Target.GANTT_DONE_STROKE;
            case "activeTaskBkgColor" -> Target.GANTT_ACTIVE_FILL;
            case "activeTaskBorderColor" -> Target.GANTT_ACTIVE_STROKE;
            case "critBkgColor" -> Target.GANTT_CRIT_FILL;
            case "critBorderColor" -> Target.GANTT_CRIT_STROKE;
            case "pie1", "pie2", "pie3", "pie4", "pie5", "pie6",
                    "pie7", "pie8", "pie9", "pie10", "pie11", "pie12" -> Target.PIE;
            default -> null;
        };
    }

    private static int pieIndex(String key) {
        return Integer.parseInt(key.substring(3)) - 1;
    }

    private static Rgba parseOpaqueColor(Object raw) {
        if (!(raw instanceof String text)) {
            return null;
        }
        Rgba parsed;
        try {
            parsed = ColorParser.parse(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
        return parsed.alpha() == 1.0 ? parsed : null;
    }
}
