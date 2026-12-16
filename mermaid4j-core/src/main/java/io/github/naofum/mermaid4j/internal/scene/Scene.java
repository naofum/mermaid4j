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

/**
 * 最終的な描画シーン。
 *
 * @param width  論理幅（CSS px、正の整数）
 * @param height 論理高さ（CSS px、正の整数）
 * @param root   ルートグループ
 */
public record Scene(int width, int height, Group root) {

    public Scene {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Scene dimensions must be positive");
        }
        if (root == null) {
            throw new NullPointerException("root");
        }
    }
}
