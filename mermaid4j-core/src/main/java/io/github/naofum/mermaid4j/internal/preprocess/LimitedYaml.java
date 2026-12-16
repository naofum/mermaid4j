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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Front Matter 用の限定 YAML パーサー。ブロックマップとスカラーだけを扱う。
 */
final class LimitedYaml {

    private static final Pattern KEY = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");
    private static final Pattern NUMBER = Pattern.compile("[-+]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][-+]?\\d+)?");
    private static final int MAX_DEPTH = 3;

    private LimitedYaml() {
    }

    private record Line(int indent, String text) {
    }

    private static final class Parser {
        final List<Line> lines;
        int pos;

        Parser(List<Line> lines) {
            this.lines = lines;
        }

        Map<String, Object> parseTop() {
            if (lines.isEmpty()) {
                return new LinkedHashMap<>();
            }
            if (lines.get(0).indent() != 0) {
                throw new IllegalArgumentException("Top-level indentation is not zero");
            }
            Map<String, Object> map = parseMap(0, 1);
            if (pos != lines.size()) {
                throw new IllegalArgumentException("Unexpected indentation");
            }
            return map;
        }

        private Map<String, Object> parseMap(int indent, int depth) {
            if (depth > MAX_DEPTH) {
                throw new IllegalArgumentException("Nesting too deep");
            }
            Map<String, Object> map = new LinkedHashMap<>();
            while (pos < lines.size()) {
                Line line = lines.get(pos);
                if (line.indent() < indent) {
                    break;
                }
                if (line.indent() > indent) {
                    throw new IllegalArgumentException("Unexpected indentation");
                }
                pos++;
                String content = line.text();
                if (content.startsWith("- ") || content.equals("-") || content.startsWith("? ")) {
                    throw new IllegalArgumentException("Sequences are not supported");
                }
                int colon = content.indexOf(':');
                if (colon <= 0) {
                    throw new IllegalArgumentException("Expected key: value");
                }
                String key = content.substring(0, colon).trim();
                if (!KEY.matcher(key).matches()) {
                    throw new IllegalArgumentException("Unsupported key: " + key);
                }
                String rest = content.substring(colon + 1).trim();
                Object value;
                if (rest.isEmpty()) {
                    if (pos < lines.size() && lines.get(pos).indent() > indent) {
                        int childIndent = lines.get(pos).indent();
                        value = parseMap(childIndent, depth + 1);
                    } else {
                        value = "";
                    }
                } else {
                    value = parseScalar(rest);
                    if (pos < lines.size() && lines.get(pos).indent() > indent) {
                        throw new IllegalArgumentException("Unexpected indentation after scalar");
                    }
                }
                map.put(key, value);
            }
            return map;
        }
    }

    static Map<String, Object> parse(List<String> rawLines) {
        List<Line> lines = new ArrayList<>();
        for (String raw : rawLines) {
            if (raw == null) {
                continue;
            }
            String expanded = raw.replace("\t", "    ");
            String trimmed = expanded.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int indent = 0;
            while (indent < expanded.length() && expanded.charAt(indent) == ' ') {
                indent++;
            }
            lines.add(new Line(indent, trimmed));
        }
        return new Parser(lines).parseTop();
    }

    private static Object parseScalar(String raw) {
        String value = raw.trim();
        if (value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (first == '"' || first == '\'') {
            return parseQuoted(value);
        }
        if (first == '&' || first == '*' || first == '!' || first == '|' || first == '>'
                || first == '{' || first == '[' || first == '@' || first == '`') {
            throw new IllegalArgumentException("Unsupported YAML construct");
        }
        if (value.equals("true") || value.equals("True") || value.equals("TRUE")) {
            return Boolean.TRUE;
        }
        if (value.equals("false") || value.equals("False") || value.equals("FALSE")) {
            return Boolean.FALSE;
        }
        if (value.equals("null") || value.equals("~")) {
            return null;
        }
        if (NUMBER.matcher(value).matches()) {
            if (value.contains(".") || value.contains("e") || value.contains("E")) {
                return Double.parseDouble(value);
            }
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return Long.parseLong(value);
            }
        }
        return value;
    }

    private static String parseQuoted(String raw) {
        char quote = raw.charAt(0);
        if (raw.length() < 2 || raw.charAt(raw.length() - 1) != quote) {
            throw new IllegalArgumentException("Unterminated quoted scalar");
        }
        String body = raw.substring(1, raw.length() - 1);
        StringBuilder sb = new StringBuilder();
        if (quote == '\'') {
            for (int i = 0; i < body.length(); i++) {
                char c = body.charAt(i);
                if (c == '\'' && i + 1 < body.length() && body.charAt(i + 1) == '\'') {
                    sb.append('\'');
                    i++;
                } else {
                    sb.append(c);
                }
            }
        } else {
            for (int i = 0; i < body.length(); i++) {
                char c = body.charAt(i);
                if (c == '\\' && i + 1 < body.length()) {
                    char e = body.charAt(++i);
                    switch (e) {
                        case 'n' -> sb.append('\n');
                        case 't' -> sb.append('\t');
                        case 'r' -> sb.append('\r');
                        case '"' -> sb.append('"');
                        case '\\' -> sb.append('\\');
                        default -> sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
        }
        return sb.toString();
    }
}
