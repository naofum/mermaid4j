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
package io.github.naofum.mermaid4j.internal.packet;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Packet 図のパーサー。
 */
public final class PacketParser {

    private PacketParser() {
    }

    private record Quoted(String value, int end) {
    }

    /**
     * 入力を解析する。
     */
    public static PacketModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected 'packet' or 'packet-beta'");
        }
        SourceLine header = lines.get(headerIdx);
        parseHeader(header);
        String title = null;
        List<PacketField> fields = new ArrayList<>();
        int previousEnd = -1;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            int leading = leadingWhitespace(raw);
            String withoutComment = stripInlineComment(raw.substring(leading));
            String trimmed = withoutComment.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int lineNo = line.number();
            int startCol = raw.codePointCount(0, leading) + 1;
            String firstToken = firstToken(trimmed);
            String keyword = firstToken.toLowerCase(Locale.ROOT);
            if (keyword.endsWith(":")) {
                keyword = keyword.substring(0, keyword.length() - 1);
            }
            if (keyword.equals("style") || keyword.equals("classdef") || keyword.equals("class")
                    || keyword.equals("click") || keyword.equals("acctitle") || keyword.equals("accdescr")) {
                throw new InternalParseException(lineNo, startCol,
                        "Unsupported syntax: packet " + keyword + " is not supported");
            }
            if (isTitleLine(trimmed)) {
                title = parseTitle(trimmed, lineNo, startCol);
                continue;
            }
            int[] previous = {previousEnd};
            PacketField field = parseField(trimmed, lineNo, startCol, previous, fields.size());
            previousEnd = previous[0];
            fields.add(field);
        }
        if (fields.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Packet diagram has no fields");
        }
        return new PacketModel(title, fields);
    }

    private static void parseHeader(SourceLine header) {
        String text = header.text().trim();
        while (text.endsWith(";")) {
            text = text.substring(0, text.length() - 1).trim();
        }
        String[] tokens = text.isEmpty() ? new String[0] : text.split("\\s+");
        if (tokens.length == 0 || !(tokens[0].equalsIgnoreCase("packet")
                || tokens[0].equalsIgnoreCase("packet-beta"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'packet' or 'packet-beta'");
        }
        if (tokens.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + tokens[0] + ": " + tokens[1]);
        }
    }

    private static boolean isTitleLine(String trimmed) {
        if (!trimmed.regionMatches(true, 0, "title", 0, 5)) {
            return false;
        }
        if (trimmed.length() == 5) {
            return true;
        }
        char c = trimmed.charAt(5);
        return c == ':' || Character.isWhitespace(c);
    }

    private static String parseTitle(String trimmed, int line, int col) {
        String rest = trimmed.substring(5).trim();
        if (rest.startsWith(":")) {
            rest = rest.substring(1).trim();
        }
        if (rest.isEmpty()) {
            return "";
        }
        if (rest.charAt(0) == '"') {
            Quoted quoted = parseQuoted(rest, 0, line, col);
            if (!rest.substring(quoted.end()).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Unexpected text after quoted packet title");
            }
            return quoted.value();
        }
        return rest;
    }

    private static PacketField parseField(String trimmed, int line, int col, int[] previousEnd, int fieldCount) {
        int len = trimmed.length();
        int pos = 0;
        Integer explicitStart = null;
        Integer explicitEnd = null;
        Integer count = null;
        if (trimmed.charAt(pos) == '+') {
            pos++;
            int start = pos;
            while (pos < len && isDigit(trimmed.charAt(pos))) {
                pos++;
            }
            if (start == pos) {
                throw new InternalParseException(line, col, "Packet field bit count is missing");
            }
            long parsed = parseNumber(trimmed.substring(start, pos), line, col, "bit count");
            if (parsed < 1) {
                throw new InternalParseException(line, col, "Packet field bit count must be positive");
            }
            if (parsed > Limits.MAX_PACKET_BITS) {
                throw new MermaidRenderException("Packet diagram exceeds maximum size of "
                        + Limits.MAX_PACKET_BITS + " bits");
            }
            count = (int) parsed;
        } else {
            if (pos >= len || !isDigit(trimmed.charAt(pos))) {
                throw new InternalParseException(line, col,
                        "Invalid packet field: expected a bit range or +count");
            }
            int start = pos;
            while (pos < len && isDigit(trimmed.charAt(pos))) {
                pos++;
            }
            long startValue = parseNumber(trimmed.substring(start, pos), line, col, "bit position");
            if (startValue > Integer.MAX_VALUE) {
                throw new InternalParseException(line, col, "Invalid packet bit position: "
                        + trimmed.substring(start, pos));
            }
            explicitStart = (int) startValue;
            if (pos < len && trimmed.charAt(pos) == '-') {
                pos++;
                int endStart = pos;
                while (pos < len && isDigit(trimmed.charAt(pos))) {
                    pos++;
                }
                if (endStart == pos) {
                    throw new InternalParseException(line, col, "Packet range end bit is missing");
                }
                long endValue = parseNumber(trimmed.substring(endStart, pos), line, col, "bit position");
                if (endValue > Integer.MAX_VALUE) {
                    throw new InternalParseException(line, col, "Invalid packet bit position: "
                            + trimmed.substring(endStart, pos));
                }
                explicitEnd = (int) endValue;
                if (explicitEnd < explicitStart) {
                    throw new InternalParseException(line, col,
                            "Packet range end must not be less than start");
                }
            } else {
                explicitEnd = explicitStart;
            }
        }
        while (pos < len && Character.isWhitespace(trimmed.charAt(pos))) {
            pos++;
        }
        if (pos >= len || trimmed.charAt(pos) != ':') {
            throw new InternalParseException(line, col, "Packet field requires ':' before label");
        }
        pos++;
        while (pos < len && Character.isWhitespace(trimmed.charAt(pos))) {
            pos++;
        }
        if (pos >= len || trimmed.charAt(pos) != '"') {
            throw new InternalParseException(line, col, "Packet field label must be quoted");
        }
        Quoted quoted = parseQuoted(trimmed, pos, line, col);
        if (quoted.value().isEmpty()) {
            throw new InternalParseException(line, col, "Packet field label is empty");
        }
        pos = quoted.end();
        while (pos < len && Character.isWhitespace(trimmed.charAt(pos))) {
            pos++;
        }
        if (pos < len) {
            throw new InternalParseException(line, col,
                    "Unexpected text after packet field: " + trimmed.substring(pos));
        }

        int startBit;
        int endBit;
        if (count != null) {
            startBit = previousEnd[0] + 1;
            long endLong = (long) startBit + count - 1L;
            if (endLong >= Limits.MAX_PACKET_BITS) {
                throw new MermaidRenderException("Packet diagram exceeds maximum size of "
                        + Limits.MAX_PACKET_BITS + " bits");
            }
            endBit = (int) endLong;
        } else {
            startBit = explicitStart;
            endBit = explicitEnd;
            if (startBit <= previousEnd[0]) {
                throw new InternalParseException(line, col,
                        "Packet fields must be declared in non-overlapping bit order");
            }
            if (endBit >= Limits.MAX_PACKET_BITS) {
                throw new MermaidRenderException("Packet diagram exceeds maximum size of "
                        + Limits.MAX_PACKET_BITS + " bits");
            }
        }
        if (fieldCount >= Limits.MAX_PACKET_FIELDS) {
            throw new MermaidRenderException("Packet diagram exceeds maximum field count of "
                    + Limits.MAX_PACKET_FIELDS);
        }
        previousEnd[0] = endBit;
        return new PacketField(startBit, endBit, quoted.value(), line, col);
    }

    private static Quoted parseQuoted(String text, int quotePos, int line, int col) {
        StringBuilder sb = new StringBuilder();
        int i = quotePos + 1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (next == '"' || next == '\\') {
                    sb.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == '"') {
                return new Quoted(sb.toString(), i + 1);
            }
            sb.append(c);
            i++;
        }
        throw new InternalParseException(line, col, "Unterminated quoted packet string");
    }

    private static long parseNumber(String token, int line, int col, String what) {
        try {
            return Long.parseLong(token);
        } catch (NumberFormatException e) {
            throw new InternalParseException(line, col, "Invalid packet " + what + ": " + token);
        }
    }

    private static String stripInlineComment(String text) {
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < text.length()) {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == '%' && i + 1 < text.length() && text.charAt(i + 1) == '%') {
                return text.substring(0, i);
            }
        }
        return text;
    }

    private static int leadingWhitespace(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return i;
    }

    private static String firstToken(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
