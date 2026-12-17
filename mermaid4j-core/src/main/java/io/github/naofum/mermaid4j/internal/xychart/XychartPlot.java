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
 * XY Chart のデータ列。
 *
 * @param kind    棒または折れ線
 * @param name    系列名（なしは null）
 * @param values  値のリスト
 * @param line    宣言行
 * @param column  宣言列
 */
public record XychartPlot(XychartPlotKind kind, XychartText name, List<Double> values, int line, int column) {

    public XychartPlot {
        values = List.copyOf(values);
    }
}
