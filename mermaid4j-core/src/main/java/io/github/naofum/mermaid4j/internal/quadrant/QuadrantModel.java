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
package io.github.naofum.mermaid4j.internal.quadrant;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * QuadrantChart の確定モデル。
 */
public final class QuadrantModel {

    private final String title;
    private final QuadrantText xLeft;
    private final QuadrantText xRight;
    private final QuadrantText yBottom;
    private final QuadrantText yTop;
    private final QuadrantText quadrant1;
    private final QuadrantText quadrant2;
    private final QuadrantText quadrant3;
    private final QuadrantText quadrant4;
    private final List<QuadrantPoint> points;
    private final Map<String, QuadrantPointStyle> classDefs;

    QuadrantModel(String title, QuadrantText xLeft, QuadrantText xRight, QuadrantText yBottom, QuadrantText yTop,
                  QuadrantText quadrant1, QuadrantText quadrant2, QuadrantText quadrant3, QuadrantText quadrant4,
                  List<QuadrantPoint> points, Map<String, QuadrantPointStyle> classDefs) {
        this.title = title;
        this.xLeft = xLeft;
        this.xRight = xRight;
        this.yBottom = yBottom;
        this.yTop = yTop;
        this.quadrant1 = quadrant1;
        this.quadrant2 = quadrant2;
        this.quadrant3 = quadrant3;
        this.quadrant4 = quadrant4;
        this.points = List.copyOf(points);
        this.classDefs = Collections.unmodifiableMap(new LinkedHashMap<>(classDefs));
    }

    /** 図固有のタイトル（指定なしは null、空指定は空文字）。 */
    public String title() {
        return title;
    }

    public QuadrantText xLeft() {
        return xLeft;
    }

    public QuadrantText xRight() {
        return xRight;
    }

    public QuadrantText yBottom() {
        return yBottom;
    }

    public QuadrantText yTop() {
        return yTop;
    }

    public QuadrantText quadrant1() {
        return quadrant1;
    }

    public QuadrantText quadrant2() {
        return quadrant2;
    }

    public QuadrantText quadrant3() {
        return quadrant3;
    }

    public QuadrantText quadrant4() {
        return quadrant4;
    }

    public List<QuadrantPoint> points() {
        return points;
    }

    public Map<String, QuadrantPointStyle> classDefs() {
        return classDefs;
    }
}
