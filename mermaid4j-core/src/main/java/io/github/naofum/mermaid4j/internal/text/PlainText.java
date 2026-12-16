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

import io.github.naofum.mermaid4j.internal.common.XmlUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * HTML 書式を解釈しないプレーンテキストの正規化（クラス図・状態図・ER 図用）。
 *
 * <p>{@code <br>} を改行として扱う場合も、それ以外の {@code <...>} はテキストとして残す。</p>
 */
public final class PlainText {

    private static final Pattern BR = Pattern.compile("(?i)<\\s*br\\s*/?\\s*>");

    private PlainText() {
    }

    /** 1 行テキスト。改行は空白に置き換え、連続空白を 1 つにする。 */
    public static String singleLine(String raw) {
        if (raw == null) {
            return "";
        }
        String value = XmlUtil.sanitize(raw).replace("\r\n", "\n").replace('\r', '\n').replace('\n', ' ');
        return LabelNormalizer.normalizeSpaces(value);
    }

    /**
     * 複数行テキスト。{@code brAsNewline} が true なら {@code <br>} 系も改行として扱う。
     */
    public static List<String> lines(String raw, boolean brAsNewline) {
        String value = raw == null ? "" : raw;
        value = XmlUtil.sanitize(value).replace("\r\n", "\n").replace('\r', '\n');
        if (brAsNewline) {
            value = BR.matcher(value).replaceAll("\n");
        }
        List<String> result = new ArrayList<>();
        for (String part : value.split("\n", -1)) {
            result.add(LabelNormalizer.normalizeSpaces(part));
        }
        if (result.isEmpty()) {
            result.add("");
        }
        return result;
    }
}
