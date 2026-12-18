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
package io.github.naofum.mermaid4j.internal.icon;

/**
 * Iconify JSON の 1 アイコン定義。SVG ボディの解析結果を遅延キャッシュする。
 */
public final class IconDefinition {

    private final String body;
    private final double left;
    private final double top;
    private final double width;
    private final double height;
    private volatile IconGraphic graphic;

    IconDefinition(String body, double left, double top, double width, double height) {
        this.body = body;
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    public String body() {
        return body;
    }

    public double left() {
        return left;
    }

    public double top() {
        return top;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    /**
     * SVG ボディを解析した図形を返す。結果はインスタンス内でキャッシュされる。
     */
    public IconGraphic graphic() {
        IconGraphic current = graphic;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (graphic == null) {
                graphic = IconSvgParser.parse(body, left, top, width, height);
            }
            return graphic;
        }
    }
}
