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
 * テキスト計測とフォント解決。実装はスレッドセーフでなければならない。
 */
public interface TextMeasurer {

    /**
     * 1 行のテキストを計測する。
     *
     * @param font フォント指定
     * @param text テキスト（改行を含まない）
     * @return 計測結果
     */
    TextMetrics measure(FontSpec font, String text);

    /**
     * フォントを解決する。
     *
     * @param font フォント指定
     * @return 解決済みフォント
     */
    ResolvedFont resolve(FontSpec font);
}
