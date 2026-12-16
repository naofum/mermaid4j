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
                    } else if (cp == ';' && round == 0 && square == 0 && curly == 0) {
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

    private record ClassApplication(List<String> nodeIds, String className, int line, int column) {
    }

    private record StyleApplication(String nodeId, StyleOverrides overrides, int line, int column) {
    }

    private record LinkStyleApplication(Integer index, StyleOverrides overrides, int line, int column) {
    }

    private record EdgeSpec(EdgeStyle style, String label) {
    }

    private static final class Builder {
        private final RenderContext ctx;
        private final List<RenderWarning> warnings;
        private final Direction direction;
        private final int headerLine;
        private final LinkedHashMap<String, FlowNode> nodes = new LinkedHashMap<>();
        private final List<FlowEdge> edges = new ArrayList<>();
        private final LinkedHashMap<String, FlowSubgraph> subgraphs = new LinkedHashMap<>();
        private final LinkedHashMap<String, StyleOverrides> classDefs = new LinkedHashMap<>();
        private final List<ClassApplication> classApps = new ArrayList<>();
        private final List<StyleApplication> styleApps = new ArrayList<>();
        private final List<LinkStyleApplication> linkApps = new ArrayList<>();
        private String currentSubgraphId;
        private FlowSubgraph currentSubgraph;

        Builder(RenderContext ctx, Direction direction, int headerLine) {
            this.ctx = ctx;
            this.warnings = ctx.warnings();
            this.direction = direction;
            this.headerLine = headerLine;
        }

        void process(Statement st) {
            String text = st.text();
            if (text.equals("end")) {
                if (currentSubgraph == null) {
                    throw new InternalParseException(st.line(), st.column(), "Unexpected 'end' without a subgraph");
                }
                currentSubgraph = null;
                currentSubgraphId = null;
                return;
            }
            if (startsKeyword(text, "subgraph")) {
                handleSubgraph(st);
            } else if (startsKeyword(text, "direction")) {
                throw new InternalParseException(st.line(), st.column(),
                        "Unsupported syntax: direction inside a subgraph is not supported");
            } else if (startsKeyword(text, "accTitle") || startsKeyword(text, "accDescr")
                    || text.toLowerCase(Locale.ROOT).startsWith("acctitle:")
                    || text.toLowerCase(Locale.ROOT).startsWith("accdescr:")) {
                throw new InternalParseException(st.line(), st.column(),
                        "Unsupported syntax: accTitle/accDescr are not supported");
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

        private String restAfterKeyword(Statement st, String keyword) {
            String t = st.text().substring(keyword.length()).trim();
            return t;
        }

        private void handleSubgraph(Statement st) {
            if (currentSubgraph != null) {
                throw new InternalParseException(st.line(), st.column(),
                        "Unsupported syntax: nested subgraphs are not supported");
            }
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
            FlowSubgraph sg = new FlowSubgraph(id, title, subgraphs.size(), st.line(), st.column());
            subgraphs.put(id, sg);
            currentSubgraph = sg;
            currentSubgraphId = id;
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
                throw new InternalParseException(st.line(), st.column(), "style requires a node and properties");
            }
            String target = rest.substring(0, ws).trim();
            String props = rest.substring(ws + 1).trim();
            if (!ID.matcher(target).matches() || props.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "Invalid style statement");
            }
            StyleOverrides so = StyleParser.parse(props, false, st.line(), st.column(), warnings);
            styleApps.add(new StyleApplication(target, so, st.line(), st.column()));
        }

        private void handleLinkStyle(Statement st) {
            String rest = restAfterKeyword(st, "linkStyle");
            int ws = firstWhitespace(rest);
            if (ws < 0) {
                throw new InternalParseException(st.line(), st.column(), "linkStyle requires a target and properties");
            }
            String target = rest.substring(0, ws).trim();
            String props = rest.substring(ws + 1).trim();
            if (props.isEmpty()) {
                throw new InternalParseException(st.line(), st.column(), "linkStyle requires properties");
            }
            Integer index;
            if (target.equalsIgnoreCase("default")) {
                index = null;
            } else {
                try {
                    index = Integer.parseInt(target);
                } catch (NumberFormatException e) {
                    throw new InternalParseException(st.line(), st.column(), "Invalid linkStyle target: " + target);
                }
                if (index < 0) {
                    throw new InternalParseException(st.line(), st.column(), "Invalid linkStyle target: " + target);
                }
            }
            StyleOverrides so = StyleParser.parse(props, true, st.line(), st.column(), warnings);
            linkApps.add(new LinkStyleApplication(index, so, st.line(), st.column()));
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
            if (subgraphs.containsKey(id)) {
                throw new InternalParseException(st.line(), st.column(),
                        "Using a subgraph id as a node or edge endpoint is not supported: " + id);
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
                            edges.add(new FlowEdge(edges.size(), from, to, edge.style(), edge.label(),
                                    st.line(), st.column()));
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
                if (pos + 2 < s.length()) {
                    if (s.startsWith("--", pos)) {
                        char third = s.charAt(pos + 2);
                        if (third != '>' && third != '-' && third != 'o' && third != 'x') {
                            return parseInline(LineStyle.SOLID, "-->", "---");
                        }
                    } else if (s.startsWith("-.", pos)) {
                        char third = s.charAt(pos + 2);
                        if (third != '-' && third != '>') {
                            return parseInline(LineStyle.DOTTED, ".->", ".-");
                        }
                    } else if (s.startsWith("==", pos)) {
                        char third = s.charAt(pos + 2);
                        if (third != '>' && third != '=') {
                            return parseInline(LineStyle.THICK, "==>", "===");
                        }
                    }
                }
                String[] ops = {"<-->", "o--o", "x--x", "-.->", "==>", "-->", "---", "-.-", "===", "--o", "--x", "~~~"};
                for (String op : ops) {
                    if (s.startsWith(op, pos)) {
                        pos += op.length();
                        EdgeStyle style = styleForOperator(op);
                        skipWs();
                        String label = null;
                        if (peek('|')) {
                            pos++;
                            int close = s.indexOf('|', pos);
                            if (close < 0) {
                                throw error("Unterminated edge label: expected '|'");
                            }
                            label = s.substring(pos, close).trim();
                            pos = close + 1;
                        }
                        skipWs();
                        return new EdgeSpec(style, label);
                    }
                }
                throw error("Expected edge operator");
            }

            private EdgeStyle styleForOperator(String op) {
                return switch (op) {
                    case "<-->" -> new EdgeStyle(LineStyle.SOLID, Marker.ARROW, Marker.ARROW);
                    case "o--o" -> new EdgeStyle(LineStyle.SOLID, Marker.CIRCLE, Marker.CIRCLE);
                    case "x--x" -> new EdgeStyle(LineStyle.SOLID, Marker.CROSS, Marker.CROSS);
                    case "-.->" -> EdgeStyle.of(LineStyle.DOTTED, Marker.ARROW);
                    case "-.-" -> EdgeStyle.of(LineStyle.DOTTED, Marker.NONE);
                    case "==>" -> EdgeStyle.of(LineStyle.THICK, Marker.ARROW);
                    case "===" -> EdgeStyle.of(LineStyle.THICK, Marker.NONE);
                    case "-->" -> EdgeStyle.of(LineStyle.SOLID, Marker.ARROW);
                    case "---" -> EdgeStyle.of(LineStyle.SOLID, Marker.NONE);
                    case "--o" -> EdgeStyle.of(LineStyle.SOLID, Marker.CIRCLE);
                    case "--x" -> EdgeStyle.of(LineStyle.SOLID, Marker.CROSS);
                    case "~~~" -> new EdgeStyle(LineStyle.INVISIBLE, Marker.NONE, Marker.NONE);
                    default -> throw error("Unknown edge operator: " + op);
                };
            }

            private EdgeSpec parseInline(LineStyle line, String arrowClose, String lineClose) {
                pos += 2;
                int start = pos;
                int i = pos;
                boolean arrow = false;
                int closePos = -1;
                while (i < s.length()) {
                    if (s.startsWith(arrowClose, i)) {
                        closePos = i;
                        arrow = true;
                        break;
                    }
                    if (s.startsWith(lineClose, i)) {
                        closePos = i;
                        arrow = false;
                        break;
                    }
                    i++;
                }
                if (closePos < 0) {
                    throw error("Unterminated edge label");
                }
                String label = s.substring(start, closePos).trim();
                pos = closePos + (arrow ? arrowClose.length() : lineClose.length());
                EdgeStyle style = new EdgeStyle(line, Marker.NONE, arrow ? Marker.ARROW : Marker.NONE);
                return new EdgeSpec(style, label);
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
            if (currentSubgraph != null) {
                throw new InternalParseException(currentSubgraph.line(), currentSubgraph.column(),
                        "Unclosed subgraph: " + currentSubgraph.id());
            }
            if (nodes.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "Flowchart has no nodes");
            }
            Map<String, List<String>> nodeClasses = new LinkedHashMap<>();
            for (ClassApplication app : classApps) {
                for (String nodeId : app.nodeIds()) {
                    if (!nodes.containsKey(nodeId)) {
                        warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                "Unknown node in class statement ignored: " + nodeId));
                        continue;
                    }
                    if (!classDefs.containsKey(app.className())) {
                        warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                "Unknown class ignored: " + app.className()));
                        continue;
                    }
                    nodeClasses.computeIfAbsent(nodeId, k -> new ArrayList<>()).add(app.className());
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
            Map<String, StyleOverrides> nodeInline = new LinkedHashMap<>();
            for (StyleApplication app : styleApps) {
                if (!nodes.containsKey(app.nodeId())) {
                    warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                            "Unknown node in style statement ignored: " + app.nodeId()));
                    continue;
                }
                StyleOverrides merged = nodeInline.get(app.nodeId());
                if (merged == null) {
                    merged = new StyleOverrides();
                    nodeInline.put(app.nodeId(), merged);
                }
                merged.applyFrom(app.overrides());
            }
            StyleOverrides defaultLink = null;
            Map<Integer, StyleOverrides> linkStyles = new LinkedHashMap<>();
            for (LinkStyleApplication app : linkApps) {
                if (app.index() == null) {
                    if (defaultLink == null) {
                        defaultLink = new StyleOverrides();
                    }
                    defaultLink.applyFrom(app.overrides());
                } else {
                    int idx = app.index();
                    if (idx < 0 || idx >= edges.size()) {
                        warnings.add(new RenderWarning(WarningCodes.REFERENCE_UNKNOWN, app.line(), app.column(),
                                "linkStyle index out of range ignored: " + idx));
                        continue;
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
                    new ArrayList<>(subgraphs.values()), classDefs, nodeClasses, nodeInline, defaultLink, linkStyles);
        }
    }

    private static String stripOuterQuotesForParser(String s) {
        return s;
    }
}
