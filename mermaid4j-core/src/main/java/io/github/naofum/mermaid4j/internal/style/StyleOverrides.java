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
 * ノード・エッジに上書きするスタイル。null のフィールドは「未指定」を表す。
 */
public final class StyleOverrides {

    private Rgba fill;
    private Rgba stroke;
    private Double strokeWidth;
    private Double opacity;
    private Rgba color;
    private Double fontSize;
    private Boolean bold;
    private Boolean italic;
    private Double fillOpacity;
    private Double strokeOpacity;
    private List<Double> dashArray;

    public StyleOverrides() {
    }

    public StyleOverrides copy() {
        StyleOverrides c = new StyleOverrides();
        c.fill = fill;
        c.stroke = stroke;
        c.strokeWidth = strokeWidth;
        c.opacity = opacity;
        c.color = color;
        c.fontSize = fontSize;
        c.bold = bold;
        c.italic = italic;
        c.fillOpacity = fillOpacity;
        c.strokeOpacity = strokeOpacity;
        c.dashArray = dashArray;
        return c;
    }

    /** other で指定されている項目だけを上書きする。 */
    public void applyFrom(StyleOverrides other) {
        if (other == null) {
            return;
        }
        if (other.fill != null) {
            fill = other.fill;
        }
        if (other.stroke != null) {
            stroke = other.stroke;
        }
        if (other.strokeWidth != null) {
            strokeWidth = other.strokeWidth;
        }
        if (other.opacity != null) {
            opacity = other.opacity;
        }
        if (other.color != null) {
            color = other.color;
        }
        if (other.fontSize != null) {
            fontSize = other.fontSize;
        }
        if (other.bold != null) {
            bold = other.bold;
        }
        if (other.italic != null) {
            italic = other.italic;
        }
        if (other.fillOpacity != null) {
            fillOpacity = other.fillOpacity;
        }
        if (other.strokeOpacity != null) {
            strokeOpacity = other.strokeOpacity;
        }
        if (other.dashArray != null) {
            dashArray = other.dashArray;
        }
    }

    public Rgba fill() {
        return fill;
    }

    public Rgba stroke() {
        return stroke;
    }

    public Double strokeWidth() {
        return strokeWidth;
    }

    public Double opacity() {
        return opacity;
    }

    public Rgba color() {
        return color;
    }

    public Double fontSize() {
        return fontSize;
    }

    public Boolean bold() {
        return bold;
    }

    public Boolean italic() {
        return italic;
    }

    public Double fillOpacity() {
        return fillOpacity;
    }

    public Double strokeOpacity() {
        return strokeOpacity;
    }

    public List<Double> dashArray() {
        return dashArray;
    }

    void setFill(Rgba fill) {
        this.fill = fill;
    }

    void setStroke(Rgba stroke) {
        this.stroke = stroke;
    }

    void setStrokeWidth(Double strokeWidth) {
        this.strokeWidth = strokeWidth;
    }

    void setOpacity(Double opacity) {
        this.opacity = opacity;
    }

    void setColor(Rgba color) {
        this.color = color;
    }

    void setFontSize(Double fontSize) {
        this.fontSize = fontSize;
    }

    void setBold(Boolean bold) {
        this.bold = bold;
    }

    void setItalic(Boolean italic) {
        this.italic = italic;
    }

    void setFillOpacity(Double fillOpacity) {
        this.fillOpacity = fillOpacity;
    }

    void setStrokeOpacity(Double strokeOpacity) {
        this.strokeOpacity = strokeOpacity;
    }

    void setDashArray(List<Double> dashArray) {
        this.dashArray = dashArray;
    }
}
