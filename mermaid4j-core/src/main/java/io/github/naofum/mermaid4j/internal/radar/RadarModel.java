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
package io.github.naofum.mermaid4j.internal.radar;

import java.util.List;

/**
 * Radar 図の確定モデル。
 */
public final class RadarModel {

    private final RadarText title;
    private final List<RadarAxis> axes;
    private final List<RadarCurve> curves;
    private final boolean showLegend;
    private final double min;
    private final double max;
    private final RadarGraticule graticule;
    private final int ticks;

    RadarModel(RadarText title, List<RadarAxis> axes, List<RadarCurve> curves, boolean showLegend,
               double min, double max, RadarGraticule graticule, int ticks) {
        this.title = title;
        this.axes = List.copyOf(axes);
        this.curves = List.copyOf(curves);
        this.showLegend = showLegend;
        this.min = min;
        this.max = max;
        this.graticule = graticule;
        this.ticks = ticks;
    }

    public RadarText title() {
        return title;
    }

    public List<RadarAxis> axes() {
        return axes;
    }

    public List<RadarCurve> curves() {
        return curves;
    }

    public boolean showLegend() {
        return showLegend;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public RadarGraticule graticule() {
        return graticule;
    }

    public int ticks() {
        return ticks;
    }
}
