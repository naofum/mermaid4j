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
package io.github.naofum.mermaid4j.internal.flowchart;

import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.common.XmlUtil;
import io.github.naofum.mermaid4j.internal.scene.Anchor;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.TextNode;
import io.github.naofum.mermaid4j.internal.text.EntityCodes;
import io.github.naofum.mermaid4j.internal.text.ResolvedFont;
import io.github.naofum.mermaid4j.internal.text.FontSpec;
import io.github.naofum.mermaid4j.internal.text.TextMeasurer;
import io.github.naofum.mermaid4j.internal.text.TextMetrics;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Markdown 文字列（{@code "`...`"}）の限定パーサーと描画。太字・斜体を行内の断片として扱う。
 */
public final class FlowRichLabel {

    private static final Pattern BR = Pattern.compile("(?i)<\\s*br\\s*/?\\s*>");
    private static final Pattern TAG = Pattern.compile("(?i)<\\s*/?\\s*[a-zA-Z][^>]*>");

    record Run(String text, boolean bold, boolean italic, double width) {
    }

    record Line(List<Run> runs, double width) {
        Line {
            runs = List.copyOf(runs);
        }
    }

    private final List<Line> lines;
    private final double width;
    private final double height;
    private final double ascent;
    private final double descent;
    private final double lineHeight;

    private FlowRichLabel(List<Line> lines, double width, double height, double ascent, double descent,
                          double lineHeight) {
        this.lines = List.copyOf(lines);
        this.width = width;
        this.height = height;
        this.ascent = ascent;
        this.descent = descent;
        this.lineHeight = lineHeight;
    }

    /** ラベル全体が Markdown 文字列（バッククォート囲み）か。 */
    public static boolean isMarkdown(String raw) {
        return raw != null && raw.length() >= 2 && raw.charAt(0) == '`' && raw.charAt(raw.length() - 1) == '`';
    }

    /**
     * Markdown 文字列の中身（バッククォートを除いた文字列）をプレーンテキストの行へ変換する。
     *
     * <p>ASCII テキスト出力で太字・斜体の装飾を落とし、改行とエンティティコードを既存の
     * フローチャート描画と同じ規則で処理するために使う。</p>
     *
     * @param content バッククォートを除いた Markdown 文字列
     * @param line    行番号（警告用、0 可）
     * @param column  列番号（警告用、0 可）
     * @param warnings 警告の追加先
     * @return 行ごとのプレーンテキスト（最低 1 行）
     */
    public static List<String> plainLines(String content, int line, int column, List<RenderWarning> warnings) {
        TextMeasurer zero = new TextMeasurer() {
            @Override
            public TextMetrics measure(FontSpec font, String text) {
                return new TextMetrics(0, 0, 0, 0);
            }

            @Override
            public ResolvedFont resolve(FontSpec font) {
                throw new UnsupportedOperationException("resolve is not used for plain text");
            }
        };
        FlowRichLabel label = parse(content, line, column, warnings, zero, new FontSpec(1, false, false), 0);
        List<String> result = new ArrayList<>();
        for (Line l : label.lines) {
            StringBuilder sb = new StringBuilder();
            for (Run run : l.runs()) {
                sb.append(run.text());
            }
            result.add(sb.toString());
        }
        if (result.isEmpty()) {
            result.add("");
        }
        return result;
    }

    /** エッジラベルが二重引用符付きの Markdown 文字列なら外側の引用符を外す。 */
    public static String unwrapEdgeLabel(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        if (t.length() >= 4 && t.charAt(0) == '"' && t.charAt(t.length() - 1) == '"') {
            String inner = t.substring(1, t.length() - 1);
            if (isMarkdown(inner)) {
                return inner;
            }
        }
        return raw;
    }

    static FlowRichLabel parse(String content, int line, int column, List<RenderWarning> warnings,
                               TextMeasurer measurer, FontSpec baseFont, double maxWidth) {
        String value = XmlUtil.sanitize(content == null ? "" : content)
                .replace("\r\n", "\n").replace('\r', '\n');
        value = BR.matcher(value).replaceAll("\n");
        String withoutTags = TAG.matcher(value).replaceAll("");
        if (!withoutTags.equals(value)) {
            if (warnings != null) {
                warnings.add(new RenderWarning(WarningCodes.HTML_IGNORED, line, column,
                        "HTML tags in labels are ignored; only line breaks are supported"));
            }
            value = withoutTags;
        }
        value = EntityCodes.decode(value);

        double maxAscent = 0;
        double maxDescent = 0;
        double maxLineHeight = 0;
        List<Line> outLines = new ArrayList<>();
        double maxLineWidth = 0;
        String[] logical = value.split("\n", -1);
        for (String logicalLine : logical) {
            List<Span> spans = parseSpans(logicalLine);
            List<Chunk> chunks = toChunks(spans);
            LineBuilder lb = new LineBuilder();
            for (Chunk chunk : chunks) {
                FontSpec cf = styledFont(baseFont, chunk.bold(), chunk.italic());
                TextMetrics cMetrics = measurer.measure(cf, chunk.text());
                double cw = cMetrics.width();
                double sw = 0;
                boolean addSpace = !lb.isEmpty() && !chunk.sepBefore().isEmpty();
                if (addSpace) {
                    sw = measurer.measure(cf, " ").width();
                }
                double candidate = lb.width + (addSpace ? sw : 0) + cw;
                if (!lb.isEmpty() && maxWidth > 0 && candidate > maxWidth + 1e-9) {
                    Line done = lb.build();
                    outLines.add(done);
                    maxLineWidth = Math.max(maxLineWidth, done.width());
                    lb = new LineBuilder();
                    addSpace = false;
                }
                if (addSpace) {
                    lb.append(" ", chunk.bold(), chunk.italic(), sw);
                }
                lb.append(chunk.text(), chunk.bold(), chunk.italic(), cw);
                maxAscent = Math.max(maxAscent, cMetrics.ascent());
                maxDescent = Math.max(maxDescent, cMetrics.descent());
                maxLineHeight = Math.max(maxLineHeight, cMetrics.lineHeight());
            }
            Line done = lb.build();
            outLines.add(done);
            maxLineWidth = Math.max(maxLineWidth, done.width());
        }
        if (outLines.isEmpty()) {
            outLines.add(new Line(List.of(), 0));
        }
        if (maxLineHeight <= 0) {
            TextMetrics base = measurer.measure(baseFont, "Mg");
            maxAscent = Math.max(maxAscent, base.ascent());
            maxDescent = Math.max(maxDescent, base.descent());
            maxLineHeight = base.lineHeight();
        }
        double h = maxAscent + maxDescent + maxLineHeight * (outLines.size() - 1);
        return new FlowRichLabel(outLines, maxLineWidth, h, maxAscent, maxDescent, maxLineHeight);
    }

    double width() {
        return width;
    }

    double height() {
        return height;
    }

    boolean hasText() {
        for (Line line : lines) {
            if (!line.runs().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    void render(List<SceneNode> out, double anchorX, double topY, Anchor anchor, FontSpec baseFont,
                String fontFamily, Fill fill) {
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (line.runs().isEmpty()) {
                continue;
            }
            double left = switch (anchor) {
                case START -> anchorX;
                case MIDDLE -> anchorX - line.width() / 2.0;
                case END -> anchorX - line.width();
            };
            double baseline = topY + ascent + lineHeight * i;
            double x = left;
            for (Run run : line.runs()) {
                if (run.text().isEmpty()) {
                    continue;
                }
                boolean bold = baseFont.bold() || run.bold();
                boolean italic = baseFont.italic() || run.italic();
                out.add(new TextNode(x, Anchor.START,
                        List.of(new TextNode.Line(run.text(), run.width(), baseline)), fontFamily, baseFont.size(),
                        bold, italic, fill));
                x += run.width();
            }
        }
    }

    private static FontSpec styledFont(FontSpec base, boolean bold, boolean italic) {
        return new FontSpec(base.size(), base.bold() || bold, base.italic() || italic);
    }

    private record Span(String text, boolean bold, boolean italic) {
    }

    private record Chunk(String text, boolean bold, boolean italic, String sepBefore) {
    }

    private static final class LineBuilder {
        final List<Run> runs = new ArrayList<>();
        double width;

        boolean isEmpty() {
            return runs.isEmpty();
        }

        void append(String text, boolean bold, boolean italic, double runWidth) {
            if (text.isEmpty()) {
                return;
            }
            if (!runs.isEmpty()) {
                Run last = runs.get(runs.size() - 1);
                if (last.bold() == bold && last.italic() == italic) {
                    runs.set(runs.size() - 1, new Run(last.text() + text, bold, italic, last.width() + runWidth));
                    width += runWidth;
                    return;
                }
            }
            runs.add(new Run(text, bold, italic, runWidth));
            width += runWidth;
        }

        Line build() {
            return new Line(runs, width);
        }
    }

    private static List<Chunk> toChunks(List<Span> spans) {
        List<Chunk> chunks = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean wordBold = false;
        boolean wordItalic = false;
        String wordSep = "";
        String pendingSep = "";
        for (Span span : spans) {
            int i = 0;
            while (i < span.text().length()) {
                int cp = span.text().codePointAt(i);
                int len = Character.charCount(cp);
                i += len;
                boolean styleChanged = word.length() > 0
                        && (span.bold() != wordBold || span.italic() != wordItalic);
                if (styleChanged) {
                    chunks.add(new Chunk(word.toString(), wordBold, wordItalic, wordSep));
                    word.setLength(0);
                    wordSep = "";
                }
                if (isSpace(cp)) {
                    if (word.length() > 0) {
                        chunks.add(new Chunk(word.toString(), wordBold, wordItalic, wordSep));
                        word.setLength(0);
                        wordSep = "";
                    }
                    pendingSep = " ";
                } else if (isCjk(cp)) {
                    if (word.length() > 0) {
                        chunks.add(new Chunk(word.toString(), wordBold, wordItalic, wordSep));
                        word.setLength(0);
                        wordSep = "";
                    }
                    chunks.add(new Chunk(new String(Character.toChars(cp)), span.bold(), span.italic(), pendingSep));
                    pendingSep = "";
                } else {
                    if (word.length() == 0) {
                        wordBold = span.bold();
                        wordItalic = span.italic();
                        wordSep = pendingSep;
                        pendingSep = "";
                    }
                    word.appendCodePoint(cp);
                }
            }
        }
        if (word.length() > 0) {
            chunks.add(new Chunk(word.toString(), wordBold, wordItalic, wordSep));
        }
        return chunks;
    }

    private static List<Span> parseSpans(String line) {
        List<Span> spans = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        boolean bold = false;
        char italic = 0;
        boolean bufBold = false;
        boolean bufItalic = false;
        int i = 0;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                char next = line.charAt(i + 1);
                if (next == '*' || next == '_' || next == '\\') {
                    boolean it = italic != 0;
                    if (buf.length() > 0 && (bufBold != bold || bufItalic != it)) {
                        flushSpan(spans, buf, bufBold, bufItalic);
                    }
                    if (buf.length() == 0) {
                        bufBold = bold;
                        bufItalic = it;
                    }
                    buf.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == '*' && i + 1 < line.length() && line.charAt(i + 1) == '*') {
                boolean it = italic != 0;
                if (bold) {
                    flushSpan(spans, buf, bufBold, bufItalic);
                    bold = false;
                    i += 2;
                    continue;
                }
                if (findClosing(line, i + 2, "**") >= 0) {
                    flushSpan(spans, buf, bufBold, bufItalic);
                    bold = true;
                    i += 2;
                    continue;
                }
                appendChar(spans, buf, bold, it, bufBold, bufItalic, "**");
                bufBold = bold;
                bufItalic = it;
                i += 2;
                continue;
            }
            if (c == '*') {
                boolean it = italic != 0;
                if (italic == '*') {
                    flushSpan(spans, buf, bufBold, bufItalic);
                    italic = 0;
                    i++;
                    continue;
                }
                if (italic == 0 && findClosingSingleStar(line, i + 1) >= 0) {
                    flushSpan(spans, buf, bufBold, bufItalic);
                    italic = '*';
                    i++;
                    continue;
                }
                appendChar(spans, buf, bold, it, bufBold, bufItalic, "*");
                bufBold = bold;
                bufItalic = it;
                i++;
                continue;
            }
            if (c == '_') {
                boolean it = italic != 0;
                boolean canOpen = i == 0 || !Character.isLetterOrDigit(line.charAt(i - 1));
                if (italic == '_') {
                    flushSpan(spans, buf, bufBold, bufItalic);
                    italic = 0;
                    i++;
                    continue;
                }
                if (italic == 0 && canOpen && findClosingUnderscore(line, i + 1) >= 0) {
                    flushSpan(spans, buf, bufBold, bufItalic);
                    italic = '_';
                    i++;
                    continue;
                }
                appendChar(spans, buf, bold, it, bufBold, bufItalic, "_");
                bufBold = bold;
                bufItalic = it;
                i++;
                continue;
            }
            int cp = line.codePointAt(i);
            int len = Character.charCount(cp);
            boolean it = italic != 0;
            if (buf.length() == 0) {
                bufBold = bold;
                bufItalic = it;
            } else if (bufBold != bold || bufItalic != it) {
                flushSpan(spans, buf, bufBold, bufItalic);
                bufBold = bold;
                bufItalic = it;
            }
            buf.appendCodePoint(cp);
            i += len;
        }
        flushSpan(spans, buf, bufBold, bufItalic);
        return spans;
    }

    private static void appendChar(List<Span> spans, StringBuilder buf, boolean bold, boolean italic,
                                   boolean bufBold, boolean bufItalic, String text) {
        if (buf.length() > 0 && (bufBold != bold || bufItalic != italic)) {
            flushSpan(spans, buf, bufBold, bufItalic);
        }
        buf.append(text);
    }

    private static void flushSpan(List<Span> spans, StringBuilder buf, boolean bold, boolean italic) {
        if (buf.length() > 0) {
            spans.add(new Span(buf.toString(), bold, italic));
            buf.setLength(0);
        }
    }

    private static int findClosing(String line, int from, String token) {
        int i = from;
        while (i <= line.length() - token.length()) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                i += 2;
                continue;
            }
            if (line.startsWith(token, i)) {
                return i;
            }
            if (token.equals("*") && line.startsWith("**", i)) {
                i += 2;
                continue;
            }
            i++;
        }
        return -1;
    }

    private static int findClosingSingleStar(String line, int from) {
        return findClosing(line, from, "*");
    }

    private static int findClosingUnderscore(String line, int from) {
        int i = from;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                i += 2;
                continue;
            }
            if (c == '_') {
                if (i + 1 >= line.length() || !Character.isLetterOrDigit(line.charAt(i + 1))) {
                    return i;
                }
            }
            i++;
        }
        return -1;
    }

    private static boolean isSpace(int cp) {
        return Character.isWhitespace(cp) || cp == 0x00A0 || cp == 0x3000;
    }

    private static boolean isCjk(int cp) {
        return (cp >= 0x3040 && cp <= 0x30FF)
                || (cp >= 0x3400 && cp <= 0x4DBF)
                || (cp >= 0x4E00 && cp <= 0x9FFF)
                || (cp >= 0xAC00 && cp <= 0xD7AF)
                || (cp >= 0xF900 && cp <= 0xFAFF)
                || (cp >= 0xFF00 && cp <= 0xFFEF);
    }
}
