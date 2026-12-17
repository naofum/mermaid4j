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

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.common.XmlUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * ラベルの HTML 処理、空白正規化、改行、折り返し。
 */
public final class LabelNormalizer {

    private static final Pattern BR = Pattern.compile("(?i)<\\s*br\\s*/?\\s*>");
    private static final Pattern TAG = Pattern.compile("(?i)<\\s*/?\\s*[a-zA-Z][^>]*>");
    private static final Pattern SPACES = Pattern.compile("[ \\t\\f\\u00A0\\u3000]+");

    private LabelNormalizer() {
    }

    /**
     * ラベルを正規化し、行のリストを返す。
     *
     * @param raw      元のラベル
     * @param line     行番号（警告用、0 可）
     * @param column   列番号（警告用、0 可）
     * @param warnings 警告の追加先
     * @param measurer テキスト計測器
     * @param font     フォント
     * @param maxWidth 折り返し幅（0 以下で無効）
     * @return 行のリスト（最低 1 行）
     */
    public static List<String> normalize(String raw, int line, int column, List<RenderWarning> warnings,
                                         TextMeasurer measurer, FontSpec font, double maxWidth) {
        return normalize(raw, line, column, warnings, measurer, font, maxWidth, false);
    }

    /**
     * ラベルを正規化し、行のリストを返す。
     *
     * @param decodeEntities true なら HTML タグ除去後にエンティティコードを変換する
     */
    public static List<String> normalize(String raw, int line, int column, List<RenderWarning> warnings,
                                         TextMeasurer measurer, FontSpec font, double maxWidth,
                                         boolean decodeEntities) {
        String value = raw == null ? "" : raw;
        value = XmlUtil.sanitize(value).replace("\r\n", "\n").replace('\r', '\n');
        value = BR.matcher(value).replaceAll("\n");
        String withoutTags = TAG.matcher(value).replaceAll("");
        if (!withoutTags.equals(value)) {
            if (warnings != null) {
                warnings.add(new RenderWarning(WarningCodes.HTML_IGNORED, line, column,
                        "HTML tags in labels are ignored; only line breaks are supported"));
            }
            value = withoutTags;
        }
        if (decodeEntities) {
            value = EntityCodes.decode(value);
        }
        List<String> explicit = new ArrayList<>();
        for (String part : value.split("\n", -1)) {
            String cleaned = normalizeSpaces(part);
            explicit.add(cleaned);
        }
        if (explicit.isEmpty()) {
            explicit.add("");
        }
        if (maxWidth <= 0) {
            return explicit;
        }
        List<String> result = new ArrayList<>();
        for (String part : explicit) {
            result.addAll(wrapLine(part, maxWidth, measurer, font));
        }
        return result;
    }

    /** 行内の空白を正規化する（前後を除き、連続する空白を 1 つにする）。 */
    public static String normalizeSpaces(String text) {
        String s = SPACES.matcher(text == null ? "" : text).replaceAll(" ");
        return s.trim();
    }

    private record Chunk(String text, String separatorBefore) {
    }

    /**
     * 1 行を折り返す。空白位置と CJK 文字の間で改行し、長すぎる分割不能トークンはそのまま残す。
     */
    public static List<String> wrapLine(String line, double maxWidth, TextMeasurer measurer, FontSpec font) {
        if (line == null || line.isEmpty() || maxWidth <= 0) {
            return List.of(line == null ? "" : line);
        }
        List<Chunk> chunks = splitChunks(line);
        if (chunks.isEmpty()) {
            return List.of("");
        }
        List<String> result = new ArrayList<>();
        String current = "";
        for (Chunk chunk : chunks) {
            String candidate = current.isEmpty() ? chunk.text() : current + chunk.separatorBefore() + chunk.text();
            if (current.isEmpty() || measurer.measure(font, candidate).width() <= maxWidth) {
                current = candidate;
            } else {
                result.add(current);
                current = chunk.text();
            }
        }
        if (!current.isEmpty()) {
            result.add(current);
        }
        return result;
    }

    private static List<Chunk> splitChunks(String line) {
        List<Chunk> chunks = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        String pendingSep = "";
        String wordSep = "";
        for (int i = 0; i < line.length(); ) {
            int cp = line.codePointAt(i);
            int len = Character.charCount(cp);
            if (isSpace(cp)) {
                if (word.length() > 0) {
                    chunks.add(new Chunk(word.toString(), wordSep));
                    word.setLength(0);
                }
                pendingSep = " ";
            } else if (isCjk(cp)) {
                if (word.length() > 0) {
                    chunks.add(new Chunk(word.toString(), wordSep));
                    word.setLength(0);
                }
                chunks.add(new Chunk(new String(Character.toChars(cp)), pendingSep));
                pendingSep = "";
            } else {
                if (word.length() == 0) {
                    wordSep = pendingSep;
                    pendingSep = "";
                }
                word.appendCodePoint(cp);
            }
            i += len;
        }
        if (word.length() > 0) {
            chunks.add(new Chunk(word.toString(), wordSep));
        }
        return chunks;
    }

    private static boolean isSpace(int cp) {
        return Character.isWhitespace(cp) || cp == 0x00A0 || cp == 0x3000;
    }

    private static boolean isCjk(int cp) {
        return (cp >= 0x3040 && cp <= 0x30FF)      // ひらがな・カタカナ
                || (cp >= 0x3400 && cp <= 0x4DBF)  // CJK 拡張 A
                || (cp >= 0x4E00 && cp <= 0x9FFF)  // CJK 統合漢字
                || (cp >= 0xAC00 && cp <= 0xD7AF)  // ハングル
                || (cp >= 0xF900 && cp <= 0xFAFF)  // CJK 互換漢字
                || (cp >= 0xFF00 && cp <= 0xFFEF); // 全角・半角
    }
}
