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
package io.github.naofum.mermaid4j.internal.c4;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * C4 図のパーサー。
 */
public final class C4Parser {

    private static final Set<String> UNSUPPORTED_MACROS = Set.of(
            "updateelementstyle", "updaterelstyle", "updatelayoutconfig",
            "addelementtag", "addreltag", "legend",
            "roundedboxshape", "eightsidedshape", "dashedline", "dottedline", "boldline");

    private C4Parser() {
    }

    private enum RelMacro {
        REL(false),
        BIREL(true),
        RELINDEX(false);

        final boolean bidirectional;

        RelMacro(boolean bidirectional) {
            this.bidirectional = bidirectional;
        }
    }

    private record MacroCall(String name, List<String> args) {
    }

    private record PendingRelation(String source, String target, String label, String technology,
                                   String description, boolean bidirectional, int line, int column) {
    }

    /**
     * 入力を解析する。
     */
    public static C4Model parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Expected a C4 diagram header");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0) {
            throw new InternalParseException(header.number(), 1, "Expected a C4 diagram header");
        }
        C4DiagramKind kind = C4DiagramKind.fromKeyword(toks[0]);
        if (kind == null) {
            throw new InternalParseException(header.number(), 1, "Expected a C4 diagram header");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after " + toks[0] + ": " + toks[1]);
        }
        String title = null;
        List<C4Item> items = new ArrayList<>();
        Map<String, C4Item> byAlias = new HashMap<>();
        List<PendingRelation> pending = new ArrayList<>();
        Deque<C4Boundary> stack = new ArrayDeque<>();
        int elementCount = 0;
        int boundaryCount = 0;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            int lineNo = line.number();
            if (trimmed.equals("}")) {
                if (stack.isEmpty()) {
                    throw new InternalParseException(lineNo, col, "Unexpected '}'");
                }
                stack.pop();
                continue;
            }
            if (trimmed.startsWith("}")) {
                throw new InternalParseException(lineNo, col, "Unexpected text after '}'");
            }
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.startsWith("title:") || isKeywordOrStarts(trimmed, "title")) {
                String rest = lower.startsWith("title:")
                        ? trimmed.substring(6).trim()
                        : trimmed.substring(5).trim();
                if (rest.startsWith(":")) {
                    rest = rest.substring(1).trim();
                }
                title = parseTitle(rest, lineNo, col);
                continue;
            }
            boolean openBlock = trimmed.endsWith("{");
            String callText = openBlock ? trimmed.substring(0, trimmed.length() - 1).trim() : trimmed;
            MacroCall call = parseMacroCall(callText, lineNo, col);
            String lowerName = call.name.toLowerCase(Locale.ROOT);
            if (UNSUPPORTED_MACROS.contains(lowerName) || lowerName.startsWith("lay_")) {
                throw new InternalParseException(lineNo, col,
                        "Unsupported syntax: C4 macro " + call.name + " is not supported");
            }
            C4ElementKind elementKind = C4ElementKind.fromKeyword(call.name);
            C4BoundaryKind boundaryKind = C4BoundaryKind.fromKeyword(call.name);
            if (elementKind != null) {
                if (openBlock) {
                    throw new InternalParseException(lineNo, col,
                            "Unexpected '{' after C4 element macro: " + call.name);
                }
                checkArgs(call, 2, elementKind.maxArgs(), lineNo, col);
                String alias = validateAlias(call.args.get(0), lineNo, col);
                String label = requiredText(call.args.get(1), call.name, lineNo, col);
                String technology = null;
                String description = null;
                if (elementKind.maxArgs() == 4) {
                    technology = optionalText(call.args, 2);
                    description = optionalText(call.args, 3);
                } else {
                    description = optionalText(call.args, 2);
                }
                if (byAlias.containsKey(alias)) {
                    throw new InternalParseException(lineNo, col, "Duplicate C4 alias: " + alias);
                }
                if (elementCount >= Limits.MAX_C4_ELEMENTS) {
                    throw new MermaidRenderException("C4 diagram exceeds maximum element count of "
                            + Limits.MAX_C4_ELEMENTS);
                }
                String parent = stack.isEmpty() ? null : stack.peek().alias();
                C4Element element = new C4Element(alias, elementKind, label, technology, description, parent,
                        lineNo, col);
                items.add(element);
                byAlias.put(alias, element);
                elementCount++;
                continue;
            }
            if (boundaryKind != null) {
                if (!openBlock) {
                    throw new InternalParseException(lineNo, col,
                            "C4 boundary requires '{': " + call.name);
                }
                checkArgs(call, 2, boundaryKind.maxArgs(), lineNo, col);
                String alias = validateAlias(call.args.get(0), lineNo, col);
                String label = requiredText(call.args.get(1), call.name, lineNo, col);
                String type = null;
                String description = null;
                if (boundaryKind.deploymentNode()) {
                    type = optionalText(call.args, 2);
                    description = optionalText(call.args, 3);
                } else if (boundaryKind == C4BoundaryKind.BOUNDARY) {
                    type = optionalText(call.args, 2);
                }
                if (byAlias.containsKey(alias)) {
                    throw new InternalParseException(lineNo, col, "Duplicate C4 alias: " + alias);
                }
                if (boundaryCount >= Limits.MAX_C4_BOUNDARIES) {
                    throw new MermaidRenderException("C4 diagram exceeds maximum boundary count of "
                            + Limits.MAX_C4_BOUNDARIES);
                }
                if (stack.size() >= Limits.MAX_C4_BOUNDARY_DEPTH) {
                    throw new MermaidRenderException("C4 diagram exceeds maximum boundary nesting depth of "
                            + Limits.MAX_C4_BOUNDARY_DEPTH);
                }
                String parent = stack.isEmpty() ? null : stack.peek().alias();
                C4Boundary boundary = new C4Boundary(alias, boundaryKind, label, type, description, parent,
                        lineNo, col);
                items.add(boundary);
                byAlias.put(alias, boundary);
                boundaryCount++;
                stack.push(boundary);
                continue;
            }
            RelMacro relMacro = relationMacro(lowerName);
            if (relMacro == null) {
                throw new InternalParseException(lineNo, col, "Unknown C4 macro: " + call.name);
            }
            if (openBlock) {
                throw new InternalParseException(lineNo, col,
                        "Unexpected '{' after C4 relationship macro: " + call.name);
            }
            int offset = relMacro == RelMacro.RELINDEX ? 1 : 0;
            checkArgs(call, offset + 3, offset + 5, lineNo, col);
            if (relMacro == RelMacro.RELINDEX) {
                String index = call.args.get(0).trim();
                if (!index.matches("-?[0-9]+")) {
                    throw new InternalParseException(lineNo, col,
                            "RelIndex requires an integer index: " + call.args.get(0));
                }
            }
            String from = validateAlias(call.args.get(offset), lineNo, col);
            String to = validateAlias(call.args.get(offset + 1), lineNo, col);
            String label = requiredText(call.args.get(offset + 2), call.name, lineNo, col);
            String technology = optionalText(call.args, offset + 3);
            String description = optionalText(call.args, offset + 4);
            if (from.equals(to)) {
                throw new InternalParseException(lineNo, col,
                        "Unsupported syntax: self relationships are not supported");
            }
            if (pending.size() >= Limits.MAX_C4_RELATIONSHIPS) {
                throw new MermaidRenderException("C4 diagram exceeds maximum relationship count of "
                        + Limits.MAX_C4_RELATIONSHIPS);
            }
            pending.add(new PendingRelation(from, to, label, technology, description,
                    relMacro.bidirectional, lineNo, col));
        }
        if (!stack.isEmpty()) {
            C4Boundary open = stack.peek();
            throw new InternalParseException(open.line(), open.column(), "Unclosed C4 boundary: " + open.alias());
        }
        if (elementCount == 0) {
            throw new InternalParseException(header.number(), 1, "C4 diagram has no elements");
        }
        List<C4Relation> relationships = new ArrayList<>();
        for (int i = 0; i < pending.size(); i++) {
            PendingRelation p = pending.get(i);
            requireElement(byAlias, p.source, p.line, p.column);
            requireElement(byAlias, p.target, p.line, p.column);
            relationships.add(new C4Relation(i, p.source, p.target, p.label, p.technology, p.description,
                    p.bidirectional, p.line, p.column));
        }
        return new C4Model(kind, title, items, relationships);
    }

    private static void requireElement(Map<String, C4Item> byAlias, String alias, int line, int col) {
        C4Item item = byAlias.get(alias);
        if (item == null) {
            throw new InternalParseException(line, col, "Unknown C4 element: " + alias);
        }
        if (item instanceof C4Boundary) {
            throw new InternalParseException(line, col,
                    "C4 relationship cannot reference a boundary: " + alias);
        }
    }

    private static RelMacro relationMacro(String lowerName) {
        return switch (lowerName) {
            case "rel", "rel_u", "rel_up", "rel_d", "rel_down", "rel_l", "rel_left", "rel_r", "rel_right",
                    "rel_back" -> RelMacro.REL;
            case "birel" -> RelMacro.BIREL;
            case "relindex" -> RelMacro.RELINDEX;
            default -> null;
        };
    }

    private static void checkArgs(MacroCall call, int min, int max, int line, int col) {
        if (call.args.size() < min) {
            throw new InternalParseException(line, col,
                    call.name + " requires at least " + min + " arguments");
        }
        if (call.args.size() > max) {
            throw new InternalParseException(line, col,
                    call.name + " accepts at most " + max + " arguments");
        }
    }

    private static String validateAlias(String value, int line, int col) {
        if (value.isEmpty()) {
            throw new InternalParseException(line, col, "C4 alias is empty");
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                throw new InternalParseException(line, col, "C4 alias must not contain whitespace: " + value);
            }
        }
        return value;
    }

    private static String requiredText(String value, String macro, int line, int col) {
        if (value.trim().isEmpty()) {
            throw new InternalParseException(line, col, macro + " label is empty");
        }
        return value;
    }

    private static String optionalText(List<String> args, int index) {
        if (index >= args.size()) {
            return null;
        }
        String value = args.get(index);
        return value.trim().isEmpty() ? null : value;
    }

    private static String parseTitle(String rest, int line, int col) {
        if (rest.isEmpty()) {
            return "";
        }
        if (rest.charAt(0) == '"') {
            ParsedQuoted parsed = parseQuoted(rest, line, col, "Unterminated quoted title");
            if (!rest.substring(parsed.end).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Unexpected text after quoted title");
            }
            return parsed.value;
        }
        return rest;
    }

    private record ParsedQuoted(String value, int end) {
    }

    private record SplitPart(String raw, boolean terminated) {
    }

    private static MacroCall parseMacroCall(String text, int line, int col) {
        if (text.isEmpty()) {
            throw new InternalParseException(line, col, "Invalid C4 statement");
        }
        char first = text.charAt(0);
        if (!(Character.isLetter(first) || first == '_')) {
            throw new InternalParseException(line, col, "Invalid C4 statement: " + text);
        }
        int i = 0;
        while (i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_')) {
            i++;
        }
        String name = text.substring(0, i);
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        if (i >= text.length() || text.charAt(i) != '(') {
            throw new InternalParseException(line, col, "Invalid C4 statement: " + text);
        }
        int open = i;
        int depth = 0;
        boolean inQuotes = false;
        int close = -1;
        for (int p = open; p < text.length(); p++) {
            char c = text.charAt(p);
            if (inQuotes) {
                if (c == '\\' && p + 1 < text.length()) {
                    p++;
                } else if (c == '"') {
                    inQuotes = false;
                }
                continue;
            }
            if (c == '"') {
                inQuotes = true;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    close = p;
                    break;
                }
            }
        }
        if (close < 0) {
            throw new InternalParseException(line, col, "Unterminated C4 macro call: " + name);
        }
        String trailing = text.substring(close + 1).trim();
        if (!trailing.isEmpty()) {
            throw new InternalParseException(line, col, "Unexpected text after C4 macro call: " + trailing);
        }
        String inside = text.substring(open + 1, close);
        List<String> args = parseArguments(inside, line, col);
        return new MacroCall(name, args);
    }

    private static List<String> parseArguments(String inside, int line, int col) {
        List<String> args = new ArrayList<>();
        if (inside.trim().isEmpty()) {
            return args;
        }
        List<SplitPart> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < inside.length(); i++) {
            char c = inside.charAt(i);
            if (inQuotes) {
                current.append(c);
                if (c == '\\' && i + 1 < inside.length()) {
                    current.append(inside.charAt(i + 1));
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
                continue;
            }
            if (c == '"') {
                inQuotes = true;
                current.append(c);
            } else if (c == ',') {
                parts.add(new SplitPart(current.toString(), true));
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new InternalParseException(line, col, "Unterminated quoted C4 argument");
        }
        parts.add(new SplitPart(current.toString(), true));
        for (SplitPart part : parts) {
            String raw = part.raw.trim();
            if (raw.isEmpty()) {
                throw new InternalParseException(line, col, "Empty C4 argument");
            }
            if (raw.startsWith("$")) {
                throw new InternalParseException(line, col, "Unsupported C4 named argument: " + raw);
            }
            if (raw.startsWith("\"")) {
                ParsedQuoted quoted = parseQuoted(raw, line, col, "Unterminated quoted C4 argument");
                if (!raw.substring(quoted.end).isBlank()) {
                    throw new InternalParseException(line, col, "Unexpected text after quoted C4 argument");
                }
                args.add(quoted.value);
            } else {
                args.add(raw);
            }
        }
        return args;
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

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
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
