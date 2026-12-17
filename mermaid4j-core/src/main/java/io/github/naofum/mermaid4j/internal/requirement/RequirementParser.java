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
package io.github.naofum.mermaid4j.internal.requirement;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * requirementDiagram のパーサー。
 */
public final class RequirementParser {

    private RequirementParser() {
    }

    private record PendingRelation(String source, String target, RequirementRelationKind kind, int line, int column) {
    }

    private static final class BlockState {
        final boolean requirement;
        final String name;
        final int line;
        final int column;
        RequirementKind kind;
        final Map<String, String> fields = new LinkedHashMap<>();

        BlockState(boolean requirement, String name, int line, int column) {
            this.requirement = requirement;
            this.name = name;
            this.line = line;
            this.column = column;
        }
    }

    /**
     * 入力を解析する。
     */
    public static RequirementModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Requirement diagram has no requirements or elements");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("requirementDiagram")) {
            throw new InternalParseException(header.number(), 1, "Expected 'requirementDiagram'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after requirementDiagram: " + toks[1]);
        }
        LayoutDirection direction = LayoutDirection.TB;
        List<RequirementNode> nodes = new ArrayList<>();
        Set<String> names = new LinkedHashSet<>();
        List<PendingRelation> pending = new ArrayList<>();
        BlockState block = null;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            if (block != null) {
                if (trimmed.equals("}")) {
                    nodes.add(closeBlock(block, line.number(), col));
                    block = null;
                    continue;
                }
                if (trimmed.startsWith("}")) {
                    throw new InternalParseException(line.number(), col, "Unexpected text after '}'");
                }
                processBlockLine(block, trimmed, line.number(), col);
                continue;
            }
            if (trimmed.equals("}")) {
                throw new InternalParseException(line.number(), col, "Unexpected '}'");
            }
            if (isKeywordOrStarts(trimmed, "direction")) {
                String rest = trimmed.substring("direction".length()).trim();
                if (rest.isEmpty()) {
                    throw new InternalParseException(line.number(), col,
                            "direction requires TB, BT, LR, or RL");
                }
                LayoutDirection parsed = parseDirection(rest);
                if (parsed == null) {
                    throw new InternalParseException(line.number(), col, "Unknown direction: " + rest);
                }
                direction = parsed;
                continue;
            }
            if (isKeywordOrStarts(trimmed, "style") || isKeywordOrStarts(trimmed, "classDef")
                    || isKeywordOrStarts(trimmed, "class")) {
                throw new InternalParseException(line.number(), col,
                        "Unsupported syntax: requirement styling is not supported");
            }
            if (trimmed.contains(":::")) {
                throw new InternalParseException(line.number(), col,
                        "Unsupported syntax: requirement styling is not supported");
            }
            String firstWord = firstWord(trimmed);
            String firstLower = firstWord.toLowerCase(Locale.ROOT);
            boolean elementKeyword = firstLower.equals("element");
            RequirementKind blockKind = RequirementKind.fromKeyword(firstWord);
            if (elementKeyword || blockKind != null) {
                if (!trimmed.endsWith("{")) {
                    throw new InternalParseException(line.number(), col,
                            (elementKeyword ? "Element" : "Requirement") + " block requires '{'");
                }
                String inner = trimmed.substring(0, trimmed.length() - 1).trim();
                String rest = inner.substring(firstWord.length()).trim();
                String name = parseSingleName(rest, line.number(), col);
                if (names.contains(name)) {
                    throw new InternalParseException(line.number(), col,
                            "Duplicate requirement or element name: " + name);
                }
                if (names.size() >= Limits.MAX_REQUIREMENT_NODES) {
                    throw new MermaidRenderException("Requirement diagram exceeds maximum node count of "
                            + Limits.MAX_REQUIREMENT_NODES);
                }
                names.add(name);
                block = new BlockState(!elementKeyword, name, line.number(), col);
                block.kind = blockKind;
                continue;
            }
            if (pending.size() >= Limits.MAX_REQUIREMENT_RELATIONSHIPS) {
                throw new MermaidRenderException("Requirement diagram exceeds maximum relationship count of "
                        + Limits.MAX_REQUIREMENT_RELATIONSHIPS);
            }
            pending.add(parseRelation(trimmed, line.number(), col));
        }
        if (block != null) {
            throw new InternalParseException(block.line, block.column, block.requirement
                    ? "Unclosed requirement block" : "Unclosed element block");
        }
        if (nodes.isEmpty()) {
            throw new InternalParseException(header.number(), 1,
                    "Requirement diagram has no requirements or elements");
        }
        List<RequirementRelation> relations = new ArrayList<>();
        for (int i = 0; i < pending.size(); i++) {
            PendingRelation p = pending.get(i);
            if (!names.contains(p.source)) {
                throw new InternalParseException(p.line, p.column,
                        "Unknown requirement or element: " + p.source);
            }
            if (!names.contains(p.target)) {
                throw new InternalParseException(p.line, p.column,
                        "Unknown requirement or element: " + p.target);
            }
            relations.add(new RequirementRelation(i, p.source, p.target, p.kind, p.line, p.column));
        }
        return new RequirementModel(direction, nodes, relations);
    }

    private static LayoutDirection parseDirection(String text) {
        String s = text.trim().toUpperCase(Locale.ROOT);
        return switch (s) {
            case "TB", "TD" -> LayoutDirection.TB;
            case "BT" -> LayoutDirection.BT;
            case "LR" -> LayoutDirection.LR;
            case "RL" -> LayoutDirection.RL;
            default -> null;
        };
    }

    private static RequirementNode closeBlock(BlockState block, int line, int col) {
        if (!block.requirement) {
            return new ElementDef(block.name, block.fields.get("type"), block.fields.get("docref"),
                    block.line, block.column);
        }
        List<String> missing = new ArrayList<>();
        for (String required : List.of("id", "text", "risk", "verifymethod")) {
            if (!block.fields.containsKey(required)) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            throw new InternalParseException(line, col, "Requirement '" + block.name
                    + "' is missing required field(s): " + String.join(", ", missing));
        }
        RequirementRisk risk = RequirementRisk.fromKeyword(block.fields.get("risk"));
        VerificationMethod verify = VerificationMethod.fromKeyword(block.fields.get("verifymethod"));
        return new RequirementDef(block.name, block.kind, block.fields.get("id"), block.fields.get("text"),
                risk, verify, block.line, block.column);
    }

    private static void processBlockLine(BlockState block, String text, int line, int col) {
        int colon = text.indexOf(':');
        if (colon < 0) {
            throw new InternalParseException(line, col,
                    (block.requirement ? "Requirement" : "Element") + " field requires ':'");
        }
        String key = text.substring(0, colon).trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty() || firstWhitespace(key) >= 0) {
            throw new InternalParseException(line, col, "Invalid field name: " + text.substring(0, colon).trim());
        }
        String value = parseValue(text.substring(colon + 1), line, col);
        if (block.requirement) {
            if (!key.equals("id") && !key.equals("text") && !key.equals("risk") && !key.equals("verifymethod")) {
                throw new InternalParseException(line, col, "Unknown requirement field: " + key);
            }
        } else if (!key.equals("type") && !key.equals("docref")) {
            throw new InternalParseException(line, col, "Unknown element field: " + key);
        }
        if (block.fields.containsKey(key)) {
            throw new InternalParseException(line, col, "Duplicate field: " + key);
        }
        if (value.isEmpty()) {
            throw new InternalParseException(line, col,
                    (block.requirement ? "Requirement" : "Element") + " field value is empty: " + key);
        }
        if (key.equals("risk")) {
            if (RequirementRisk.fromKeyword(value) == null) {
                throw new InternalParseException(line, col, "Unknown requirement risk: " + value);
            }
        } else if (key.equals("verifymethod")) {
            if (VerificationMethod.fromKeyword(value) == null) {
                throw new InternalParseException(line, col, "Unknown verification method: " + value);
            }
        }
        block.fields.put(key, value);
    }

    private static PendingRelation parseRelation(String text, int line, int col) {
        List<String> tokens = splitTokens(text, line, col);
        if (tokens.size() != 5) {
            throw new InternalParseException(line, col, "Invalid relationship syntax: " + text);
        }
        String source;
        String target;
        if (tokens.get(1).equals("-") && tokens.get(3).equals("->")) {
            source = tokens.get(0);
            target = tokens.get(4);
        } else if (tokens.get(1).equals("<-") && tokens.get(3).equals("-")) {
            target = tokens.get(0);
            source = tokens.get(4);
        } else {
            throw new InternalParseException(line, col, "Invalid relationship syntax: " + text);
        }
        if (source.isEmpty() || target.isEmpty()) {
            throw new InternalParseException(line, col, "Relationship endpoint is empty");
        }
        rejectMarkdown(source, line, col);
        rejectMarkdown(target, line, col);
        RequirementRelationKind kind = RequirementRelationKind.fromKeyword(tokens.get(2));
        if (kind == null) {
            throw new InternalParseException(line, col, "Unknown relationship type: " + tokens.get(2));
        }
        if (source.equals(target)) {
            throw new InternalParseException(line, col,
                    "Unsupported syntax: self relationships are not supported");
        }
        return new PendingRelation(source, target, kind, line, col);
    }

    private static String parseSingleName(String rest, int line, int col) {
        if (rest.isEmpty()) {
            throw new InternalParseException(line, col, "Requirement or element name is empty");
        }
        String name;
        if (rest.startsWith("\"")) {
            ParsedQuoted parsed = parseQuoted(rest, line, col, "Unterminated quoted name");
            if (!rest.substring(parsed.end).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Unexpected text after quoted name");
            }
            name = parsed.value;
        } else {
            if (firstWhitespace(rest) >= 0) {
                throw new InternalParseException(line, col,
                        "Requirement or element name must be quoted when it contains whitespace");
            }
            if (rest.indexOf('{') >= 0 || rest.indexOf('}') >= 0) {
                throw new InternalParseException(line, col, "Invalid name: " + rest);
            }
            name = rest;
        }
        if (name.isEmpty()) {
            throw new InternalParseException(line, col, "Requirement or element name is empty");
        }
        rejectMarkdown(name, line, col);
        return name;
    }

    private static String parseValue(String raw, int line, int col) {
        String s = raw.trim();
        if (s.isEmpty()) {
            return "";
        }
        if (s.startsWith("\"")) {
            ParsedQuoted parsed = parseQuoted(s, line, col, "Unterminated quoted value");
            if (!s.substring(parsed.end).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Unexpected text after quoted value");
            }
            rejectMarkdown(parsed.value, line, col);
            return parsed.value;
        }
        rejectMarkdown(s, line, col);
        return s;
    }

    private record ParsedQuoted(String value, int end) {
    }

    private static ParsedQuoted parseQuoted(String s, int line, int col, String unterminatedMessage) {
        StringBuilder sb = new StringBuilder();
        int i = 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                if (next == '"' || next == '\\') {
                    sb.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == '"') {
                return new ParsedQuoted(sb.toString(), i + 1);
            }
            sb.append(c);
            i++;
        }
        throw new InternalParseException(line, col, unterminatedMessage);
    }

    private static List<String> splitTokens(String text, int line, int col) {
        List<String> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            if (i >= text.length()) {
                break;
            }
            if (text.charAt(i) == '"') {
                ParsedQuoted parsed = parseQuoted(text.substring(i), line, col, "Unterminated quoted name");
                int consumed = i + parsed.end;
                if (consumed < text.length() && !Character.isWhitespace(text.charAt(consumed))) {
                    throw new InternalParseException(line, col, "Unexpected text after quoted name");
                }
                tokens.add(parsed.value);
                i = consumed;
            } else {
                int start = i;
                while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
                    i++;
                }
                tokens.add(text.substring(start, i));
            }
        }
        return tokens;
    }

    private static void rejectMarkdown(String value, int line, int col) {
        if (value.indexOf('`') >= 0 || value.indexOf('*') >= 0) {
            throw new InternalParseException(line, col,
                    "Unsupported syntax: Markdown formatting is not supported");
        }
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }

    private static int firstWhitespace(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i)) && text.charAt(i) != '{') {
            i++;
        }
        return text.substring(0, i);
    }

    private static boolean isKeywordOrStarts(String text, String keyword) {
        if (!text.regionMatches(true, 0, keyword, 0, keyword.length())) {
            return false;
        }
        if (text.length() == keyword.length()) {
            return true;
        }
        return Character.isWhitespace(text.charAt(keyword.length()));
    }
}
