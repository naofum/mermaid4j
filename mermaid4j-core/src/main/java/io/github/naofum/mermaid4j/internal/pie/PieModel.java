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
package io.github.naofum.mermaid4j.internal.pie;

import java.util.List;

/**
 * 円グラフの確定モデル。
 *
 * @param title    タイトル（なければ null）
 * @param showData 凡例に値を表示するか
 * @param slices   スライス（データ行順）
 */
public record PieModel(String title, boolean showData, List<PieSlice> slices) {

    public PieModel {
        slices = List.copyOf(slices);
    }
}
