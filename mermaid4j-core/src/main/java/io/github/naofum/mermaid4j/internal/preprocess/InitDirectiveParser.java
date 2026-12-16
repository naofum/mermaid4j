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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code init: {...}} の限定オブジェクトリテラルパーサー。JavaScript は評価しない。
 */
final class InitDirectiveParser {

    private final String text;
    private int pos;

    private InitDirectiveParser(String text) {
        this.text = text;
    }

    /**
     * ディレクティブ本体（{@code %%{}%%} の内側）を解析する。
     *
     * @param body 例: {@code init: {'theme': 'dark'}}
     * @return init の設定マップ
     * @throws IllegalArgumentException 解釈できない場合
     */
    static Map<String, Object> parse(String body) {
        InitDirectiveParser p = new InitDirectiveParser(body);
        p.skipWs();
        String key = p.parseKey();
        p.skipWs();
        p.expect(':');
        p.skipWs();
        Object value = p.parseValue();
        p.skipWs();
        if (p.pos != p.text.length()) {
            throw new IllegalArgumentException("Unexpected characters after init object");
        }
        if (!key.equals("init")) {
            throw new IllegalArgumentException("Only the init directive is supported");
        }
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("init value must be an object");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            result.put(String.valueOf(e.getKey()), e.getValue());
        }
        return result;
    }

    private Object parseValue() {
        skipWs();
        if (pos >= text.length()) {
            throw new IllegalArgumentException("Unexpected end of init directive");
        }
        char c = text.charAt(pos);
        if (c == '{') {
            return parseObject();
        }
        if (c == '\'' || c == '"') {
            return parseString();
        }
        if (c == '-' || c == '+' || (c >= '0' && c <= '9') || c == '.') {
            return parseNumber();
        }
        String word = parseIdentifier();
        return switch (word) {
            case "true" -> Boolean.TRUE;
            case "false" -> Boolean.FALSE;
            case "null" -> null;
            default -> throw new IllegalArgumentException("Unsupported value: " + word);
        };
    }

    private Map<String, Object> parseObject() {
        expect('{');
        Map<String, Object> map = new LinkedHashMap<>();
        skipWs();
        if (peek('}')) {
            pos++;
            return map;
        }
        while (true) {
            skipWs();
            String key = parseKey();
            skipWs();
            expect(':');
            Object value = parseValue();
            map.put(key, value);
            skipWs();
            if (peek(',')) {
                pos++;
                skipWs();
                if (peek('}')) {
                    pos++;
                    return map;
                }
            } else if (peek('}')) {
                pos++;
                return map;
            } else {
                throw new IllegalArgumentException("Expected ',' or '}' in object");
            }
        }
    }

    private String parseKey() {
        skipWs();
        if (pos >= text.length()) {
            throw new IllegalArgumentException("Expected key");
        }
        char c = text.charAt(pos);
        if (c == '\'' || c == '"') {
            return parseString();
        }
        return parseIdentifier();
    }

    private String parseIdentifier() {
        int start = pos;
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '$') {
                pos++;
            } else {
                break;
            }
        }
        if (pos == start) {
            throw new IllegalArgumentException("Expected identifier");
        }
        return text.substring(start, pos);
    }

    private String parseString() {
        char quote = text.charAt(pos++);
        StringBuilder sb = new StringBuilder();
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == quote) {
                return sb.toString();
            }
            if (c == '\\') {
                if (pos >= text.length()) {
                    throw new IllegalArgumentException("Unterminated escape");
                }
                char e = text.charAt(pos++);
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case '\\' -> sb.append('\\');
                    case '\'' -> sb.append('\'');
                    case '"' -> sb.append('"');
                    default -> throw new IllegalArgumentException("Unsupported escape: \\" + e);
                }
            } else {
                sb.append(c);
            }
        }
        throw new IllegalArgumentException("Unterminated string");
    }

    private Object parseNumber() {
        int start = pos;
        if (peek('+') || peek('-')) {
            pos++;
        }
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                pos++;
            } else {
                break;
            }
        }
        String raw = text.substring(start, pos);
        try {
            if (raw.contains(".") || raw.contains("e") || raw.contains("E")) {
                double d = Double.parseDouble(raw);
                if (!Double.isFinite(d)) {
                    throw new IllegalArgumentException("Non-finite number");
                }
                return d;
            }
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number: " + raw);
        }
    }

    private boolean peek(char c) {
        return pos < text.length() && text.charAt(pos) == c;
    }

    private void expect(char c) {
        if (!peek(c)) {
            throw new IllegalArgumentException("Expected '" + c + "'");
        }
        pos++;
    }

    private void skipWs() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
            pos++;
        }
    }
}
