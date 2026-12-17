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
package io.github.naofum.mermaid4j.internal.xychart;

import java.util.List;

/**
 * XY Chart の確定モデル。
 */
public final class XychartModel {

    private final boolean horizontal;
    private final XychartText title;
    private final XychartText xTitle;
    private final boolean xNumeric;
    private final List<XychartText> categories;
    private final double xMin;
    private final double xMax;
    private final XychartText yTitle;
    private final double yMin;
    private final double yMax;
    private final List<XychartPlot> plots;

    XychartModel(boolean horizontal, XychartText title, XychartText xTitle, boolean xNumeric,
                 List<XychartText> categories, double xMin, double xMax, XychartText yTitle,
                 double yMin, double yMax, List<XychartPlot> plots) {
        this.horizontal = horizontal;
        this.title = title;
        this.xTitle = xTitle;
        this.xNumeric = xNumeric;
        this.categories = List.copyOf(categories);
        this.xMin = xMin;
        this.xMax = xMax;
        this.yTitle = yTitle;
        this.yMin = yMin;
        this.yMax = yMax;
        this.plots = List.copyOf(plots);
    }

    public boolean horizontal() {
        return horizontal;
    }

    public XychartText title() {
        return title;
    }

    public XychartText xTitle() {
        return xTitle;
    }

    public boolean xNumeric() {
        return xNumeric;
    }

    public List<XychartText> categories() {
        return categories;
    }

    public double xMin() {
        return xMin;
    }

    public double xMax() {
        return xMax;
    }

    public XychartText yTitle() {
        return yTitle;
    }

    public double yMin() {
        return yMin;
    }

    public double yMax() {
        return yMax;
    }

    public List<XychartPlot> plots() {
        return plots;
    }
}
