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
package io.github.naofum.mermaid4j.internal.er;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * erDiagram のパーサー。
 */
public final class ErParser {

    private static final Pattern TOKEN = Pattern.compile("\\S+");

    private ErParser() {
    }

    /**
     * 入力を解析する。
     */
    public static ErModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "ER diagram has no entities");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("erDiagram")) {
            throw new InternalParseException(header.number(), 1, "Expected 'erDiagram'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after erDiagram: " + toks[1]);
        }
        Parser p = new Parser(ctx, header.number());
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            SourceLine line = lines.get(i);
            ctx.checkDeadline();
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            p.process(line.number(), col, trimmed);
        }
        return p.finishModel();
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }

    private static boolean isKeywordOrStarts(String text, String keyword) {
        if (text.equalsIgnoreCase(keyword)) {
            return true;
        }
        if (text.length() <= keyword.length() || !text.regionMatches(true, 0, keyword, 0, keyword.length())) {
            return false;
        }
        return Character.isWhitespace(text.charAt(keyword.length()));
    }

    private static LayoutDirection parseDirection(String text) {
        String s = text.trim().toUpperCase(Locale.ROOT);
        if (s.equals("TD")) {
            return LayoutDirection.TB;
        }
        for (LayoutDirection d : LayoutDirection.values()) {
            if (d.name().equals(s)) {
                return d;
            }
        }
        return null;
    }

    private static final class EntityBuilder {
        final String id;
        final int line;
        final int column;
        final List<ErAttribute> attributes = new ArrayList<>();

        EntityBuilder(String id, int line, int column) {
            this.id = id;
            this.line = line;
            this.column = column;
        }
    }

    private record ScannedName(String name, int next, boolean quoted) {
    }

    private record RelationOp(ErCardinality left, ErCardinality right, boolean identifying) {
    }

    private static final class Parser {
        private final RenderContext ctx;
        private final int headerLine;
        private LayoutDirection direction = LayoutDirection.TB;
        private final LinkedHashMap<String, EntityBuilder> entities = new LinkedHashMap<>();
        private final List<ErRelationship> relationships = new ArrayList<>();
        private EntityBuilder openBlock;
        private int openBlockLine;
        private int openBlockColumn;

        Parser(RenderContext ctx, int headerLine) {
            this.ctx = ctx;
            this.headerLine = headerLine;
        }

        private EntityBuilder ensureEntity(String name, int line, int col) {
            EntityBuilder existing = entities.get(name);
            if (existing != null) {
                return existing;
            }
            if (entities.size() >= Limits.MAX_ER_ENTITIES) {
                throw new MermaidRenderException("ER diagram exceeds maximum entity count of "
                        + Limits.MAX_ER_ENTITIES);
            }
            EntityBuilder eb = new EntityBuilder(name, line, col);
            entities.put(name, eb);
            return eb;
        }

        void process(int line, int col, String text) {
            if (openBlock != null) {
                processAttribute(line, col, text);
                return;
            }
            if (text.equals("}")) {
                throw new InternalParseException(line, col, "Unexpected '}'");
            }
            if (text.startsWith("}")) {
                throw new InternalParseException(line, col, "Unexpected text after '}'");
            }
            if (isKeywordOrStarts(text, "direction")) {
                String rest = text.substring("direction".length()).trim();
                if (rest.isEmpty()) {
                    throw new InternalParseException(line, col, "direction requires TB, BT, LR, or RL");
                }
                LayoutDirection dir = parseDirection(rest);
                if (dir == null) {
                    throw new InternalParseException(line, col, "Unknown direction: " + rest);
                }
                direction = dir;
                return;
            }
            if (isKeywordOrStarts(text, "accTitle") || isKeywordOrStarts(text, "accDescr")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: accessibility directives are not supported");
            }
            if (text.endsWith("{")) {
                String prefix = text.substring(0, text.length() - 1).trim();
                if (prefix.indexOf('[') >= 0 && !(prefix.startsWith("\"") && prefix.endsWith("\""))) {
                    throw new InternalParseException(line, col,
                            "Unsupported syntax: entity aliases are not supported");
                }
                String name = parseSingleEntityName(prefix, line, col);
                EntityBuilder eb = ensureEntity(name, line, col);
                openBlock = eb;
                openBlockLine = line;
                openBlockColumn = col;
                return;
            }
            ScannedName left = scanName(text, 0, line, col, false);
            if (left == null) {
                throw new InternalParseException(line, col, "Invalid ER diagram statement");
            }
            int p = left.next;
            while (p < text.length() && Character.isWhitespace(text.charAt(p))) {
                p++;
            }
            if (p >= text.length()) {
                validateEntityName(left.name, left.quoted, line, col);
                ensureEntity(left.name, line, col);
                return;
            }
            validateEntityName(left.name, left.quoted, line, col);
            int opStart = p;
            while (p < text.length() && !Character.isWhitespace(text.charAt(p))) {
                p++;
            }
            String opToken = text.substring(opStart, p);
            RelationOp op = parseRelationOp(opToken, text, line, col);
            ScannedName right = scanName(text, p, line, col, true);
            if (right == null) {
                throw new InternalParseException(line, col, "Relationship is missing a target entity");
            }
            validateEntityName(right.name, right.quoted, line, col);
            int q = right.next;
            while (q < text.length() && Character.isWhitespace(text.charAt(q))) {
                q++;
            }
            String label = null;
            if (q < text.length()) {
                if (text.charAt(q) != ':') {
                    throw new InternalParseException(line, col, "Unexpected text after relationship target");
                }
                if (text.startsWith(":::", q)) {
                    throw new InternalParseException(line, col,
                            "Unsupported syntax: entity styles with ::: are not supported");
                }
                String rawLabel = text.substring(q + 1).trim();
                if (rawLabel.startsWith("\"")) {
                    if (rawLabel.length() < 2 || !rawLabel.endsWith("\"")) {
                        throw new InternalParseException(line, col, "Unterminated relationship label");
                    }
                    rawLabel = rawLabel.substring(1, rawLabel.length() - 1);
                }
                if (rawLabel.indexOf('`') >= 0) {
                    throw new InternalParseException(line, col,
                            "Unsupported syntax: Markdown formatting in relationship labels is not supported");
                }
                label = rawLabel.isEmpty() ? null : rawLabel;
            }
            if (left.name.equals(right.name)) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: self relations are not supported");
            }
            ensureEntity(left.name, line, col);
            ensureEntity(right.name, line, col);
            if (relationships.size() >= Limits.MAX_ER_RELATIONSHIPS) {
                throw new MermaidRenderException("ER diagram exceeds maximum relationship count of "
                        + Limits.MAX_ER_RELATIONSHIPS);
            }
            relationships.add(new ErRelationship(relationships.size(), left.name, right.name, op.left(), op.right(),
                    op.identifying(), label, line, col));
        }

        private void processAttribute(int line, int col, String text) {
            if (text.equals("}")) {
                openBlock = null;
                return;
            }
            if (text.startsWith("}")) {
                throw new InternalParseException(line, col, "Unexpected text after '}'");
            }
            String before = text;
            String comment = null;
            int quote = text.indexOf('"');
            if (quote >= 0) {
                if (!text.endsWith("\"")) {
                    throw new InternalParseException(line, col, "Unterminated attribute comment");
                }
                int last = text.length() - 1;
                if (quote == last) {
                    throw new InternalParseException(line, col, "Unterminated attribute comment");
                }
                String inside = text.substring(quote + 1, last);
                if (inside.indexOf('"') >= 0) {
                    throw new InternalParseException(line, col, "Attribute comment cannot contain double quotes");
                }
                before = text.substring(0, quote).trim();
                comment = inside.isBlank() ? null : inside;
                if (before.isEmpty()) {
                    throw new InternalParseException(line, col, "Attribute requires a type and a name");
                }
            }
            if (before.indexOf('`') >= 0) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: Markdown formatting in attributes is not supported");
            }
            Matcher m = TOKEN.matcher(before);
            List<int[]> spans = new ArrayList<>();
            while (m.find()) {
                spans.add(new int[] {m.start(), m.end()});
            }
            if (spans.size() < 2) {
                throw new InternalParseException(line, col, "Attribute requires a type and a name");
            }
            String type = before.substring(spans.get(0)[0], spans.get(0)[1]);
            String name = before.substring(spans.get(1)[0], spans.get(1)[1]);
            if (!isValidAttributeIdentifier(type)) {
                throw new InternalParseException(line, col, "Invalid attribute type: " + type);
            }
            if (!isValidAttributeIdentifier(name)) {
                throw new InternalParseException(line, col, "Invalid attribute name: " + name);
            }
            String keyText = before.substring(spans.get(1)[1]).trim();
            List<String> keys = parseKeys(keyText, line, col);
            openBlock.attributes.add(new ErAttribute(type, name, keys, comment));
        }

        private List<String> parseKeys(String keyText, int line, int col) {
            if (keyText.isEmpty()) {
                return List.of();
            }
            List<String> keys = new ArrayList<>();
            if (keyText.indexOf(',') >= 0) {
                String[] parts = keyText.split(",", -1);
                for (String part : parts) {
                    String key = part.trim();
                    if (!isValidKey(key)) {
                        throw new InternalParseException(line, col,
                                "Invalid attribute key: " + (key.isEmpty() ? keyText : key));
                    }
                    keys.add(key);
                }
            } else {
                if (!isValidKey(keyText)) {
                    throw new InternalParseException(line, col, "Invalid attribute key: " + keyText);
                }
                keys.add(keyText);
            }
            return keys;
        }

        private RelationOp parseRelationOp(String opToken, String wholeLine, int line, int col) {
            if (opToken.length() == 6) {
                String left = opToken.substring(0, 2);
                String middle = opToken.substring(2, 4);
                String right = opToken.substring(4, 6);
                ErCardinality leftCard = cardinality(left);
                ErCardinality rightCard = cardinality(right);
                if (leftCard != null && rightCard != null && (middle.equals("--") || middle.equals(".."))) {
                    return new RelationOp(leftCard, rightCard, middle.equals("--"));
                }
            }
            String lower = wholeLine.toLowerCase(Locale.ROOT);
            if (lower.matches(".*\\bto\\b.*")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: 'to' / 'optionally to' relationship keywords are not supported");
            }
            boolean lettersOnly = !opToken.isEmpty();
            for (int i = 0; i < opToken.length(); i++) {
                if (!Character.isLetter(opToken.charAt(i))) {
                    lettersOnly = false;
                    break;
                }
            }
            if (lettersOnly || opToken.indexOf('+') >= 0 || opToken.indexOf('(') >= 0) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: cardinality word or symbolic aliases are not supported");
            }
            throw new InternalParseException(line, col, "Invalid relationship operator: " + opToken);
        }

        ErModel finishModel() {
            if (openBlock != null) {
                throw new InternalParseException(openBlockLine, openBlockColumn, "Unclosed entity block");
            }
            if (entities.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "ER diagram has no entities");
            }
            List<ErEntity> defs = new ArrayList<>(entities.size());
            for (EntityBuilder eb : entities.values()) {
                defs.add(new ErEntity(eb.id, eb.attributes, eb.line, eb.column));
            }
            return new ErModel(direction, defs, relationships);
        }
    }

    private static ScannedName scanName(String text, int pos, int line, int colBase, boolean stopAtColon) {
        int i = pos;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        if (i >= text.length()) {
            return null;
        }
        if (text.charAt(i) == '"') {
            int close = text.indexOf('"', i + 1);
            if (close < 0) {
                throw new InternalParseException(line, colBase + i, "Unterminated quoted entity name");
            }
            String name = text.substring(i + 1, close);
            if (name.isEmpty()) {
                throw new InternalParseException(line, colBase + i, "Entity name is empty");
            }
            int after = close + 1;
            if (after < text.length()) {
                char c = text.charAt(after);
                if (!Character.isWhitespace(c) && !(stopAtColon && c == ':')) {
                    throw new InternalParseException(line, colBase + after,
                            "Unexpected text after quoted entity name");
                }
            }
            return new ScannedName(name, after, true);
        }
        int start = i;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))
                && !(stopAtColon && text.charAt(i) == ':')) {
            i++;
        }
        return new ScannedName(text.substring(start, i), i, false);
    }

    private static String parseSingleEntityName(String text, int line, int col) {
        if (text.isEmpty()) {
            throw new InternalParseException(line, col, "Entity block requires an entity name");
        }
        ScannedName sn = scanName(text, 0, line, col, false);
        if (sn == null) {
            throw new InternalParseException(line, col, "Invalid entity declaration: " + text);
        }
        int p = sn.next;
        while (p < text.length() && Character.isWhitespace(text.charAt(p))) {
            p++;
        }
        if (p < text.length()) {
            throw new InternalParseException(line, col, "Invalid entity declaration: " + text);
        }
        validateEntityName(sn.name, sn.quoted, line, col);
        return sn.name;
    }

    private static void validateEntityName(String name, boolean quoted, int line, int col) {
        if (name.isEmpty()) {
            throw new InternalParseException(line, col, "Entity name is empty");
        }
        if (!quoted) {
            if (name.indexOf('[') >= 0 || name.indexOf(']') >= 0) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: entity aliases are not supported");
            }
            if (name.contains(":::")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: entity styles with ::: are not supported");
            }
            if (name.indexOf('`') >= 0) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: Markdown formatting is not supported");
            }
            if (!isBareEntityName(name)) {
                throw new InternalParseException(line, col, "Invalid entity name: " + name);
            }
        } else {
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                if (c < 0x20 || c == 0x7f) {
                    throw new InternalParseException(line, col, "Invalid entity name");
                }
            }
        }
    }

    private static boolean isBareEntityName(String name) {
        if (name.isEmpty()) {
            return false;
        }
        for (int i = 0; i < name.length(); ) {
            int cp = name.codePointAt(i);
            if (!(Character.isLetterOrDigit(cp) || cp == '_' || cp == '-' || cp >= 0x80)) {
                return false;
            }
            i += Character.charCount(cp);
        }
        return true;
    }

    private static boolean isValidAttributeIdentifier(String text) {
        if (text.isEmpty()) {
            return false;
        }
        char first = text.charAt(0);
        if (!((first >= 'A' && first <= 'Z') || (first >= 'a' && first <= 'z'))) {
            return false;
        }
        int paren = 0;
        int bracket = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '-') {
                continue;
            }
            if (c == '(') {
                if (paren > 0 || bracket > 0) {
                    return false;
                }
                paren++;
            } else if (c == ')') {
                if (paren == 0) {
                    return false;
                }
                paren--;
            } else if (c == '[') {
                if (bracket > 0 || paren > 0) {
                    return false;
                }
                bracket++;
            } else if (c == ']') {
                if (bracket == 0) {
                    return false;
                }
                bracket--;
            } else if (c == '?') {
                if (i != text.length() - 1 || paren > 0 || bracket > 0) {
                    return false;
                }
            } else {
                return false;
            }
        }
        return paren == 0 && bracket == 0;
    }

    private static ErCardinality cardinality(String marker) {
        return switch (marker) {
            case "|o", "o|" -> ErCardinality.ZERO_OR_ONE;
            case "||" -> ErCardinality.ONE;
            case "}o", "o{" -> ErCardinality.ZERO_OR_MANY;
            case "}|", "|{" -> ErCardinality.ONE_OR_MANY;
            default -> null;
        };
    }

    private static boolean isValidKey(String key) {
        return key.equals("PK") || key.equals("FK") || key.equals("UK");
    }
}
