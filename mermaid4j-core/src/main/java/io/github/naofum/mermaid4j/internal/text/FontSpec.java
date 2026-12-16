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
package io.github.naofum.mermaid4j.internal.text;

/**
 * フォントのサイズとスタイル（ファミリはレンダラー全体で解決する）。
 *
 * @param size   サイズ（CSS px）
 * @param bold   太字か
 * @param italic 斜体か
 */
public record FontSpec(double size, boolean bold, boolean italic) {

    public FontSpec {
        if (!Double.isFinite(size) || size <= 0) {
            throw new IllegalArgumentException("Invalid font size: " + size);
        }
    }

    public static FontSpec normal(double size) {
        return new FontSpec(size, false, false);
    }

    public FontSpec withSize(double newSize) {
        return new FontSpec(newSize, bold, italic);
    }

    public FontSpec withBold(boolean newBold) {
        return new FontSpec(size, newBold, italic);
    }

    public FontSpec withItalic(boolean newItalic) {
        return new FontSpec(size, bold, newItalic);
    }
}
