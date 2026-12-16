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
package io.github.naofum.mermaid4j.internal.state;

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
import java.util.Map;
import java.util.regex.Pattern;

/**
 * stateDiagram-v2 のパーサー。
 */
public final class StateParser {

    private static final Pattern STATE_ID = Pattern.compile(
            "[A-Za-z_\\u0080-\\uFFFF][A-Za-z0-9_.$\\-\\u0080-\\uFFFF]*");
    private static final Pattern END_NOTE = Pattern.compile("(?i)end\\s+note");
    private static final Pattern NOTE_OF = Pattern.compile("(?i)^(right|left)\\s+of\\s+(.*)$");

    private StateParser() {
    }

    /**
     * 入力を解析する。
     */
    public static StateModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "State diagram has no states");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !(toks[0].equalsIgnoreCase("stateDiagram-v2")
                || toks[0].equalsIgnoreCase("stateDiagram"))) {
            throw new InternalParseException(header.number(), 1, "Expected 'stateDiagram-v2'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after stateDiagram: " + toks[1]);
        }
        Parser p = new Parser(ctx, header.number());
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            SourceLine line = lines.get(i);
            ctx.checkDeadline();
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty() && p.openNote == null) {
                continue;
            }
            int col = firstColumn(raw);
            p.process(line.number(), col, trimmed);
        }
        return p.finish();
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

    private static boolean isValidStateId(String id) {
        return id != null && STATE_ID.matcher(id).matches();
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

    private static final class StateBuilder {
        final String id;
        final int line;
        final int column;
        final ScopeBuilder owner;
        String displayName;
        boolean simpleDeclared;
        ScopeBuilder body;
        final List<StateNote> notes = new ArrayList<>();

        StateBuilder(String id, int line, int column, ScopeBuilder owner) {
            this.id = id;
            this.line = line;
            this.column = column;
            this.owner = owner;
        }
    }

    private static final class ScopeBuilder {
        final String ownerId;
        final int openLine;
        final int openColumn;
        LayoutDirection direction = LayoutDirection.TB;
        final LinkedHashMap<String, StateBuilder> states = new LinkedHashMap<>();
        final List<StateTransition> transitions = new ArrayList<>();
        boolean hasStart;
        boolean hasEnd;

        ScopeBuilder(String ownerId, int openLine, int openColumn) {
            this.ownerId = ownerId;
            this.openLine = openLine;
            this.openColumn = openColumn;
        }
    }

    private static final class NoteBuilder {
        final StateBuilder target;
        final NoteSide side;
        final int line;
        final int column;
        final StringBuilder body = new StringBuilder();
        boolean firstLine = true;

        NoteBuilder(StateBuilder target, NoteSide side, int line, int column) {
            this.target = target;
            this.side = side;
            this.line = line;
            this.column = column;
        }

        void append(String lineText) {
            if (!firstLine) {
                body.append('\n');
            }
            body.append(lineText);
            firstLine = false;
        }
    }

    private static final class Parser {
        private final RenderContext ctx;
        private final int headerLine;
        private final LinkedHashMap<String, StateBuilder> allStates = new LinkedHashMap<>();
        private final ScopeBuilder root = new ScopeBuilder(null, 0, 0);
        private final List<ScopeBuilder> stack = new ArrayList<>();
        private NoteBuilder openNote;
        private int stateCount;
        private int transitionCount;

        Parser(RenderContext ctx, int headerLine) {
            this.ctx = ctx;
            this.headerLine = headerLine;
            stack.add(root);
        }

        private ScopeBuilder currentScope() {
            return stack.get(stack.size() - 1);
        }

        private StateBuilder ensureState(String id, int line, int col, boolean transition) {
            StateBuilder existing = allStates.get(id);
            if (existing != null) {
                if (existing.owner != currentScope()) {
                    if (transition) {
                        throw new InternalParseException(line, col,
                                "Unsupported syntax: transitions between different composite state scopes are not supported");
                    }
                    throw new InternalParseException(line, col,
                            "State id is already declared in another scope: " + id);
                }
                return existing;
            }
            if (stateCount >= Limits.MAX_STATES) {
                throw new MermaidRenderException("State diagram exceeds maximum state count of " + Limits.MAX_STATES);
            }
            StateBuilder sb = new StateBuilder(id, line, col, currentScope());
            allStates.put(id, sb);
            currentScope().states.put(id, sb);
            stateCount++;
            return sb;
        }

        private void describeState(String id, String description, int line, int col) {
            if (!isValidStateId(id)) {
                throw new InternalParseException(line, col, "Invalid state id: " + id);
            }
            StateBuilder sb = ensureState(id, line, col, false);
            sb.displayName = description;
        }

        private void declareSimpleState(String id, int line, int col) {
            if (!isValidStateId(id)) {
                throw new InternalParseException(line, col, "Invalid state id: " + id);
            }
            StateBuilder sb = ensureState(id, line, col, false);
            if (sb.simpleDeclared || sb.body != null) {
                throw new InternalParseException(line, col, "Duplicate state id: " + id);
            }
            sb.simpleDeclared = true;
        }

        private void declareCompositeState(String id, String description, int line, int col) {
            if (!isValidStateId(id)) {
                throw new InternalParseException(line, col, "Invalid state id: " + id);
            }
            StateBuilder sb = ensureState(id, line, col, false);
            if (sb.body != null) {
                throw new InternalParseException(line, col, "Duplicate composite state id: " + id);
            }
            if (sb.simpleDeclared) {
                throw new InternalParseException(line, col, "Duplicate state id: " + id);
            }
            if (description != null) {
                sb.displayName = description;
            }
            sb.body = new ScopeBuilder(id, line, col);
            stack.add(sb.body);
        }

        void process(int line, int col, String text) {
            if (openNote != null) {
                if (END_NOTE.matcher(text).matches()) {
                    openNote.target.notes.add(new StateNote(openNote.side, openNote.body.toString(),
                            openNote.line, openNote.column));
                    openNote = null;
                } else {
                    openNote.append(text);
                }
                return;
            }
            if (text.isEmpty()) {
                return;
            }
            if (text.contains("%%")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: trailing comments are not supported");
            }
            if (text.equals("}")) {
                if (stack.size() <= 1) {
                    throw new InternalParseException(line, col, "Unexpected '}'");
                }
                stack.remove(stack.size() - 1);
                return;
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
                currentScope().direction = dir;
                return;
            }
            if (isKeywordOrStarts(text, "state")) {
                handleState(line, col, text.substring("state".length()).trim());
                return;
            }
            if (isKeywordOrStarts(text, "note")) {
                handleNote(line, col, text.substring("note".length()).trim());
                return;
            }
            if (isKeywordOrStarts(text, "classDef") || isKeywordOrStarts(text, "cssClass")
                    || isKeywordOrStarts(text, "style") || isKeywordOrStarts(text, "class")
                    || isKeywordOrStarts(text, "linkStyle") || isKeywordOrStarts(text, "click")
                    || isKeywordOrStarts(text, "accTitle") || isKeywordOrStarts(text, "accDescr")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: state styles and directives are not supported");
            }
            if (text.startsWith("<<") || text.startsWith("--") && !text.startsWith("-->")) {
                String msg = text.startsWith("<<")
                        ? "Unsupported syntax: state annotations such as <<choice>>, <<fork>>, and <<join>> are not supported"
                        : "Unsupported syntax: parallel states are not supported";
                throw new InternalParseException(line, col, msg);
            }
            if (text.equalsIgnoreCase("end note")) {
                throw new InternalParseException(line, col, "Unexpected 'end note'");
            }
            if (text.contains("-->")) {
                handleTransition(line, col, text);
            } else {
                handleDescription(line, col, text);
            }
        }

        private void handleState(int line, int col, String rest) {
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, "state requires a state id");
            }
            if (rest.contains("<<")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: state annotations such as <<choice>>, <<fork>>, and <<join>> are not supported");
            }
            if (rest.contains(":::")) {
                throw new InternalParseException(line, col, "Unsupported syntax: state styles are not supported");
            }
            int brace = rest.indexOf('{');
            if (brace >= 0) {
                String after = rest.substring(brace + 1).trim();
                boolean emptyInline = after.equals("}");
                if (!after.isEmpty() && !emptyInline) {
                    throw new InternalParseException(line, col, "Unexpected text after '{' in composite state declaration");
                }
                String prefix = rest.substring(0, brace).trim();
                String description = null;
                String id;
                if (prefix.startsWith("\"")) {
                    ParsedDescription pd = parseQuotedDescription(prefix, line, col);
                    description = pd.description;
                    id = pd.id;
                } else {
                    if (prefix.contains(":")) {
                        throw new InternalParseException(line, col, "Invalid composite state declaration");
                    }
                    if (prefix.isEmpty() || prefix.chars().anyMatch(Character::isWhitespace)) {
                        throw new InternalParseException(line, col, "Invalid state id: " + prefix);
                    }
                    id = prefix;
                }
                declareCompositeState(id, description, line, col);
                if (emptyInline) {
                    stack.remove(stack.size() - 1);
                }
                return;
            }
            if (rest.startsWith("\"")) {
                ParsedDescription pd = parseQuotedDescription(rest, line, col);
                describeState(pd.id, pd.description, line, col);
                return;
            }
            int colon = rest.indexOf(':');
            if (colon >= 0) {
                String id = rest.substring(0, colon).trim();
                String desc = rest.substring(colon + 1).trim();
                if (id.isEmpty() || id.chars().anyMatch(Character::isWhitespace)) {
                    throw new InternalParseException(line, col, "Invalid state id: " + id);
                }
                if (desc.isEmpty()) {
                    throw new InternalParseException(line, col, "State description is empty");
                }
                describeState(id, desc, line, col);
                return;
            }
            if (rest.chars().anyMatch(Character::isWhitespace)) {
                throw new InternalParseException(line, col, "Invalid state declaration: state " + rest);
            }
            declareSimpleState(rest, line, col);
        }

        private ParsedDescription parseQuotedDescription(String text, int line, int col) {
            int close = text.indexOf('"', 1);
            if (close < 0) {
                throw new InternalParseException(line, col, "Unterminated state description");
            }
            String desc = text.substring(1, close);
            if (desc.trim().isEmpty()) {
                throw new InternalParseException(line, col, "State description is empty");
            }
            String after = text.substring(close + 1).trim();
            if (!isKeywordOrStarts(after, "as")) {
                throw new InternalParseException(line, col, "Expected 'as' followed by a state id");
            }
            String id = after.substring(2).trim();
            if (id.isEmpty() || id.chars().anyMatch(Character::isWhitespace)) {
                throw new InternalParseException(line, col, "Invalid state id: " + id);
            }
            return new ParsedDescription(desc, id);
        }

        private void handleNote(int line, int col, String rest) {
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, "note requires 'right of' or 'left of'");
            }
            if (isKeywordOrStarts(rest, "over")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: note over is not supported");
            }
            java.util.regex.Matcher m = NOTE_OF.matcher(rest);
            if (!m.matches()) {
                if (rest.chars().anyMatch(Character::isWhitespace)) {
                    String first = firstWord(rest);
                    if (!first.equalsIgnoreCase("right") && !first.equalsIgnoreCase("left")) {
                        throw new InternalParseException(line, col,
                                "Unsupported syntax: only note right of and note left of are supported");
                    }
                }
                throw new InternalParseException(line, col, "note requires 'right of' or 'left of'");
            }
            NoteSide side = m.group(1).equalsIgnoreCase("right") ? NoteSide.RIGHT : NoteSide.LEFT;
            String targetAndText = m.group(2).trim();
            if (targetAndText.isEmpty()) {
                throw new InternalParseException(line, col, "note requires a state id");
            }
            int colon = targetAndText.indexOf(':');
            String targetId;
            String inlineText = null;
            if (colon >= 0) {
                targetId = targetAndText.substring(0, colon).trim();
                inlineText = targetAndText.substring(colon + 1).trim();
            } else {
                targetId = targetAndText;
            }
            if (targetId.isEmpty() || targetId.chars().anyMatch(Character::isWhitespace)) {
                throw new InternalParseException(line, col, "Invalid state id in note: " + targetId);
            }
            if (targetId.contains(":::")) {
                throw new InternalParseException(line, col, "Unsupported syntax: state styles are not supported");
            }
            if (!isValidStateId(targetId)) {
                throw new InternalParseException(line, col, "Invalid state id in note: " + targetId);
            }
            StateBuilder target = ensureState(targetId, line, col, false);
            if (colon >= 0) {
                target.notes.add(new StateNote(side, inlineText, line, col));
            } else {
                openNote = new NoteBuilder(target, side, line, col);
            }
        }

        private void handleTransition(int line, int col, String text) {
            int arrow = text.indexOf("-->");
            String before = text.substring(0, arrow).trim();
            String after = text.substring(arrow + 3).trim();
            if (before.isEmpty()) {
                throw new InternalParseException(line, col, "Transition is missing a source state");
            }
            if (after.isEmpty()) {
                throw new InternalParseException(line, col, "Transition is missing a target state");
            }
            int colon = after.indexOf(':');
            if (colon >= 0 && after.substring(colon + 1).startsWith("::")) {
                throw new InternalParseException(line, col, "Unsupported syntax: state styles are not supported");
            }
            String targetPart;
            String label = null;
            if (colon >= 0) {
                targetPart = after.substring(0, colon).trim();
                String rawLabel = after.substring(colon + 1).trim();
                label = rawLabel.isEmpty() ? null : rawLabel;
            } else {
                targetPart = after.trim();
            }
            if (targetPart.isEmpty()) {
                throw new InternalParseException(line, col, "Transition is missing a target state");
            }
            if (before.contains(":::") || targetPart.contains(":::")) {
                throw new InternalParseException(line, col, "Unsupported syntax: state styles are not supported");
            }
            String fromId;
            if (before.equals("[*]")) {
                fromId = ScopeModel.START_ID;
                currentScope().hasStart = true;
            } else {
                if (before.chars().anyMatch(Character::isWhitespace)) {
                    throw new InternalParseException(line, col, "Invalid state id: " + before);
                }
                if (!isValidStateId(before)) {
                    throw new InternalParseException(line, col, "Invalid state id: " + before);
                }
                ensureState(before, line, col, true);
                fromId = before;
            }
            String toId;
            if (targetPart.equals("[*]")) {
                toId = ScopeModel.END_ID;
                currentScope().hasEnd = true;
            } else {
                if (targetPart.chars().anyMatch(Character::isWhitespace)) {
                    throw new InternalParseException(line, col, "Invalid state id: " + targetPart);
                }
                if (!isValidStateId(targetPart)) {
                    throw new InternalParseException(line, col, "Invalid state id: " + targetPart);
                }
                ensureState(targetPart, line, col, true);
                toId = targetPart;
            }
            if (transitionCount >= Limits.MAX_TRANSITIONS) {
                throw new MermaidRenderException("State diagram exceeds maximum transition count of "
                        + Limits.MAX_TRANSITIONS);
            }
            ScopeBuilder scope = currentScope();
            scope.transitions.add(new StateTransition(scope.transitions.size(), fromId, toId, label, line, col));
            transitionCount++;
        }

        private void handleDescription(int line, int col, String text) {
            int colon = text.indexOf(':');
            if (colon <= 0) {
                throw new InternalParseException(line, col, "Invalid state diagram statement");
            }
            String id = text.substring(0, colon).trim();
            if (text.substring(colon + 1).startsWith("::")) {
                throw new InternalParseException(line, col, "Unsupported syntax: state styles are not supported");
            }
            String desc = text.substring(colon + 1).trim();
            if (id.isEmpty() || id.chars().anyMatch(Character::isWhitespace)) {
                throw new InternalParseException(line, col, "Invalid state id: " + id);
            }
            if (!isValidStateId(id)) {
                throw new InternalParseException(line, col, "Invalid state id: " + id);
            }
            if (desc.isEmpty()) {
                throw new InternalParseException(line, col, "State description is empty");
            }
            describeState(id, desc, line, col);
        }

        StateModel finish() {
            if (openNote != null) {
                throw new InternalParseException(openNote.line, openNote.column, "Unterminated note block");
            }
            if (stack.size() > 1) {
                ScopeBuilder open = stack.get(stack.size() - 1);
                throw new InternalParseException(open.openLine, open.openColumn, "Unclosed composite state block");
            }
            if (allStates.isEmpty() && root.transitions.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "State diagram has no states");
            }
            return new StateModel(convert(root), stateCount);
        }

        private static ScopeModel convert(ScopeBuilder sb) {
            List<StateDef> defs = new ArrayList<>(sb.states.size());
            for (StateBuilder st : sb.states.values()) {
                ScopeModel body = st.body == null ? null : convert(st.body);
                defs.add(new StateDef(st.id, st.displayName, body, st.notes, st.line, st.column));
            }
            return new ScopeModel(sb.direction, defs, sb.transitions, sb.hasStart, sb.hasEnd);
        }

        private static String firstWord(String text) {
            int i = 0;
            while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            return text.substring(0, i);
        }
    }

    private record ParsedDescription(String description, String id) {
    }
}
