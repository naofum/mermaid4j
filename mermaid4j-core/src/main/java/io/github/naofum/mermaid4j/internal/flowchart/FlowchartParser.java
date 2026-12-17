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

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;
import io.github.naofum.mermaid4j.internal.style.StyleOverrides;
import io.github.naofum.mermaid4j.internal.style.StyleParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Flowchart / graph のパーサー。
 */
public final class FlowchartParser {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_\\u0080-\\uFFFF][A-Za-z0-9_.\\-\\u0080-\\uFFFF]*");
    private static final Pattern CLASS_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_-]*");
    private static final Pattern EDGE_ID = Pattern.compile("[A-Za-z_][A-Za-z0-9_-]*");
    private static final int MAX_MIN_LENGTH = 10;

    private FlowchartParser() {
    }

    /**
     * 入力からフローチャートモデルを構築する。
     */
    public static FlowchartModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Flowchart has no nodes");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        if (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] headerTokens = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        String headerKeyword = headerTokens.length > 0 ? headerTokens[0] : "";
        if (!(headerKeyword.equalsIgnoreCase("flowchart") || headerKeyword.equalsIgnoreCase("graph"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'flowchart' or 'graph'");
        }
        Direction direction = Direction.TB;
        if (headerTokens.length > 2) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after flowchart direction: " + headerTokens[2]);
        }
        if (headerTokens.length == 2) {
            direction = Direction.parse(headerTokens[1]);
            if (direction == null) {
                throw new InternalParseException(header.number(), 1, "Unknown flowchart direction: " + headerTokens[1]);
            }
        }
        if (headerKeyword.equalsIgnoreCase("flowchart-elk")) {
            throw new InternalParseException(header.number(), 1, "Unsupported diagram type: flowchart-elk");
        }
        Builder builder = new Builder(ctx, direction, header.number());
        StatementScanner scanner = new StatementScanner();
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            SourceLine line = lines.get(i);
            ctx.checkDeadline();
            List<Statement> statements = scanner.feed(line.number(), line.text());
            for (Statement st : statements) {
                builder.process(st);
            }
        }
        List<Statement> tail = scanner.finish();
        for (Statement st : tail) {
            builder.process(st);
        }
        return builder.finish();
    }

    private record Statement(int line, int column, String text) {
    }

    private static final class StatementScanner {
        private final StringBuilder current = new StringBuilder();
        private boolean started;
        private int startLine;
        private int startColumn;
        private boolean inQuote;
        private boolean escaped;
        private int round;
        private int square;
        private int curly;

        List<Statement> feed(int lineNumber, String line) {
            List<Statement> out = new ArrayList<>();
            int col = 1;
            int i = 0;
            while (i < line.length()) {
                int cp = line.codePointAt(i);
                int len = Character.charCount(cp);
                if (inQuote) {
                    current.appendCodePoint(cp);
                    if (escaped) {
                        escaped = false;
                    } else if (cp == '\\') {
                        escaped = true;
                    } else if (cp == '"') {
                        inQuote = false;
                    }
                } else {
                    if (cp == '"' ) {
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        inQuote = true;
                        current.appendCodePoint(cp);
                    } else if (cp == '(') {
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        round++;
                        current.appendCodePoint(cp);
                    } else if (cp == ')') {
                        if (round > 0) {
                            round--;
                        }
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        current.appendCodePoint(cp);
                    } else if (cp == '[') {
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        square++;
                        current.appendCodePoint(cp);
                    } else if (cp == ']') {
                        if (square > 0) {
                            square--;
                        }
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        current.appendCodePoint(cp);
                    } else if (cp == '{') {
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        curly++;
                        current.appendCodePoint(cp);
                    } else if (cp == '}') {
                        if (curly > 0) {
                            curly--;
                        }
                        if (!started) {
                            started = true;
                            startLine = lineNumber;
                            startColumn = col;
                        }
                        current.appendCodePoint(cp);
                    } else if (cp == ';' && round == 0 && square == 0 && curly == 0
                            && !endsWithEntityCode(current)) {
                        flush(out);
                    } else {
                        if (!started) {
                            if (!Character.isWhitespace(cp)) {
                                started = true;
                                startLine = lineNumber;
                                startColumn = col;
                                current.appendCodePoint(cp);
                            }
                        } else {
                            current.appendCodePoint(cp);
                        }
                    }
                }
                i += len;
                col++;
            }
            if (inQuote || round > 0 || square > 0 || curly > 0) {
                current.append('\n');
                escaped = false;
            } else {
                flush(out);
            }
            return out;
        }

        private static boolean endsWithEntityCode(StringBuilder sb) {
            int i = sb.length() - 1;
            if (i < 0 || !isAsciiAlnum(sb.charAt(i))) {
                return false;
            }
            while (i >= 0 && isAsciiAlnum(sb.charAt(i))) {
                i--;
            }
            return i >= 0 && sb.charAt(i) == '#';
        }

        private static boolean isAsciiAlnum(char c) {
            return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
        }

        List<Statement> finish() {
            List<Statement> out = new ArrayList<>();
            if (inQuote || round > 0 || square > 0 || curly > 0) {
                throw new InternalParseException(Math.max(1, startLine), Math.max(1, startColumn),
                        "Unterminated quoted label or bracket");
            }
            flush(out);
            return out;
        }

        private void flush(List<Statement> out) {
            if (!started) {
                return;
            }
            String text = current.toString().trim();
            if (!text.isEmpty()) {
                out.add(new Statement(startLine, startColumn, text));
            }
            current.setLength(0);
            started = false;
            inQuote = false;
            escaped = false;
            round = 0;
            square = 0;
            curly = 0;
        }
    }

    private record ClassApplication(List<String> targetIds, String className, int line, int column) {
    }

    private record StyleApplication(String targetId, String props, int line, int column) {
    }

    private record LinkStyleApplication(List<String> targets, boolean isDefault, StyleOverrides overrides,
                                        int line, int column) {
    }

    private record EdgeSpec(EdgeStyle style, String label, int minLength, String id) {
        EdgeSpec(EdgeStyle style, String label) {
            this(style, label, 1, null);
        }
    }

    private static final class Builder {
        private final RenderContext ctx;
        private final List<RenderWarning> warnings;
        private final Direction direction;
        private final int headerLine;
        private final LinkedHashMap<String, FlowNode> nodes = new LinkedHashMap<>();
        private final List<FlowEdge> edges = new ArrayList<>();
        private final LinkedHashMap<String, Integer> edgeIdToIndex = new LinkedHashMap<>();
        private final LinkedHashMap<String, FlowSubgraph> subgraphs = new LinkedHashMap<>();
        private final List<FlowSubgraph> subgraphStack = new ArrayList<>();
        private final LinkedHashMap<String, StyleOverrides> classDefs = new LinkedHashMap<>();
        private final List<ClassApplication> classApps = new ArrayList<>();
        private final List<StyleApplication> styleApps = new ArrayList<>();
        private final List<LinkStyleApplication> linkApps = new ArrayList<>();
        private String accTitle;
        private String accDescr;

        Builder(RenderContext ctx, Direction direction, int headerLine) {
            this.ctx = ctx;
            this.warnings = ctx.warnings();
            this.direction = direction;
            this.headerLine = headerLine;
        }

        private FlowSubgraph currentSubgraph() {
            return subgraphStack.isEmpty() ? null : subgraphStack.get(subgraphStack.size() - 1);
        }

        private String currentSubgraphId() {
            FlowSubgraph sg = currentSubgraph();
            return sg == null ? null : sg.id();
        }

        void process(Statement st) {
            String text = st.text();
            if (text.equals("end")) {
                if (subgraphStack.isEmpty()) {
                    throw new InternalParseException(st.line(), st.column(), "Unexpected 'end' without a subgraph");
                }
                subgraphStack.remove(subgraphStack.size() - 1);
                return;
            }
            if (startsKeyword(text, "subgraph")) {
                handleSubgraph(st);
            } else if (isKeywordOrStarts(text, "direction")) {
                handleDirection(st);
            } else if (isAccKeyword(text, "accTitle")) {
                handleAcc(st, "accTitle", true);
            } else if (isAccKeyword(text, "accDescr")) {
                handleAcc(st, "accDescr", false);
            } else if (startsKeyword(text, "click") || startsKeyword(text, "href") || startsKeyword(text, "call")) {
                warnings.add(new RenderWarning(WarningCodes.DIRECTIVE_IGNORED, st.line(), st.column(),
                        "Interactive link directives are ignored"));
            } else if (startsKeyword(text, "classDef")) {
                handleClassDef(st);
            } else if (startsKeyword(text, "class")) {
                handleClass(st);
            } else if (startsKeyword(text, "style")) {
                handleStyle(st);
            } else if (startsKeyword(text, "linkStyle")) {
                handleLinkStyle(st);
            } else {
                new ExprParser(st).parse();
            }
            ctx.checkDeadline();
        }

        private static boolean startsKeyword(String text, String keyword) {
            if (text.length() <= keyword.length()) {
                return false;
            }
            if (!text.regionMatches(true, 0, keyword, 0, keyword.length())) {
                return false;
            }
            char c = text.charAt(keyword.length());
            return Character.isWhitespace(c);
        }

        private static boolean isKeywordOrStarts(String text, String keyword) {
            return text.equalsIgnoreCase(keyword) || startsKeyword(text, keyword);
        }

        private static boolean isAccKeyword(String text, String keyword) {
            if (!text.regionMatches(true, 0, keyword, 0, keyword.length())) {
                return false;
            }
            if (text.length() == keyword.length()) {
                return true;
            }
            char c = text.charAt(keyword.length());
            return c == ':' || Character.isWhitespace(c);
        }

        private void handleAcc(Statement st, String keyword, boolean title) {
            String rest = st.text().substring(keyword.length()).trim();
            if (rest.startsWith(":")) {
                rest = rest.substring(1).trim();
            }
            String value;
            if (rest.startsWith("{") && rest.endsWith("}")) {
                value = rest.substring(1, rest.length() - 1).trim();
            } else {
                value = rest;
            }
            if (value.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), keyword + " requires text");
            }
            if (title) {
                accTitle = value;
            } else {
                accDescr = value;
            }
        }

        private String restAfterKeyword(Statement st, String keyword) {
            String t = st.text().substring(keyword.length()).trim();
            return t;
        }

        private void handleSubgraph(Statement st) {
            String rest = restAfterKeyword(st, "subgraph");
            if (rest.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "subgraph requires a title or id");
            }
            String id;
            String title;
            int bracket = rest.indexOf('[');
            if (bracket > 0 && rest.endsWith("]")) {
                String idPart = rest.substring(0, bracket).trim();
                String titlePart = rest.substring(bracket + 1, rest.length() - 1).trim();
                if (!ID.matcher(idPart).matches() || titlePart.isEmpty()) {
                    throw new InternalParseException(st.line(), st.column(), "Invalid subgraph declaration");
                }
                id = idPart;
                title = stripOuterQuotes(titlePart);
            } else if (ID.matcher(rest).matches() && !rest.contains(" ")) {
                id = rest;
                title = rest;
            } else {
                id = "__sg_" + subgraphs.size();
                title = rest;
            }
            if (nodes.containsKey(id) || subgraphs.containsKey(id)) {
                throw new InternalParseException(st.line(), st.column(), "Duplicate subgraph id: " + id);
            }
            String parentId = subgraphStack.isEmpty() ? null : subgraphStack.get(subgraphStack.size() - 1).id();
            FlowSubgraph sg = new FlowSubgraph(id, title, subgraphs.size(), st.line(), st.column(), parentId);
            subgraphs.put(id, sg);
            subgraphStack.add(sg);
        }

        private void handleDirection(Statement st) {
            FlowSubgraph sg = currentSubgraph();
            if (sg == null) {
                throw new InternalParseException(st.line(), st.column(),
                        "direction is only allowed inside a subgraph");
            }
            String rest = st.text().substring("direction".length()).trim();
            if (rest.isEmpty() || rest.indexOf(' ') >= 0 || rest.indexOf('\t') >= 0) {
                throw new InternalParseException(st.line(), st.column(), "Invalid direction: " + rest);
            }
            Direction d = Direction.parse(rest);
            if (d == null) {
                throw new InternalParseException(st.line(), st.column(), "Unknown direction: " + rest);
            }
            sg.setDirection(d);
        }

        private static String stripOuterQuotes(String s) {
            if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
                return s.substring(1, s.length() - 1);
            }
            return s;
        }

        private void handleClassDef(Statement st) {
            String rest = restAfterKeyword(st, "classDef");
            if (rest.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "classDef requires a class name");
            }
            int ws = firstWhitespace(rest);
            String name = ws < 0 ? rest : rest.substring(0, ws);
            String props = ws < 0 ? "" : rest.substring(ws + 1).trim();
            if (!CLASS_NAME.matcher(name).matches()) {
                throw new InternalParseException(st.line(), st.column(), "Invalid class name: " + name);
            }
            classDefs.put(name, StyleParser.parse(props, false, st.line(), st.column(), warnings));
        }

        private void handleClass(Statement st) {
            String rest = restAfterKeyword(st, "class");
            int ws = lastWhitespace(rest);
            if (ws < 0) {
                throw new InternalParseException(st.line(), st.column(), "class requires nodes and a class name");
            }
            String className = rest.substring(ws + 1).trim();
            String nodesPart = rest.substring(0, ws).trim();
            if (!CLASS_NAME.matcher(className).matches() || nodesPart.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "Invalid class statement");
            }
            List<String> ids = new ArrayList<>();
            for (String part : nodesPart.split(",")) {
                String id = part.trim();
                if (id.isEmpty() || !ID.matcher(id).matches()) {
                    throw new InternalParseException(st.line(), st.column(), "Invalid node id in class statement: " + part.trim());
                }
                ids.add(id);
            }
            classApps.add(new ClassApplication(ids, className, st.line(), st.column()));
        }

        private void handleStyle(Statement st) {
            String rest = restAfterKeyword(st, "style");
            int ws = firstWhitespace(rest);
            if (ws < 0) {
                throw new InternalParseException(st.line(), st.column(), "style requires a target and properties");
            }
            String target = rest.substring(0, ws).trim();
            String props = rest.substring(ws + 1).trim();
            if (!ID.matcher(target).matches() || props.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "Invalid style statement");
            }
            styleApps.add(new StyleApplication(target, props, st.line(), st.column()));
        }

        private void handleLinkStyle(Statement st) {
            String rest = restAfterKeyword(st, "linkStyle");
            int ws = firstWhitespace(rest);
            if (ws < 0) {
                throw new InternalParseException(st.line(), st.column(), "linkStyle requires a target and properties");
            }
            String targetsPart = rest.substring(0, ws).trim();
            String props = rest.substring(ws + 1).trim();
            if (props.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "linkStyle requires properties");
            }
            List<String> targetTokens = new ArrayList<>();
            for (String part : targetsPart.split(",", -1)) {
                String token = part.trim();
                if (token.isEmpty()) {
                    throw new InternalParseException(st.line(), st.column(), "Invalid linkStyle target: " + targetsPart);
                }
                targetTokens.add(token);
            }
            boolean isDefault = false;
            if (targetTokens.size() == 1 && targetTokens.get(0).equalsIgnoreCase("default")) {
                isDefault = true;
            } else {
                for (String token : targetTokens) {
                    if (token.equalsIgnoreCase("default")) {
                        throw new InternalParseException(st.line(), st.column(),
                                "linkStyle default cannot be combined with other targets");
                    }
                    if (token.matches("[0-9]+")) {
                        try {
                            Integer.parseInt(token);
                        } catch (NumberFormatException e) {
                            throw new InternalParseException(st.line(), st.column(),
                                    "Invalid linkStyle target: " + token);
                        }
                    } else if (!EDGE_ID.matcher(token).matches()) {
                        throw new InternalParseException(st.line(), st.column(),
                                "Invalid linkStyle target: " + token);
                    }
                }
            }
            StyleOverrides so = StyleParser.parse(props, true, st.line(), st.column(), warnings);
            linkApps.add(new LinkStyleApplication(targetTokens, isDefault, so, st.line(), st.column()));
        }

        private static int firstWhitespace(String text) {
            for (int i = 0; i < text.length(); i++) {
                if (Character.isWhitespace(text.charAt(i))) {
                    return i;
                }
            }
            return -1;
        }

        private static int lastWhitespace(String text) {
            for (int i = text.length() - 1; i >= 0; i--) {
                if (Character.isWhitespace(text.charAt(i))) {
                    return i;
                }
            }
            return -1;
        }

        private FlowNode declareOrUpdate(String id, Shape shape, String label, Statement st) {
            String currentSubgraphId = currentSubgraphId();
            if (subgraphs.containsKey(id)) {
                if (shape != null) {
                    throw new InternalParseException(st.line(), st.column(),
                            "Subgraph id cannot be used as a shaped node: " + id);
                }
                return null;
            }
            FlowNode existing = nodes.get(id);
            if (existing != null) {
                if (shape != null) {
                    existing.update(label, shape);
                }
                // サブグラフ内で参照・宣言されたノードは、そのサブグラフに属する（後の指定が優先）
                if (currentSubgraphId != null && !currentSubgraphId.equals(existing.subgraphId())) {
                    existing.setSubgraphId(currentSubgraphId);
                }
                return existing;
            }
            if (nodes.size() >= Limits.MAX_FLOWCHART_NODES) {
                throw new MermaidRenderException("Flowchart exceeds maximum node count of " + Limits.MAX_FLOWCHART_NODES);
            }
            FlowNode node = new FlowNode(id, nodes.size(), st.line(), st.column(),
                    shape != null ? label : id, shape != null ? shape : Shape.RECT, currentSubgraphId);
            nodes.put(id, node);
            return node;
        }

        private final class ExprParser {
            private final Statement st;
            private final String s;
            private int pos;

            ExprParser(Statement st) {
                this.st = st;
                this.s = st.text();
            }

            void parse() {
                skipWs();
                List<String> sources = parseNodeGroup();
                while (true) {
                    skipWs();
                    if (pos >= s.length()) {
                        break;
                    }
                    EdgeSpec edge = parseEdge();
                    skipWs();
                    List<String> targets = parseNodeGroup();
                    for (String from : sources) {
                        for (String to : targets) {
                            if (edges.size() >= Limits.MAX_FLOWCHART_EDGES) {
                                throw new MermaidRenderException("Flowchart exceeds maximum edge count of "
                                        + Limits.MAX_FLOWCHART_EDGES);
                            }
                            if (edge.id() != null) {
                                if (edgeIdToIndex.containsKey(edge.id()) || nodes.containsKey(edge.id())
                                        || subgraphs.containsKey(edge.id())) {
                                    throw error("Duplicate or conflicting edge id: " + edge.id());
                                }
                                edgeIdToIndex.put(edge.id(), edges.size());
                            }
                            edges.add(new FlowEdge(edges.size(), edge.id(), from, to, edge.style(), edge.minLength(),
                                    edge.label(), st.line(), st.column()));
                        }
                    }
                    sources = targets;
                }
            }

            private List<String> parseNodeGroup() {
                List<String> ids = new ArrayList<>();
                while (true) {
                    skipWs();
                    ids.add(parseNodeRef());
                    skipWs();
                    if (peek('&')) {
                        pos++;
                    } else {
                        break;
                    }
                }
                return ids;
            }

            private String parseNodeRef() {
                skipWs();
                String id = parseId();
                if (id.isEmpty()) {
                    throw error("Expected node id");
                }
                int afterId = pos;
                skipWs();
                Shape shape = null;
                String label = null;
                if (pos < s.length() && isShapeStart(s.charAt(pos))) {
                    ShapeSpec spec = parseShape();
                    shape = spec.shape();
                    label = spec.label();
                } else {
                    pos = afterId;
                }
                int afterShape = pos;
                skipWs();
                if (s.startsWith(":::", pos)) {
                    pos += 3;
                    int start = pos;
                    while (pos < s.length() && isClassNameChar(s.charAt(pos))) {
                        pos++;
                    }
                    String className = s.substring(start, pos);
                    if (!CLASS_NAME.matcher(className).matches()) {
                        throw error("Invalid class name after :::");
                    }
                    classApps.add(new ClassApplication(List.of(id), className, st.line(), st.column()));
                    skipWs();
                } else {
                    pos = afterShape;
                }
                declareOrUpdate(id, shape, label, st);
                return id;
            }

            private boolean isClassNameChar(char c) {
                return Character.isLetterOrDigit(c) || c == '_' || c == '-';
            }

            private String parseId() {
                int start = pos;
                if (pos >= s.length() || !isIdStart(s.charAt(pos))) {
                    return "";
                }
                pos++;
                while (pos < s.length()) {
                    char c = s.charAt(pos);
                    if (isIdPart(c)) {
                        pos++;
                    } else if ((c == '-' || c == '.') && pos + 1 < s.length() && isIdStart(s.charAt(pos + 1))) {
                        pos++;
                    } else {
                        break;
                    }
                }
                return s.substring(start, pos);
            }

            private boolean isIdStart(char c) {
                return Character.isLetterOrDigit(c) || c == '_';
            }

            private boolean isIdPart(char c) {
                return Character.isLetterOrDigit(c) || c == '_';
            }

            private boolean isShapeStart(char c) {
                return c == '[' || c == '(' || c == '{' || c == '>';
            }

            private ShapeSpec parseShape() {
                String open;
                String[] closes;
                Shape[] shapes;
                if (s.startsWith("[[", pos)) {
                    open = "[[";
                    closes = new String[] {"]]"};
                    shapes = new Shape[] {Shape.SUBROUTINE};
                } else if (s.startsWith("[(", pos)) {
                    open = "[(";
                    closes = new String[] {")]"};
                    shapes = new Shape[] {Shape.CYLINDER};
                } else if (s.startsWith("[/", pos)) {
                    open = "[/";
                    closes = new String[] {"/]", "\\]"};
                    shapes = new Shape[] {Shape.PARALLELOGRAM_RIGHT, Shape.TRAPEZOID};
                } else if (s.startsWith("[\\", pos)) {
                    open = "[\\";
                    closes = new String[] {"\\]", "/]"};
                    shapes = new Shape[] {Shape.PARALLELOGRAM_LEFT, Shape.TRAPEZOID_ALT};
                } else if (s.startsWith("[[", pos)) {
                    open = "[[";
                    closes = new String[] {"]]"};
                    shapes = new Shape[] {Shape.SUBROUTINE};
                } else if (s.charAt(pos) == '[') {
                    open = "[";
                    closes = new String[] {"]"};
                    shapes = new Shape[] {Shape.RECT};
                } else if (s.startsWith("(((", pos)) {
                    open = "(((";
                    closes = new String[] {")))"};
                    shapes = new Shape[] {Shape.DOUBLE_CIRCLE};
                } else if (s.startsWith("((", pos)) {
                    open = "((";
                    closes = new String[] {"))"};
                    shapes = new Shape[] {Shape.CIRCLE};
                } else if (s.startsWith("([", pos)) {
                    open = "([";
                    closes = new String[] {"])"};
                    shapes = new Shape[] {Shape.STADIUM};
                } else if (s.charAt(pos) == '(') {
                    open = "(";
                    closes = new String[] {")"};
                    shapes = new Shape[] {Shape.ROUND};
                } else if (s.startsWith("{{", pos)) {
                    open = "{{";
                    closes = new String[] {"}}"};
                    shapes = new Shape[] {Shape.HEXAGON};
                } else if (s.charAt(pos) == '{') {
                    open = "{";
                    closes = new String[] {"}"};
                    shapes = new Shape[] {Shape.DIAMOND};
                } else if (s.charAt(pos) == '>') {
                    open = ">";
                    closes = new String[] {"]"};
                    shapes = new Shape[] {Shape.ASYMMETRIC};
                } else {
                    throw error("Invalid node shape");
                }
                pos += open.length();
                // 先頭の空白を読み飛ばす（引用符付きラベルはそのまま）
                int contentStart = pos;
                while (contentStart < s.length() && Character.isWhitespace(s.charAt(contentStart))) {
                    contentStart++;
                }
                if (contentStart < s.length() && s.charAt(contentStart) == '"') {
                    Quoted q = parseQuoted(contentStart);
                    int p = q.end();
                    while (p < s.length() && Character.isWhitespace(s.charAt(p))) {
                        p++;
                    }
                    int matched = -1;
                    for (int k = 0; k < closes.length; k++) {
                        if (s.startsWith(closes[k], p)) {
                            matched = k;
                            p += closes[k].length();
                            break;
                        }
                    }
                    if (matched < 0) {
                        throw error("Unterminated node label: expected closing shape delimiter");
                    }
                    pos = p;
                    return new ShapeSpec(shapes[matched], q.value());
                }
                int closeIndex = -1;
                int closeKind = -1;
                int scan = contentStart;
                boolean inQuote = false;
                while (scan < s.length()) {
                    char c = s.charAt(scan);
                    if (inQuote) {
                        if (c == '"') {
                            inQuote = false;
                        }
                        scan++;
                        continue;
                    }
                    if (c == '"') {
                        inQuote = true;
                        scan++;
                        continue;
                    }
                    boolean found = false;
                    for (int k = 0; k < closes.length; k++) {
                        if (s.startsWith(closes[k], scan)) {
                            closeIndex = scan;
                            closeKind = k;
                            found = true;
                            break;
                        }
                    }
                    if (found) {
                        break;
                    }
                    scan++;
                }
                if (closeIndex < 0) {
                    throw error("Unterminated node label: expected closing shape delimiter");
                }
                String label = s.substring(contentStart, closeIndex).trim();
                pos = closeIndex + closes[closeKind].length();
                return new ShapeSpec(shapes[closeKind], label);
            }

            private Quoted parseQuoted(int quotePos) {
                StringBuilder sb = new StringBuilder();
                int i = quotePos + 1;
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
                        return new Quoted(sb.toString(), i + 1);
                    }
                    sb.append(c);
                    i++;
                }
                throw error("Unterminated quoted node label");
            }

            private EdgeSpec parseEdge() {
                String edgeId = null;
                if (pos < s.length() && (Character.isLetter(s.charAt(pos)) || s.charAt(pos) == '_')) {
                    int i = pos + 1;
                    while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i))
                            || s.charAt(i) == '_' || s.charAt(i) == '-')) {
                        i++;
                    }
                    if (i < s.length() && s.charAt(i) == '@') {
                        edgeId = s.substring(pos, i);
                        if (!EDGE_ID.matcher(edgeId).matches()) {
                            throw error("Invalid edge id: " + edgeId);
                        }
                        pos = i + 1;
                        skipWs();
                    }
                }
                EdgeSpec op = parseOperator();
                return new EdgeSpec(op.style(), op.label(), op.minLength(), edgeId);
            }

            private EdgeSpec parseOperator() {
                if (pos >= s.length()) {
                    throw error("Expected edge operator");
                }
                if (s.startsWith("~~~", pos)) {
                    pos += 3;
                    return finishPipe(new EdgeSpec(new EdgeStyle(LineStyle.INVISIBLE, Marker.NONE, Marker.NONE), null));
                }
                Marker start = Marker.NONE;
                char first = s.charAt(pos);
                if (first == '<') {
                    start = Marker.ARROW;
                    pos++;
                } else if ((first == 'o' || first == 'x') && pos + 1 < s.length()
                        && (s.charAt(pos + 1) == '-' || s.charAt(pos + 1) == '=')) {
                    start = first == 'o' ? Marker.CIRCLE : Marker.CROSS;
                    pos++;
                }
                if (pos >= s.length()) {
                    throw error("Expected edge operator");
                }
                char c = s.charAt(pos);
                if (c == '-') {
                    if (pos + 1 < s.length() && s.charAt(pos + 1) == '.') {
                        int dotIdx = pos + 1;
                        int dots = 0;
                        while (dotIdx < s.length() && s.charAt(dotIdx) == '.') {
                            dots++;
                            dotIdx++;
                        }
                        if (dotIdx < s.length() && s.charAt(dotIdx) == '-') {
                            pos = dotIdx + 1;
                            Marker end = readRightMarker();
                            validateMinLength(dots);
                            EdgeStyle style = new EdgeStyle(LineStyle.DOTTED, start, end);
                            return finishPipe(new EdgeSpec(style, null, dots, null));
                        }
                        if (start != Marker.NONE || dots != 1) {
                            throw error("Invalid edge operator");
                        }
                        return parseInlineDotted();
                    }
                    int runStart = pos;
                    int n = 0;
                    while (pos < s.length() && s.charAt(pos) == '-') {
                        pos++;
                        n++;
                    }
                    char after = pos < s.length() ? s.charAt(pos) : 0;
                    if (n == 2 && start == Marker.NONE && markerForRight(after) == Marker.NONE) {
                        pos = runStart;
                        return parseInline(LineStyle.SOLID, '-');
                    }
                    Marker end = readRightMarker();
                    if (n < 2 || (end == Marker.NONE && n < 3 && start == Marker.NONE)) {
                        throw error("Invalid edge operator");
                    }
                    int minLen = end != Marker.NONE ? n - 1 : (n >= 3 ? n - 2 : n - 1);
                    validateMinLength(minLen);
                    EdgeStyle style = new EdgeStyle(LineStyle.SOLID, start, end);
                    return finishPipe(new EdgeSpec(style, null, minLen, null));
                }
                if (c == '=') {
                    int runStart = pos;
                    int n = 0;
                    while (pos < s.length() && s.charAt(pos) == '=') {
                        pos++;
                        n++;
                    }
                    char after = pos < s.length() ? s.charAt(pos) : 0;
                    if (n == 2 && start == Marker.NONE && markerForRight(after) == Marker.NONE) {
                        pos = runStart;
                        return parseInline(LineStyle.THICK, '=');
                    }
                    Marker end = readRightMarker();
                    if (n < 2 || (end == Marker.NONE && n < 3 && start == Marker.NONE)) {
                        throw error("Invalid edge operator");
                    }
                    int minLen = end != Marker.NONE ? n - 1 : (n >= 3 ? n - 2 : n - 1);
                    validateMinLength(minLen);
                    EdgeStyle style = new EdgeStyle(LineStyle.THICK, start, end);
                    return finishPipe(new EdgeSpec(style, null, minLen, null));
                }
                throw error("Expected edge operator");
            }

            private Marker readRightMarker() {
                if (pos < s.length()) {
                    Marker m = markerForRight(s.charAt(pos));
                    if (m != Marker.NONE) {
                        pos++;
                        return m;
                    }
                }
                return Marker.NONE;
            }

            private Marker markerForRight(char c) {
                return switch (c) {
                    case '>' -> Marker.ARROW;
                    case 'o' -> Marker.CIRCLE;
                    case 'x' -> Marker.CROSS;
                    default -> Marker.NONE;
                };
            }

            private void validateMinLength(int value) {
                if (value < 1 || value > MAX_MIN_LENGTH) {
                    throw error("Unsupported syntax: minimum link length exceeds " + MAX_MIN_LENGTH);
                }
            }

            private EdgeSpec finishPipe(EdgeSpec spec) {
                skipWs();
                String label = spec.label();
                if (peek('|')) {
                    pos++;
                    int close = s.indexOf('|', pos);
                    if (close < 0) {
                        throw error("Unterminated edge label: expected '|'");
                    }
                    label = s.substring(pos, close).trim();
                    pos = close + 1;
                }
                return new EdgeSpec(spec.style(), label, spec.minLength(), spec.id());
            }

            private EdgeSpec parseInline(LineStyle line, char dashChar) {
                pos += 2;
                int labelStart = pos;
                int scan = pos;
                while (scan < s.length()) {
                    if (s.charAt(scan) == dashChar) {
                        int runStart = scan;
                        int r = 0;
                        while (scan < s.length() && s.charAt(scan) == dashChar) {
                            scan++;
                            r++;
                        }
                        char after = scan < s.length() ? s.charAt(scan) : 0;
                        Marker end = markerForRight(after);
                        if (end != Marker.NONE) {
                            int minLen = r - 1;
                            validateMinLength(minLen);
                            String label = s.substring(labelStart, runStart).trim();
                            pos = scan + 1;
                            return new EdgeSpec(new EdgeStyle(line, Marker.NONE, end), label, minLen, null);
                        }
                        if (r >= 3) {
                            int minLen = r - 2;
                            validateMinLength(minLen);
                            String label = s.substring(labelStart, runStart).trim();
                            pos = scan;
                            return new EdgeSpec(new EdgeStyle(line, Marker.NONE, Marker.NONE), label, minLen, null);
                        }
                    } else {
                        scan++;
                    }
                }
                throw error("Unterminated edge label");
            }

            private EdgeSpec parseInlineDotted() {
                pos += 2;
                int labelStart = pos;
                int scan = pos;
                while (scan < s.length()) {
                    if (s.charAt(scan) == '.') {
                        int runStart = scan;
                        int dots = 0;
                        while (scan < s.length() && s.charAt(scan) == '.') {
                            dots++;
                            scan++;
                        }
                        if (scan < s.length() && s.charAt(scan) == '-') {
                            scan++;
                            char after = scan < s.length() ? s.charAt(scan) : 0;
                            Marker end = markerForRight(after);
                            validateMinLength(dots);
                            String label = s.substring(labelStart, runStart).trim();
                            if (end != Marker.NONE) {
                                pos = scan + 1;
                                return new EdgeSpec(new EdgeStyle(LineStyle.DOTTED, Marker.NONE, end), label, dots,
                                        null);
                            }
                            pos = scan;
                            return new EdgeSpec(new EdgeStyle(LineStyle.DOTTED, Marker.NONE, Marker.NONE), label,
                                    dots, null);
                        }
                    } else {
                        scan++;
                    }
                }
                throw error("Unterminated edge label");
            }

            private boolean peek(char c) {
                return pos < s.length() && s.charAt(pos) == c;
            }

            private void skipWs() {
                while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                    pos++;
                }
            }

            private InternalParseException error(String message) {
                return new InternalParseException(st.line(), st.column(), message);
            }
        }

        private record ShapeSpec(Shape shape, String label) {
        }

        private record Quoted(String value, int end) {
        }

        FlowchartModel finish() {
            if (!subgraphStack.isEmpty()) {
                FlowSubgraph unclosed = subgraphStack.get(subgraphStack.size() - 1);
                throw new InternalParseException(unclosed.line(), unclosed.column(),
                        "Unclosed subgraph: " + unclosed.id());
            }
            if (nodes.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "Flowchart has no nodes");
            }
            for (FlowEdge edge : edges) {
                if (edge.id() != null && (nodes.containsKey(edge.id()) || subgraphs.containsKey(edge.id()))) {
                    throw new InternalParseException(edge.line(), edge.column(),
                            "Edge id conflicts with node or subgraph id: " + edge.id());
                }
                List<String> chainFrom = edgeContainerChain(edge.from());
                List<String> chainTo = edgeContainerChain(edge.to());
                String owner = null;
                for (String c : chainFrom) {
                    if (chainTo.contains(c)) {
                        owner = c;
                        break;
                    }
                }
                String fromItem = edgeResolveItem(edge.from(), owner);
                String toItem = edgeResolveItem(edge.to(), owner);
                if (fromItem.equals(toItem)) {
                    boolean selfNode = nodes.containsKey(edge.from()) && nodes.containsKey(edge.to())
                            && edge.from().equals(edge.to());
                    if (!selfNode) {
                        String target = nodes.containsKey(edge.from()) ? edge.to() : edge.from();
                        throw new InternalParseException(edge.line(), edge.column(),
                                "Edge cannot connect a subgraph to itself or its descendant: " + target);
                    }
                }
            }
            Map<String, List<String>> nodeClasses = new LinkedHashMap<>();
            Map<String, List<String>> subgraphClasses = new LinkedHashMap<>();
            Map<String, List<String>> edgeClasses = new LinkedHashMap<>();
            for (ClassApplication app : classApps) {
                for (String targetId : app.targetIds()) {
                    boolean isNode = nodes.containsKey(targetId);
                    boolean isSubgraph = subgraphs.containsKey(targetId);
                    boolean isEdge = edgeIdToIndex.containsKey(targetId);
                    if (!isNode && !isSubgraph && !isEdge) {
                        warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                "Unknown target in class statement ignored: " + targetId));
                        continue;
                    }
                    if (!classDefs.containsKey(app.className())) {
                        warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                "Unknown class ignored: " + app.className()));
                        continue;
                    }
                    if (isNode) {
                        nodeClasses.computeIfAbsent(targetId, k -> new ArrayList<>()).add(app.className());
                    } else if (isSubgraph) {
                        subgraphClasses.computeIfAbsent(targetId, k -> new ArrayList<>()).add(app.className());
                    } else {
                        edgeClasses.computeIfAbsent(targetId, k -> new ArrayList<>()).add(app.className());
                    }
                }
            }
            for (FlowNode n : nodes.values()) {
                List<String> list = nodeClasses.get(n.id());
                if (list != null) {
                    for (String cls : list) {
                        n.addClass(cls);
                    }
                }
            }
            for (FlowSubgraph sg : subgraphs.values()) {
                List<String> list = subgraphClasses.get(sg.id());
                if (list != null) {
                    for (String cls : list) {
                        sg.addClass(cls);
                    }
                }
            }
            Map<String, StyleOverrides> nodeInline = new LinkedHashMap<>();
            Map<String, StyleOverrides> subgraphInline = new LinkedHashMap<>();
            Map<Integer, StyleOverrides> edgeInline = new LinkedHashMap<>();
            for (StyleApplication app : styleApps) {
                String target = app.targetId();
                if (nodes.containsKey(target)) {
                    StyleOverrides parsed = StyleParser.parse(app.props(), false, app.line(), app.column(), warnings);
                    mergeOverrides(nodeInline, target, parsed);
                } else if (subgraphs.containsKey(target)) {
                    StyleOverrides parsed = StyleParser.parse(app.props(), false, app.line(), app.column(), warnings);
                    mergeOverrides(subgraphInline, target, parsed);
                } else if (edgeIdToIndex.containsKey(target)) {
                    StyleOverrides parsed = StyleParser.parse(app.props(), true, app.line(), app.column(), warnings);
                    mergeOverrides(edgeInline, edgeIdToIndex.get(target), parsed);
                } else {
                    warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                            "Unknown style target ignored: " + target));
                }
            }
            StyleOverrides defaultLink = null;
            Map<Integer, StyleOverrides> linkStyles = new LinkedHashMap<>();
            for (LinkStyleApplication app : linkApps) {
                if (app.isDefault()) {
                    if (defaultLink == null) {
                        defaultLink = new StyleOverrides();
                    }
                    defaultLink.applyFrom(app.overrides());
                    continue;
                }
                for (String token : app.targets()) {
                    Integer idx = null;
                    if (token.matches("[0-9]+")) {
                        int parsed;
                        try {
                            parsed = Integer.parseInt(token);
                        } catch (NumberFormatException e) {
                            parsed = -1;
                        }
                        if (parsed < 0 || parsed >= edges.size()) {
                            warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                    "linkStyle index out of range ignored: " + token));
                            continue;
                        }
                        idx = parsed;
                    } else {
                        idx = edgeIdToIndex.get(token);
                        if (idx == null) {
                            warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                    "Unknown edge id in linkStyle ignored: " + token));
                            continue;
                        }
                    }
                    StyleOverrides merged = linkStyles.get(idx);
                    if (merged == null) {
                        merged = new StyleOverrides();
                        linkStyles.put(idx, merged);
                    }
                    merged.applyFrom(app.overrides());
                }
            }
            return new FlowchartModel(direction, new ArrayList<>(nodes.values()), edges,
                    new ArrayList<>(subgraphs.values()), classDefs, nodeClasses, nodeInline, subgraphClasses,
                    subgraphInline, edgeClasses, edgeInline, defaultLink, linkStyles, accTitle, accDescr);
        }

        private List<String> edgeContainerChain(String endpointId) {
            List<String> chain = new ArrayList<>();
            String cur = null;
            FlowNode node = nodes.get(endpointId);
            if (node != null) {
                cur = node.subgraphId();
            } else {
                FlowSubgraph sg = subgraphs.get(endpointId);
                if (sg != null) {
                    cur = sg.parentId();
                }
            }
            while (cur != null) {
                chain.add(cur);
                FlowSubgraph sg = subgraphs.get(cur);
                cur = sg == null ? null : sg.parentId();
            }
            chain.add(null);
            return chain;
        }

        private String edgeResolveItem(String endpointId, String ownerId) {
            if (nodes.containsKey(endpointId)) {
                String container = nodes.get(endpointId).subgraphId();
                if (java.util.Objects.equals(container, ownerId)) {
                    return endpointId;
                }
                String cur = container;
                while (cur != null) {
                    FlowSubgraph sg = subgraphs.get(cur);
                    String parent = sg == null ? null : sg.parentId();
                    if (java.util.Objects.equals(parent, ownerId)) {
                        return cur;
                    }
                    cur = parent;
                }
                return endpointId;
            }
            FlowSubgraph sg = subgraphs.get(endpointId);
            if (sg == null) {
                return endpointId;
            }
            if (java.util.Objects.equals(sg.parentId(), ownerId)) {
                return endpointId;
            }
            String cur = sg.parentId();
            while (cur != null) {
                FlowSubgraph curSg = subgraphs.get(cur);
                String parent = curSg == null ? null : curSg.parentId();
                if (java.util.Objects.equals(parent, ownerId)) {
                    return cur;
                }
                cur = parent;
            }
            return endpointId;
        }

        private static <K> void mergeOverrides(Map<K, StyleOverrides> map, K key, StyleOverrides overrides) {
            StyleOverrides merged = map.get(key);
            if (merged == null) {
                merged = new StyleOverrides();
                map.put(key, merged);
            }
            merged.applyFrom(overrides);
        }
    }
}
