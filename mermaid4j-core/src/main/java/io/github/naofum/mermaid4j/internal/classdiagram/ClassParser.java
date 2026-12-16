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
package io.github.naofum.mermaid4j.internal.classdiagram;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.layout.LayoutDirection;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;
import io.github.naofum.mermaid4j.internal.text.PlainText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * classDiagram のパーサー。
 */
public final class ClassParser {

    private static final Pattern CLASS_ID = Pattern.compile(
            "[A-Za-z_\\u0080-\\uFFFF][A-Za-z0-9_.$~\\-\\u0080-\\uFFFF]*");
    private static final Pattern ANNOTATION_LINE = Pattern.compile("^<<([^<>]+)>>\\s*(.*)$");
    private static final String[] MARKERS = {"", "<|", "|>", "*", "o", "<", ">"};
    private static final List<RelOp> REL_OPS = buildRelOps();

    private ClassParser() {
    }

    private record RelOp(String token, ClassMarker leftMarker, ClassMarker rightMarker, boolean dashed) {
    }

    private static List<RelOp> buildRelOps() {
        List<RelOp> list = new ArrayList<>();
        for (String left : MARKERS) {
            for (String link : new String[] {"--", ".."}) {
                for (String right : MARKERS) {
                    list.add(new RelOp(left + link + right, marker(left), marker(right), link.equals("..")));
                }
            }
        }
        list.sort(Comparator.comparingInt((RelOp o) -> -o.token().length()).thenComparing(RelOp::token));
        return List.copyOf(list);
    }

    private static ClassMarker marker(String token) {
        return switch (token) {
            case "<|", "|>" -> ClassMarker.TRIANGLE_HOLLOW;
            case "*" -> ClassMarker.DIAMOND_FILLED;
            case "o" -> ClassMarker.DIAMOND_HOLLOW;
            case "<", ">" -> ClassMarker.ARROW_OPEN;
            default -> ClassMarker.NONE;
        };
    }

    /**
     * 入力を解析する。
     */
    public static ClassModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Class diagram has no classes");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !(toks[0].equalsIgnoreCase("classDiagram")
                || toks[0].equalsIgnoreCase("classDiagram-v2"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'classDiagram'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after classDiagram: " + toks[1]);
        }
        State st = new State(ctx, header.number());
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            SourceLine line = lines.get(i);
            ctx.checkDeadline();
            String raw = line.text();
            String text = raw.trim();
            if (text.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            st.process(line.number(), col, text);
        }
        return st.finish();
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

    private static boolean isValidClassId(String id) {
        return id != null && CLASS_ID.matcher(id).matches() && !id.contains("--") && !id.contains("..");
    }

    private static int indexOutsideQuotes(String text, char target, int from) {
        boolean quote = false;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                quote = !quote;
            } else if (!quote && c == target) {
                return i;
            }
        }
        return -1;
    }

    private static final class ClassBuilder {
        final String id;
        final int line;
        final int column;
        String stereotype;
        final List<ClassMember> attributes = new ArrayList<>();
        final List<ClassMember> methods = new ArrayList<>();

        ClassBuilder(String id, int line, int column) {
            this.id = id;
            this.line = line;
            this.column = column;
        }
    }

    private static final class State {
        private final RenderContext ctx;
        private final int headerLine;
        private final LinkedHashMap<String, ClassBuilder> classes = new LinkedHashMap<>();
        private final List<ClassRelation> relations = new ArrayList<>();
        private LayoutDirection direction = LayoutDirection.TB;
        private ClassBuilder currentClass;
        private int openLine;
        private int openColumn;

        State(RenderContext ctx, int headerLine) {
            this.ctx = ctx;
            this.headerLine = headerLine;
        }

        void process(int line, int col, String text) {
            if (currentClass != null) {
                processInsideBody(line, col, text);
                return;
            }
            if (isKeywordOrStarts(text, "direction")) {
                String rest = text.substring("direction".length()).trim();
                LayoutDirection dir = parseDirection(rest);
                if (dir == null) {
                    throw new InternalParseException(line, col, "Unknown direction: " + rest);
                }
                direction = dir;
                return;
            }
            if (isKeywordOrStarts(text, "class")) {
                handleClass(line, col, text.substring("class".length()).trim());
                return;
            }
            if (isKeywordOrStarts(text, "namespace") || isKeywordOrStarts(text, "note")
                    || isKeywordOrStarts(text, "cssClass") || isKeywordOrStarts(text, "style")
                    || isKeywordOrStarts(text, "classDef") || isKeywordOrStarts(text, "link")
                    || isKeywordOrStarts(text, "click") || isKeywordOrStarts(text, "callback")
                    || isKeywordOrStarts(text, "accTitle") || isKeywordOrStarts(text, "accDescr")) {
                String kw = firstWord(text);
                throw new InternalParseException(line, col, "Unsupported syntax: " + kw + " is not supported");
            }
            if (text.contains(":::")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: class styles with ::: are not supported");
            }
            if (text.startsWith("<<")) {
                Matcher m = ANNOTATION_LINE.matcher(text);
                if (!m.matches() || m.group(1).trim().isEmpty() || m.group(2).trim().isEmpty()) {
                    throw new InternalParseException(line, col,
                            "Annotation line requires <<annotation>> and a class name");
                }
                String annotation = m.group(1).trim();
                String className = m.group(2).trim();
                if (!isValidClassId(className)) {
                    throw new InternalParseException(line, col, "Invalid class name: " + className);
                }
                ClassBuilder cb = getOrCreate(className, line, col);
                cb.stereotype = annotation;
                return;
            }
            FoundRelation fr = findRelation(text);
            if (fr != null) {
                parseRelation(line, col, text, fr);
                return;
            }
            int colon = indexOutsideQuotes(text, ':', 0);
            if (colon > 0) {
                String className = text.substring(0, colon).trim();
                String member = text.substring(colon + 1).trim();
                if (!isValidClassId(className)) {
                    throw new InternalParseException(line, col, "Invalid class name: " + className);
                }
                ClassBuilder cb = getOrCreate(className, line, col);
                addMember(cb, member, line, col);
                return;
            }
            throw new InternalParseException(line, col, "Invalid class diagram statement");
        }

        private void processInsideBody(int line, int col, String text) {
            if (text.contains(":::")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: class styles with ::: are not supported");
            }
            if (text.startsWith("}")) {
                String after = text.substring(1).trim();
                if (!after.isEmpty()) {
                    throw new InternalParseException(line, col, "Unexpected text after '}'");
                }
                currentClass = null;
                return;
            }
            if (text.contains("}")) {
                if (!text.endsWith("}")) {
                    throw new InternalParseException(line, col, "Unexpected '}' in class body");
                }
                String content = text.substring(0, text.length() - 1).trim();
                if (!content.isEmpty()) {
                    if (content.startsWith("<<")) {
                        applyBodyAnnotation(content, line, col);
                    } else {
                        addMember(currentClass, content, line, col);
                    }
                }
                currentClass = null;
                return;
            }
            if (text.startsWith("<<")) {
                applyBodyAnnotation(text, line, col);
                return;
            }
            addMember(currentClass, text, line, col);
        }

        private void applyBodyAnnotation(String text, int line, int col) {
            Matcher m = ANNOTATION_LINE.matcher(text);
            if (!m.matches() || m.group(1).trim().isEmpty() || !m.group(2).trim().isEmpty()) {
                throw new InternalParseException(line, col, "Invalid annotation line inside class body");
            }
            currentClass.stereotype = m.group(1).trim();
        }

        private void handleClass(int line, int col, String rest) {
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, "class requires a class name");
            }
            int brace = rest.indexOf('{');
            if (brace >= 0) {
                String namePart = rest.substring(0, brace).trim();
                if (namePart.contains("[") || namePart.startsWith("\"")) {
                    throw new InternalParseException(line, col, "Unsupported syntax: class aliases are not supported");
                }
                if (!isValidClassId(namePart)) {
                    throw new InternalParseException(line, col, "Invalid class name: " + namePart);
                }
                String after = rest.substring(brace + 1).trim();
                ClassBuilder cb = getOrCreate(namePart, line, col);
                if (after.endsWith("}")) {
                    String content = after.substring(0, after.length() - 1).trim();
                    if (!content.isEmpty()) {
                        if (content.contains("{")) {
                            throw new InternalParseException(line, col, "Invalid inline class body");
                        }
                        if (content.startsWith("<<")) {
                            currentClass = cb;
                            applyBodyAnnotation(content, line, col);
                            currentClass = null;
                        } else {
                            addMember(cb, content, line, col);
                        }
                    }
                } else if (after.isEmpty()) {
                    currentClass = cb;
                    openLine = line;
                    openColumn = col;
                } else {
                    throw new InternalParseException(line, col, "Unexpected text after '{' in class declaration");
                }
                return;
            }
            String name = rest;
            if (name.contains("[") || name.startsWith("\"")) {
                throw new InternalParseException(line, col, "Unsupported syntax: class aliases are not supported");
            }
            if (name.chars().anyMatch(Character::isWhitespace)) {
                throw new InternalParseException(line, col, "Invalid class declaration: " + rest);
            }
            if (!isValidClassId(name)) {
                throw new InternalParseException(line, col, "Invalid class name: " + name);
            }
            getOrCreate(name, line, col);
        }

        private ClassBuilder getOrCreate(String id, int line, int col) {
            ClassBuilder existing = classes.get(id);
            if (existing != null) {
                return existing;
            }
            if (classes.size() >= Limits.MAX_CLASSES) {
                throw new MermaidRenderException("Class diagram exceeds maximum class count of " + Limits.MAX_CLASSES);
            }
            ClassBuilder cb = new ClassBuilder(id, line, col);
            classes.put(id, cb);
            return cb;
        }

        private void addMember(ClassBuilder cb, String raw, int line, int col) {
            String member = PlainText.singleLine(raw);
            if (member.isEmpty()) {
                throw new InternalParseException(line, col, "Member text is empty");
            }
            char visibility = 0;
            char first = member.charAt(0);
            if (first == '+' || first == '-' || first == '#' || first == '~') {
                visibility = first;
                member = member.substring(1).trim();
                if (member.isEmpty()) {
                    throw new InternalParseException(line, col, "Member text is empty");
                }
            }
            boolean method = member.indexOf('(') >= 0;
            ClassMember cm = new ClassMember(visibility, member, method);
            if (method) {
                cb.methods.add(cm);
            } else {
                cb.attributes.add(cm);
            }
        }

        private FoundRelation findRelation(String text) {
            boolean quote = false;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '"') {
                    quote = !quote;
                    continue;
                }
                if (quote) {
                    continue;
                }
                for (RelOp op : REL_OPS) {
                    if (text.startsWith(op.token(), i)) {
                        if (i == 0) {
                            return null;
                        }
                        return new FoundRelation(i, op);
                    }
                }
            }
            return null;
        }

        private void parseRelation(int line, int col, String text, FoundRelation fr) {
            RelOp op = fr.op();
            int opStart = fr.index();
            String leftRaw = text.substring(0, opStart).trim();
            String rightAndLabel = text.substring(opStart + op.token().length()).trim();
            if (leftRaw.isEmpty()) {
                throw new InternalParseException(line, col, "Relation is missing a left class");
            }
            if (leftRaw.contains("()") || rightAndLabel.contains("()")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: lollipop relations are not supported");
            }
            // 左クラスと左多重度
            String leftName;
            String leftMult = null;
            if (leftRaw.endsWith("\"")) {
                int q = leftRaw.lastIndexOf('"', leftRaw.length() - 2);
                if (q < 0) {
                    throw new InternalParseException(line, col, "Unterminated left multiplicity");
                }
                leftName = leftRaw.substring(0, q).trim();
                leftMult = leftRaw.substring(q + 1, leftRaw.length() - 1).trim();
                if (leftName.isEmpty() || leftName.contains("\"")) {
                    throw new InternalParseException(line, col, "Invalid left class in relation");
                }
            } else {
                leftName = leftRaw;
            }
            // 右側をラベルと分離
            int colon = indexOutsideQuotes(rightAndLabel, ':', 0);
            String rightRaw;
            String label = null;
            if (colon >= 0) {
                rightRaw = rightAndLabel.substring(0, colon).trim();
                String l = rightAndLabel.substring(colon + 1).trim();
                label = l.isEmpty() ? null : l;
            } else {
                rightRaw = rightAndLabel;
            }
            if (rightRaw.isEmpty()) {
                throw new InternalParseException(line, col, "Relation is missing a right class");
            }
            String rightName;
            String rightMult = null;
            if (rightRaw.startsWith("\"")) {
                int q = rightRaw.indexOf('"', 1);
                if (q < 0) {
                    throw new InternalParseException(line, col, "Unterminated right multiplicity");
                }
                rightMult = rightRaw.substring(1, q).trim();
                rightName = rightRaw.substring(q + 1).trim();
                if (rightName.isEmpty() || rightName.contains("\"")) {
                    throw new InternalParseException(line, col, "Invalid right class in relation");
                }
            } else {
                rightName = rightRaw;
            }
            if (!isValidClassId(leftName)) {
                throw new InternalParseException(line, col, "Invalid class name in relation: " + leftName);
            }
            if (!isValidClassId(rightName)) {
                throw new InternalParseException(line, col, "Invalid class name in relation: " + rightName);
            }
            if (leftName.equals(rightName)) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: self relations are not supported");
            }
            if (label != null && label.indexOf('`') >= 0) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: Markdown formatting in relation labels is not supported");
            }
            if (relations.size() >= Limits.MAX_CLASS_RELATIONS) {
                throw new MermaidRenderException("Class diagram exceeds maximum relation count of "
                        + Limits.MAX_CLASS_RELATIONS);
            }
            getOrCreate(leftName, line, col);
            getOrCreate(rightName, line, col);
            relations.add(new ClassRelation(relations.size(), leftName, rightName, op.leftMarker(), op.rightMarker(),
                    op.dashed(), leftMult == null || leftMult.isEmpty() ? null : leftMult,
                    rightMult == null || rightMult.isEmpty() ? null : rightMult, label, line, col));
        }

        ClassModel finish() {
            if (currentClass != null) {
                throw new InternalParseException(openLine, openColumn,
                        "Unclosed class body for " + currentClass.id);
            }
            if (classes.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "Class diagram has no classes");
            }
            List<ClassDef> defs = new ArrayList<>();
            for (ClassBuilder b : classes.values()) {
                defs.add(new ClassDef(b.id, b.stereotype, b.attributes, b.methods, b.line, b.column));
            }
            return new ClassModel(direction, defs, relations);
        }

        private record FoundRelation(int index, RelOp op) {
        }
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

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }
}
