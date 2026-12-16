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
package io.github.naofum.mermaid4j.internal.preprocess;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BOM・改行の正規化、コメント除去、Front Matter と init ディレクティブの抽出。
 */
public final class SourcePreprocessor {

    private SourcePreprocessor() {
    }

    /**
     * 入力を前処理する。
     *
     * @param raw 生の入力
     * @return 前処理結果
     */
    public static PreprocessedSource process(String raw) {
        if (raw == null) {
            throw new NullPointerException("source");
        }
        if (raw.length() > Limits.MAX_SOURCE_CHARS) {
            throw new MermaidRenderException("Source exceeds maximum length of " + Limits.MAX_SOURCE_CHARS + " characters");
        }
        String input = raw;
        if (!input.isEmpty() && input.charAt(0) == '\uFEFF') {
            input = input.substring(1);
        }
        input = input.replace("\r\n", "\n").replace('\r', '\n');
        String[] lineArray = input.split("\n", -1);
        List<RenderWarning> warnings = new ArrayList<>();
        Map<String, Object> config = new LinkedHashMap<>();
        String title = null;
        int i = 0;
        if (lineArray.length > 0 && lineArray[0].trim().equals("---")) {
            int close = -1;
            for (int j = 1; j < lineArray.length; j++) {
                if (lineArray[j].trim().equals("---")) {
                    close = j;
                    break;
                }
            }
            if (close < 0) {
                throw new InternalParseException(1, 1, "Unterminated front matter");
            }
            List<String> fmLines = new ArrayList<>();
            for (int j = 1; j < close; j++) {
                fmLines.add(lineArray[j]);
            }
            try {
                Map<String, Object> fm = LimitedYaml.parse(fmLines);
                Map<String, Object> fmConfig = new LinkedHashMap<>();
                for (Map.Entry<String, Object> e : fm.entrySet()) {
                    String key = e.getKey();
                    if (key.equals("title")) {
                        Object v = e.getValue();
                        if (v == null) {
                            title = null;
                        } else if (v instanceof Map<?, ?>) {
                            throw new IllegalArgumentException("title must be a scalar");
                        } else {
                            title = String.valueOf(v);
                        }
                    } else if (key.equals("config")) {
                        if (!(e.getValue() instanceof Map<?, ?> m)) {
                            throw new IllegalArgumentException("config must be a mapping");
                        }
                        for (Map.Entry<?, ?> ce : m.entrySet()) {
                            fmConfig.put(String.valueOf(ce.getKey()), ce.getValue());
                        }
                    } else {
                        warnings.add(new RenderWarning(WarningCodes.CONFIG_UNKNOWN_KEY, 1, 1,
                                "Unknown front matter key ignored: " + key));
                    }
                }
                config = new LinkedHashMap<>(fmConfig);
            } catch (IllegalArgumentException e) {
                title = null;
                config = new LinkedHashMap<>();
                warnings.add(new RenderWarning(WarningCodes.CONFIG_UNSUPPORTED, 1, 1,
                        "Unsupported front matter ignored: " + e.getMessage()));
            }
            i = close + 1;
        }

        List<SourceLine> body = new ArrayList<>();
        while (i < lineArray.length) {
            String line = lineArray[i];
            String trimmed = line.trim();
            int lineNumber = i + 1;
            if (trimmed.startsWith("%%{")) {
                int end = i;
                while (end < lineArray.length && !lineArray[end].trim().endsWith("}%%")) {
                    end++;
                }
                if (end >= lineArray.length) {
                    int col = line.indexOf("%%{") + 1;
                    throw new InternalParseException(lineNumber, Math.max(1, col), "Unterminated init directive");
                }
                StringBuilder block = new StringBuilder();
                for (int j = i; j <= end; j++) {
                    if (j > i) {
                        block.append('\n');
                    }
                    block.append(lineArray[j].trim());
                }
                String directive = block.toString();
                if (directive.startsWith("%%{") && directive.endsWith("}%%")) {
                    String inner = directive.substring(3, directive.length() - 3);
                    try {
                        Map<String, Object> init = InitDirectiveParser.parse(inner);
                        config = deepMerge(config, init);
                    } catch (IllegalArgumentException e) {
                        warnings.add(new RenderWarning(WarningCodes.CONFIG_UNSUPPORTED, lineNumber, 1,
                                "Unsupported init directive ignored: " + e.getMessage()));
                    }
                }
                i = end + 1;
                continue;
            }
            if (trimmed.startsWith("%%")) {
                i++;
                continue;
            }
            body.add(new SourceLine(lineNumber, line));
            i++;
        }
        return new PreprocessedSource(title, config, body, warnings);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepMerge(Map<String, Object> base, Map<String, Object> overlay) {
        Map<String, Object> result = new LinkedHashMap<>(base);
        for (Map.Entry<String, Object> e : overlay.entrySet()) {
            String key = e.getKey();
            Object existing = result.get(key);
            Object incoming = e.getValue();
            if (existing instanceof Map<?, ?> em && incoming instanceof Map<?, ?> im) {
                Map<String, Object> em2 = new LinkedHashMap<>();
                for (Map.Entry<?, ?> x : em.entrySet()) {
                    em2.put(String.valueOf(x.getKey()), x.getValue());
                }
                Map<String, Object> im2 = new LinkedHashMap<>();
                for (Map.Entry<?, ?> x : im.entrySet()) {
                    im2.put(String.valueOf(x.getKey()), x.getValue());
                }
                result.put(key, deepMerge(em2, im2));
            } else {
                result.put(key, incoming);
            }
        }
        return result;
    }
}
