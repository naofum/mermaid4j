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
package io.github.naofum.mermaid4j.internal.sequence;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.RenderWarning;
import io.github.naofum.mermaid4j.internal.color.ColorParser;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * sequenceDiagram のパーサー。
 */
public final class SequenceParser {

    private static final Pattern NUMBER = Pattern.compile("[0-9]+(\\.[0-9]{1,2})?");

    private SequenceParser() {
    }

    /**
     * 入力を解析する。
     */
    public static SequenceModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Sequence diagram has no participants");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("sequenceDiagram")) {
            throw new InternalParseException(header.number(), 1, "Expected 'sequenceDiagram'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after sequenceDiagram: " + toks[1]);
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
            int end = trimmed.length();
            while (end > 0 && trimmed.charAt(end - 1) == ';') {
                end--;
            }
            String text = trimmed.substring(0, end).trim();
            if (text.isEmpty()) {
                continue;
            }
            if (text.indexOf(';') >= 0) {
                throw new InternalParseException(line.number(), col,
                        "Unsupported syntax: semicolon-separated statements are not supported");
            }
            p.process(line.number(), col, text);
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

    private static final class PartInfo {
        final String id;
        final int index;
        String displayName;
        boolean actor;
        final boolean created;
        final int line;
        final int column;

        PartInfo(String id, int index, String displayName, boolean actor, boolean created, int line, int column) {
            this.id = id;
            this.index = index;
            this.displayName = displayName;
            this.actor = actor;
            this.created = created;
            this.line = line;
            this.column = column;
        }
    }

    private static final class BranchBuilder {
        final String label;
        final List<SeqEvent> events = new ArrayList<>();

        BranchBuilder(String label) {
            this.label = label;
        }
    }

    private interface Container {
        int line();

        int column();
    }

    private static final class BlockBuilder implements Container {
        final BlockKind kind;
        final String label;
        final int line;
        final int column;
        final List<BranchBuilder> branches = new ArrayList<>();
        BranchBuilder current;

        BlockBuilder(BlockKind kind, String label, int line, int column) {
            this.kind = kind;
            this.label = label;
            this.line = line;
            this.column = column;
        }

        @Override
        public int line() {
            return line;
        }

        @Override
        public int column() {
            return column;
        }
    }

    private static final class RectBuilder implements Container {
        final Rgba color;
        final int line;
        final int column;
        final List<SeqEvent> events = new ArrayList<>();

        RectBuilder(Rgba color, int line, int column) {
            this.color = color;
            this.line = line;
            this.column = column;
        }

        @Override
        public int line() {
            return line;
        }

        @Override
        public int column() {
            return column;
        }
    }

    private static final class BoxBuilder {
        final String title;
        final Rgba color;
        final int line;
        final int column;
        final List<Integer> participantIndices = new ArrayList<>();

        BoxBuilder(String title, Rgba color, int line, int column) {
            this.title = title;
            this.color = color;
            this.line = line;
            this.column = column;
        }
    }

    private record ArrowMatch(int position, SeqArrow arrow) {
    }

    private record ParticipantDecl(String id, String displayName) {
    }

    private static final class Parser {
        private final RenderContext ctx;
        private final List<RenderWarning> warnings;
        private final int headerLine;
        private final LinkedHashMap<String, PartInfo> participants = new LinkedHashMap<>();
        private final List<PartInfo> byIndex = new ArrayList<>();
        private final List<Container> stack = new ArrayList<>();
        private final BranchBuilder root = new BranchBuilder("");
        private final List<SeqBox> boxes = new ArrayList<>();
        private final Set<Integer> destroyed = new HashSet<>();
        private BoxBuilder currentBox;
        private String title;
        private boolean autonumber;
        private BigDecimal autoNext = BigDecimal.ONE;
        private BigDecimal autoStep = BigDecimal.ONE;
        private int eventCount;
        private int pendingCreateIdx = -1;
        private String pendingCreateId;
        private int pendingCreateLine;
        private int pendingCreateColumn;

        Parser(RenderContext ctx, int headerLine) {
            this.ctx = ctx;
            this.warnings = ctx.warnings();
            this.headerLine = headerLine;
        }

        private List<SeqEvent> currentEvents() {
            if (stack.isEmpty()) {
                return root.events;
            }
            Container top = stack.get(stack.size() - 1);
            if (top instanceof BlockBuilder block) {
                return block.current.events;
            }
            return ((RectBuilder) top).events;
        }

        private void addEvent(SeqEvent event, int line, int column) {
            eventCount++;
            if (eventCount > Limits.MAX_SEQUENCE_EVENTS) {
                throw new MermaidRenderException("Sequence diagram exceeds maximum event count of "
                        + Limits.MAX_SEQUENCE_EVENTS);
            }
            currentEvents().add(event);
        }

        private PartInfo partAt(int index) {
            return byIndex.get(index);
        }

        private int ensureParticipant(String id, String displayName, boolean actor, int line, int column,
                                      boolean explicit) {
            PartInfo existing = participants.get(id);
            if (existing != null) {
                if (explicit) {
                    existing.displayName = displayName;
                    existing.actor = actor;
                }
                return existing.index;
            }
            if (participants.size() >= Limits.MAX_SEQUENCE_PARTICIPANTS) {
                throw new MermaidRenderException("Sequence diagram exceeds maximum participant count of "
                        + Limits.MAX_SEQUENCE_PARTICIPANTS);
            }
            PartInfo info = new PartInfo(id, participants.size(), displayName == null ? id : displayName, actor,
                    false, line, column);
            participants.put(id, info);
            byIndex.add(info);
            return info.index;
        }

        private void requireAlive(int index, int line, int column) {
            if (destroyed.contains(index)) {
                throw new InternalParseException(line, column,
                        "Participant is already destroyed: " + partAt(index).id);
            }
        }

        private InternalParseException pendingCreateError() {
            return new InternalParseException(pendingCreateLine, pendingCreateColumn,
                    "create directive must be followed by a message to the created participant: " + pendingCreateId);
        }

        void process(int line, int col, String text) {
            if (pendingCreateIdx >= 0) {
                ArrowMatch match = findArrow(text);
                if (match == null) {
                    throw pendingCreateError();
                }
                handleMessage(text, match, line, col);
                return;
            }
            if (currentBox != null) {
                if (text.equalsIgnoreCase("end")) {
                    closeBox(line, col);
                } else if (startsKeyword(text, "participant") || startsKeyword(text, "actor")) {
                    boolean isActor = startsKeyword(text, "actor");
                    String rest = text.substring(isActor ? "actor".length() : "participant".length()).trim();
                    handleParticipant(rest, isActor, line, col);
                } else if (isKeywordOrStarts(text, "box")) {
                    throw new InternalParseException(line, col, "Nested box is not supported");
                } else {
                    throw new InternalParseException(line, col,
                            "Only participant declarations are allowed inside a box");
                }
                return;
            }
            String lower = text.toLowerCase(Locale.ROOT);
            if (lower.startsWith("title:") || isKeywordOrStarts(text, "title")) {
                String rest = lower.startsWith("title:")
                        ? text.substring(6).trim()
                        : text.substring(5).trim();
                if (rest.startsWith(":")) {
                    rest = rest.substring(1).trim();
                }
                title = rest.isEmpty() ? null : rest;
                return;
            }
            if (isKeywordOrStarts(text, "autonumber")) {
                handleAutonumber(text.substring("autonumber".length()).trim(), line, col);
                return;
            }
            if (startsKeyword(text, "participant") || startsKeyword(text, "actor")) {
                boolean isActor = lower.startsWith("actor");
                String rest = text.substring(isActor ? "actor".length() : "participant".length()).trim();
                handleParticipant(rest, isActor, line, col);
                return;
            }
            if (startsKeyword(text, "activate") || startsKeyword(text, "deactivate")) {
                boolean activate = lower.startsWith("activate");
                String rest = text.substring(activate ? "activate".length() : "deactivate".length()).trim();
                if (rest.isEmpty() || containsWhitespace(rest)) {
                    throw new InternalParseException(line, col, (activate ? "activate" : "deactivate")
                            + " requires a participant id");
                }
                int idx = ensureParticipant(rest, rest, false, line, col, false);
                requireAlive(idx, line, col);
                addEvent(new SeqActivation(idx, activate, line, col), line, col);
                return;
            }
            if (startsKeyword(text, "note")) {
                handleNote(text, line, col);
                return;
            }
            if (isKeywordOrStarts(text, "box")) {
                if (!stack.isEmpty()) {
                    throw new InternalParseException(line, col, "box cannot be nested inside a block or rect");
                }
                handleBox(text, line, col);
                return;
            }
            if (isKeywordOrStarts(text, "rect")) {
                handleRect(text, line, col);
                return;
            }
            if (isKeywordOrStarts(text, "create")) {
                handleCreate(text, line, col);
                return;
            }
            if (isKeywordOrStarts(text, "destroy")) {
                handleDestroy(text, line, col);
                return;
            }
            BlockKind blockKind = blockKind(text);
            if (blockKind != null) {
                String label = text.substring(blockKind.keyword().length()).trim();
                BlockBuilder b = new BlockBuilder(blockKind, label, line, col);
                BranchBuilder first = new BranchBuilder(label);
                b.branches.add(first);
                b.current = first;
                stack.add(b);
                return;
            }
            for (BlockKind kind : BlockKind.values()) {
                String sep = kind.separatorKeyword();
                if (sep != null && isKeywordOrStarts(text, sep)) {
                    handleSeparator(text, sep, line, col);
                    return;
                }
            }
            if (text.equalsIgnoreCase("end")) {
                if (stack.isEmpty()) {
                    throw new InternalParseException(line, col, "Unexpected 'end' without a block");
                }
                Container c = stack.remove(stack.size() - 1);
                if (c instanceof BlockBuilder b) {
                    List<SeqBranch> branches = new ArrayList<>();
                    for (BranchBuilder bb : b.branches) {
                        branches.add(new SeqBranch(bb.label, bb.events));
                    }
                    addEvent(new SeqBlock(b.kind, b.label, branches, b.line, b.column), line, col);
                } else if (c instanceof RectBuilder r) {
                    addEvent(new SeqRect(r.color, r.events, r.line, r.column), line, col);
                }
                return;
            }
            if (isKeywordOrStarts(text, "accTitle") || isKeywordOrStarts(text, "accDescr")) {
                String kw = firstWord(text);
                throw new InternalParseException(line, col, "Unsupported syntax: " + kw + " is not supported");
            }
            if (startsKeyword(text, "link") || startsKeyword(text, "links") || startsKeyword(text, "properties")
                    || startsKeyword(text, "details")) {
                warnings.add(new RenderWarning(WarningCodes.DIRECTIVE_IGNORED, line, col,
                        "Participant link directives are ignored"));
                return;
            }
            ArrowMatch match = findArrow(text);
            if (match == null) {
                if (looksLikeUnsupportedArrow(text)) {
                    throw new InternalParseException(line, col, "Unsupported syntax: this arrow type is not supported");
                }
                throw new InternalParseException(line, col, "Invalid sequence statement");
            }
            handleMessage(text, match, line, col);
        }

        private void handleAutonumber(String rest, int line, int col) {
            if (rest.isEmpty()) {
                autonumber = true;
                autoNext = BigDecimal.ONE;
                autoStep = BigDecimal.ONE;
                return;
            }
            if (rest.equalsIgnoreCase("off")) {
                autonumber = false;
                return;
            }
            String[] parts = rest.split("\\s+");
            if (parts.length > 2) {
                throw new InternalParseException(line, col, "Invalid autonumber arguments: " + rest);
            }
            BigDecimal start = parseDecimal(parts[0], line, col, "autonumber start");
            BigDecimal step = parts.length == 2 ? parseDecimal(parts[1], line, col, "autonumber increment")
                    : BigDecimal.ONE;
            if (start.signum() < 0) {
                throw new InternalParseException(line, col, "autonumber start must be zero or greater: " + parts[0]);
            }
            if (step.signum() <= 0) {
                throw new InternalParseException(line, col,
                        "autonumber increment must be greater than zero: " + parts[1]);
            }
            autonumber = true;
            autoNext = start;
            autoStep = step;
        }

        private BigDecimal parseDecimal(String token, int line, int col, String what) {
            if (!NUMBER.matcher(token).matches()) {
                throw new InternalParseException(line, col,
                        "Invalid " + what + ": " + token + " (use a decimal with up to 2 fractional digits)");
            }
            return new BigDecimal(token);
        }

        private void handleParticipant(String rest, boolean actor, int line, int col) {
            ParticipantDecl decl = parseParticipantDecl(rest, actor ? "actor" : "participant", line, col);
            if (currentBox != null) {
                if (participants.containsKey(decl.id())) {
                    throw new InternalParseException(line, col,
                            "Participant already declared outside the box: " + decl.id());
                }
            } else {
                PartInfo existing = participants.get(decl.id());
                if (existing != null) {
                    requireAlive(existing.index, line, col);
                }
            }
            int idx = ensureParticipant(decl.id(), decl.displayName(), actor, line, col, true);
            if (currentBox != null) {
                currentBox.participantIndices.add(idx);
            }
        }

        private ParticipantDecl parseParticipantDecl(String rest, String keyword, int line, int col) {
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, keyword + " requires an id");
            }
            String lowerRest = rest.toLowerCase(Locale.ROOT);
            int as = lowerRest.indexOf(" as ");
            String id;
            String display;
            if (as >= 0) {
                id = rest.substring(0, as).trim();
                display = rest.substring(as + 4).trim();
                if (display.isEmpty()) {
                    throw new InternalParseException(line, col, "Participant alias is empty");
                }
            } else {
                id = rest;
                display = rest;
            }
            if (id.isEmpty() || containsWhitespace(id)) {
                throw new InternalParseException(line, col, "Invalid participant id: " + id);
            }
            return new ParticipantDecl(id, display);
        }

        private void handleBox(String text, int line, int col) {
            String rest = text.substring("box".length()).trim();
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, "box requires a title or color");
            }
            String firstToken = firstTokenRespectingParens(rest);
            Rgba color = null;
            String title = rest;
            if (ColorParser.isValid(firstToken)) {
                color = ColorParser.parse(firstToken);
                title = rest.substring(firstToken.length()).trim();
            }
            currentBox = new BoxBuilder(title, color, line, col);
        }

        private static String firstTokenRespectingParens(String s) {
            int depth = 0;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '(') {
                    depth++;
                } else if (c == ')' && depth > 0) {
                    depth--;
                } else if (Character.isWhitespace(c) && depth == 0) {
                    return s.substring(0, i);
                }
            }
            return s;
        }

        private void closeBox(int line, int col) {
            if (currentBox.participantIndices.isEmpty()) {
                throw new InternalParseException(currentBox.line, currentBox.column,
                        "box must contain at least one participant");
            }
            boxes.add(new SeqBox(currentBox.title, currentBox.color, currentBox.participantIndices,
                    currentBox.line, currentBox.column));
            currentBox = null;
        }

        private void handleRect(String text, int line, int col) {
            String rest = text.substring("rect".length()).trim();
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, "rect requires a color");
            }
            Rgba color;
            try {
                color = ColorParser.parse(rest);
            } catch (IllegalArgumentException e) {
                throw new InternalParseException(line, col, "Invalid rect color: " + rest);
            }
            stack.add(new RectBuilder(color, line, col));
        }

        private void handleCreate(String text, int line, int col) {
            String rest = text.substring("create".length()).trim();
            boolean actor;
            if (startsKeyword(rest, "participant")) {
                actor = false;
                rest = rest.substring("participant".length()).trim();
            } else if (startsKeyword(rest, "actor")) {
                actor = true;
                rest = rest.substring("actor".length()).trim();
            } else {
                throw new InternalParseException(line, col,
                        "create must be followed by participant or actor");
            }
            ParticipantDecl decl = parseParticipantDecl(rest, actor ? "actor" : "participant", line, col);
            if (participants.containsKey(decl.id())) {
                throw new InternalParseException(line, col, "Participant already exists: " + decl.id());
            }
            if (participants.size() >= Limits.MAX_SEQUENCE_PARTICIPANTS) {
                throw new MermaidRenderException("Sequence diagram exceeds maximum participant count of "
                        + Limits.MAX_SEQUENCE_PARTICIPANTS);
            }
            PartInfo info = new PartInfo(decl.id(), participants.size(), decl.displayName(), actor, true,
                    line, col);
            participants.put(info.id, info);
            byIndex.add(info);
            pendingCreateIdx = info.index;
            pendingCreateId = info.id;
            pendingCreateLine = line;
            pendingCreateColumn = col;
        }

        private void handleDestroy(String text, int line, int col) {
            String rest = text.substring("destroy".length()).trim();
            if (rest.isEmpty() || containsWhitespace(rest)) {
                throw new InternalParseException(line, col, "destroy requires a participant id");
            }
            PartInfo info = participants.get(rest);
            if (info == null) {
                throw new InternalParseException(line, col, "Unknown participant in destroy: " + rest);
            }
            if (destroyed.contains(info.index)) {
                throw new InternalParseException(line, col, "Participant is already destroyed: " + rest);
            }
            destroyed.add(info.index);
            addEvent(new SeqDestroy(info.index, line, col), line, col);
        }

        private void handleSeparator(String text, String keyword, int line, int col) {
            BlockBuilder top = null;
            if (!stack.isEmpty() && stack.get(stack.size() - 1) instanceof BlockBuilder b) {
                top = b;
            }
            if (top == null || !keyword.equals(top.kind.separatorKeyword())) {
                throw new InternalParseException(line, col,
                        "'" + keyword + "' without a matching " + expectedBlockFor(keyword) + " block");
            }
            String label = text.substring(keyword.length()).trim();
            BranchBuilder b = new BranchBuilder(label);
            top.branches.add(b);
            top.current = b;
        }

        private static String expectedBlockFor(String separator) {
            return switch (separator) {
                case "else" -> "alt";
                case "and" -> "par";
                case "option" -> "critical";
                default -> separator;
            };
        }

        private void handleNote(String text, int line, int col) {
            int colon = text.indexOf(':');
            if (colon < 0) {
                throw new InternalParseException(line, col, "Note requires ':' and a text");
            }
            String head = text.substring(0, colon).trim();
            String label = text.substring(colon + 1).trim();
            String afterNote = head.substring("note".length()).trim();
            String lower = afterNote.toLowerCase(Locale.ROOT);
            NotePlacement placement;
            String targets;
            if (lower.startsWith("left of ")) {
                placement = NotePlacement.LEFT_OF;
                targets = afterNote.substring("left of ".length()).trim();
            } else if (lower.startsWith("right of ")) {
                placement = NotePlacement.RIGHT_OF;
                targets = afterNote.substring("right of ".length()).trim();
            } else if (lower.startsWith("over ")) {
                placement = NotePlacement.OVER;
                targets = afterNote.substring("over ".length()).trim();
            } else {
                throw new InternalParseException(line, col, "Note must be 'left of', 'right of', or 'over'");
            }
            if (targets.isEmpty()) {
                throw new InternalParseException(line, col, "Note target is missing");
            }
            List<Integer> indices = new ArrayList<>();
            if (placement == NotePlacement.OVER) {
                String[] parts = targets.split(",", -1);
                if (parts.length < 1 || parts.length > 2) {
                    throw new InternalParseException(line, col, "Note over supports one or two participants");
                }
                for (String part : parts) {
                    String id = part.trim();
                    if (id.isEmpty() || containsWhitespace(id)) {
                        throw new InternalParseException(line, col, "Invalid note target: " + id);
                    }
                    int idx = ensureParticipant(id, id, false, line, col, false);
                    requireAlive(idx, line, col);
                    indices.add(idx);
                }
            } else {
                if (targets.contains(",") || containsWhitespace(targets)) {
                    throw new InternalParseException(line, col, "Invalid note target: " + targets);
                }
                int idx = ensureParticipant(targets, targets, false, line, col, false);
                requireAlive(idx, line, col);
                indices.add(idx);
            }
            addEvent(new SeqNote(placement, indices, label, line, col), line, col);
        }

        private ArrowMatch findArrow(String text) {
            int arrowPos = -1;
            SeqArrow arrow = null;
            for (SeqArrow a : SeqArrow.LONGEST_FIRST) {
                int idx = text.indexOf(a.token());
                if (idx > 0 && (arrowPos < 0 || idx < arrowPos
                        || (idx == arrowPos && a.token().length() > arrow.token().length()))) {
                    arrowPos = idx;
                    arrow = a;
                }
            }
            return arrow == null ? null : new ArrowMatch(arrowPos, arrow);
        }

        private void handleMessage(String text, ArrowMatch match, int line, int col) {
            int arrowPos = match.position();
            SeqArrow arrow = match.arrow();
            String from = text.substring(0, arrowPos).trim();
            if (from.isEmpty() || containsWhitespace(from)) {
                throw new InternalParseException(line, col, "Invalid message sender: " + from);
            }
            int p = arrowPos + arrow.token().length();
            while (p < text.length() && Character.isWhitespace(text.charAt(p))) {
                p++;
            }
            char activation = 0;
            if (p < text.length() && (text.charAt(p) == '+' || text.charAt(p) == '-')) {
                activation = text.charAt(p);
                p++;
                while (p < text.length() && Character.isWhitespace(text.charAt(p))) {
                    p++;
                }
            }
            int colon = text.indexOf(':', p);
            if (colon < 0) {
                throw new InternalParseException(line, col, "Message requires ':' and a label");
            }
            String to = text.substring(p, colon).trim();
            if (to.isEmpty() || containsWhitespace(to)) {
                throw new InternalParseException(line, col, "Invalid message target: " + to);
            }
            if (from.endsWith("()") || to.startsWith("()")) {
                throw new InternalParseException(line, col,
                        "Unsupported syntax: central connections are not supported");
            }
            String label = text.substring(colon + 1).trim();
            if (pendingCreateIdx >= 0) {
                Integer toExisting = participants.containsKey(to) ? participants.get(to).index : null;
                if (toExisting == null || toExisting != pendingCreateIdx) {
                    throw pendingCreateError();
                }
            }
            int fromIdx = ensureParticipant(from, from, false, line, col, false);
            requireAlive(fromIdx, line, col);
            int toIdx = ensureParticipant(to, to, false, line, col, false);
            requireAlive(toIdx, line, col);
            boolean createsTarget = false;
            if (pendingCreateIdx >= 0) {
                if (toIdx != pendingCreateIdx) {
                    throw pendingCreateError();
                }
                if (fromIdx == toIdx) {
                    throw new InternalParseException(pendingCreateLine, pendingCreateColumn,
                            "create directive must be followed by a message from another participant to: "
                                    + pendingCreateId);
                }
                createsTarget = true;
                pendingCreateIdx = -1;
                pendingCreateId = null;
            }
            String seq = null;
            if (autonumber) {
                seq = formatDecimal(autoNext);
                autoNext = autoNext.add(autoStep);
            }
            addEvent(new SeqMessage(fromIdx, toIdx, arrow, activation, label, seq, createsTarget, line, col),
                    line, col);
        }

        private static String formatDecimal(BigDecimal value) {
            return value.stripTrailingZeros().toPlainString();
        }

        private BlockKind blockKind(String text) {
            for (BlockKind k : BlockKind.values()) {
                if (isKeywordOrStarts(text, k.keyword())) {
                    return k;
                }
            }
            return null;
        }

        SequenceModel finish() {
            if (pendingCreateIdx >= 0) {
                throw pendingCreateError();
            }
            if (currentBox != null) {
                throw new InternalParseException(currentBox.line, currentBox.column, "Unclosed box");
            }
            if (!stack.isEmpty()) {
                Container top = stack.get(stack.size() - 1);
                String name;
                if (top instanceof BlockBuilder b) {
                    name = b.kind.keyword();
                } else {
                    name = "rect";
                }
                throw new InternalParseException(top.line(), top.column(), "Unclosed " + name + " block");
            }
            if (participants.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "Sequence diagram has no participants");
            }
            List<Participant> list = new ArrayList<>();
            for (PartInfo info : byIndex) {
                list.add(new Participant(info.index, info.id, info.displayName, info.actor, info.created,
                        info.line, info.column));
            }
            return new SequenceModel(title, list, boxes, root.events, headerLine);
        }
    }

    private static boolean startsKeyword(String text, String keyword) {
        if (text.length() <= keyword.length()) {
            return false;
        }
        if (!text.regionMatches(true, 0, keyword, 0, keyword.length())) {
            return false;
        }
        return Character.isWhitespace(text.charAt(keyword.length()));
    }

    private static boolean isKeywordOrStarts(String text, String keyword) {
        return text.equalsIgnoreCase(keyword) || startsKeyword(text, keyword);
    }

    private static boolean containsWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static boolean looksLikeUnsupportedArrow(String text) {
        return text.contains("-|") || text.contains("|-") || text.contains("-/") || text.contains("/-")
                || text.contains("-\\") || text.contains("\\-");
    }

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }
}
