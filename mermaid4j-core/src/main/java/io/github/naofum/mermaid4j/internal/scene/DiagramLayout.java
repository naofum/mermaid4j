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

import java.util.List;

/**
 * 図種別レイアウトの出力。座標はコンテンツ左上を原点とする。
 *
 * @param width  コンテンツ幅
 * @param height コンテンツ高さ
 * @param nodes  コンテンツのルート要素（描画順）
 */
public record DiagramLayout(double width, double height, List<SceneNode> nodes) {

    public DiagramLayout {
        if (!Double.isFinite(width) || !Double.isFinite(height) || width < 0 || height < 0) {
            throw new IllegalArgumentException("Invalid layout size");
        }
        nodes = List.copyOf(nodes);
    }
}
