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

import io.github.naofum.mermaid4j.internal.color.Rgba;

import java.util.List;

/**
 * テーマの役割トークン。
 */
public record ThemePalette(
        Rgba background,
        Rgba text,
        Rgba nodeFill,
        Rgba nodeStroke,
        Rgba nodeText,
        Rgba line,
        Rgba edgeLabelBackground,
        Rgba clusterFill,
        Rgba clusterStroke,
        Rgba clusterText,
        Rgba noteFill,
        Rgba noteStroke,
        Rgba actorFill,
        Rgba actorStroke,
        Rgba activationFill,
        Rgba blockFill,
        Rgba blockStroke,
        Rgba title,
        List<Rgba> pieColors,
        Rgba ganttDoneFill,
        Rgba ganttDoneStroke,
        Rgba ganttActiveFill,
        Rgba ganttActiveStroke,
        Rgba ganttCritFill,
        Rgba ganttCritStroke,
        List<Rgba> journeyScoreColors) {

    public ThemePalette {
        pieColors = List.copyOf(pieColors);
        journeyScoreColors = List.copyOf(journeyScoreColors);
    }

    /** 円グラフの i 番目の色（循環）。 */
    public Rgba pieColor(int index) {
        if (pieColors.isEmpty()) {
            return line;
        }
        int n = pieColors.size();
        return pieColors.get(((index % n) + n) % n);
    }

    /** Journey のスコア（0 始まり）の点の塗り色（循環）。 */
    public Rgba journeyScoreColor(int index) {
        if (journeyScoreColors.isEmpty()) {
            return text();
        }
        int n = journeyScoreColors.size();
        return journeyScoreColors.get(((index % n) + n) % n);
    }
}
