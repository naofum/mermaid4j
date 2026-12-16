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
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.common.WarningCodes;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * sequenceDiagram のパーサー。
 */
public final class SequenceParser {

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
        if (ht.endsWith(";")) {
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

    private static final class PartInfo {
        final String id;
        final int index;
        String displayName;
        boolean actor;
        final int line;
        final int column;

        PartInfo(String id, int index, String displayName, boolean actor, int line, int column) {
            this.id = id;
            this.index = index;
            this.displayName = displayName;
            this.actor = actor;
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

    private static final class BlockBuilder {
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
    }

    private static final class Parser {
        private final RenderContext ctx;
        private final List<RenderWarning> warnings;
        private final int headerLine;
        private final LinkedHashMap<String, PartInfo> participants = new LinkedHashMap<>();
        private final List<BlockBuilder> stack = new ArrayList<>();
        private final BranchBuilder root = new BranchBuilder("");
        private String title;
        private boolean autonumber;
        private int autoCounter;
        private int eventCount;

        Parser(RenderContext ctx, int headerLine) {
            this.ctx = ctx;
            this.warnings = ctx.warnings();
            this.headerLine = headerLine;
        }

        private BranchBuilder currentBranch() {
            return stack.isEmpty() ? root : stack.get(stack.size() - 1).current;
        }

        private void addEvent(SeqEvent event, int line, int column) {
            eventCount++;
            if (eventCount > Limits.MAX_SEQUENCE_EVENTS) {
                throw new MermaidRenderException("Sequence diagram exceeds maximum event count of "
                        + Limits.MAX_SEQUENCE_EVENTS);
            }
            currentBranch().events.add(event);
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
            PartInfo info = new PartInfo(id, participants.size(), displayName == null ? id : displayName, actor, line, column);
            participants.put(id, info);
            return info.index;
        }

        void process(int line, int col, String text) {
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
                String rest = text.substring("autonumber".length()).trim();
                if (rest.isEmpty()) {
                    autonumber = true;
                    autoCounter = 0;
                } else if (rest.equalsIgnoreCase("off")) {
                    autonumber = false;
                } else {
                    throw new InternalParseException(line, col,
                            "Unsupported syntax: autonumber start/step values are not supported");
                }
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
                addEvent(new SeqActivation(idx, activate, line, col), line, col);
                return;
            }
            if (startsKeyword(text, "note")) {
                handleNote(text, line, col);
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
            if (isKeywordOrStarts(text, "else")) {
                BlockBuilder top = stack.isEmpty() ? null : stack.get(stack.size() - 1);
                if (top == null || top.kind != BlockKind.ALT) {
                    throw new InternalParseException(line, col, "'else' without a matching alt block");
                }
                String label = text.substring("else".length()).trim();
                BranchBuilder b = new BranchBuilder(label);
                top.branches.add(b);
                top.current = b;
                return;
            }
            if (isKeywordOrStarts(text, "and")) {
                BlockBuilder top = stack.isEmpty() ? null : stack.get(stack.size() - 1);
                if (top == null || top.kind != BlockKind.PAR) {
                    throw new InternalParseException(line, col, "'and' without a matching par block");
                }
                String label = text.substring("and".length()).trim();
                BranchBuilder b = new BranchBuilder(label);
                top.branches.add(b);
                top.current = b;
                return;
            }
            if (text.equalsIgnoreCase("end")) {
                if (stack.isEmpty()) {
                    throw new InternalParseException(line, col, "Unexpected 'end' without a block");
                }
                BlockBuilder b = stack.remove(stack.size() - 1);
                List<SeqBranch> branches = new ArrayList<>();
                for (BranchBuilder bb : b.branches) {
                    branches.add(new SeqBranch(bb.label, bb.events));
                }
                addEvent(new SeqBlock(b.kind, b.label, branches, b.line, b.column), line, col);
                return;
            }
            if (isKeywordOrStarts(text, "box") || isKeywordOrStarts(text, "critical") || isKeywordOrStarts(text, "break")
                    || isKeywordOrStarts(text, "rect") || isKeywordOrStarts(text, "create") || isKeywordOrStarts(text, "destroy")
                    || isKeywordOrStarts(text, "option") || isKeywordOrStarts(text, "accTitle") || isKeywordOrStarts(text, "accDescr")) {
                String kw = firstWord(text);
                throw new InternalParseException(line, col, "Unsupported syntax: " + kw + " is not supported");
            }
            if (startsKeyword(text, "link") || startsKeyword(text, "links") || startsKeyword(text, "properties")
                    || startsKeyword(text, "details")) {
                warnings.add(new RenderWarning(WarningCodes.DIRECTIVE_IGNORED, line, col,
                        "Participant link directives are ignored"));
                return;
            }
            handleMessage(text, line, col);
        }

        private void handleParticipant(String rest, boolean actor, int line, int col) {
            if (rest.isEmpty()) {
                throw new InternalParseException(line, col, (actor ? "actor" : "participant") + " requires an id");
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
            ensureParticipant(id, display, actor, line, col, true);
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
                    indices.add(ensureParticipant(id, id, false, line, col, false));
                }
            } else {
                if (targets.contains(",") || containsWhitespace(targets)) {
                    throw new InternalParseException(line, col, "Invalid note target: " + targets);
                }
                indices.add(ensureParticipant(targets, targets, false, line, col, false));
            }
            addEvent(new SeqNote(placement, indices, label, line, col), line, col);
        }

        private void handleMessage(String text, int line, int col) {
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
            if (arrow == null) {
                throw new InternalParseException(line, col, "Invalid sequence statement");
            }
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
            String label = text.substring(colon + 1).trim();
            int fromIdx = ensureParticipant(from, from, false, line, col, false);
            int toIdx = ensureParticipant(to, to, false, line, col, false);
            int num = autonumber ? ++autoCounter : 0;
            addEvent(new SeqMessage(fromIdx, toIdx, arrow, activation, label, num, line, col), line, col);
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
            if (!stack.isEmpty()) {
                BlockBuilder b = stack.get(stack.size() - 1);
                throw new InternalParseException(b.line, b.column,
                        "Unclosed " + b.kind.keyword() + " block");
            }
            if (participants.isEmpty()) {
                throw new InternalParseException(headerLine, 1, "Sequence diagram has no participants");
            }
            List<Participant> list = new ArrayList<>();
            for (PartInfo info : participants.values()) {
                list.add(new Participant(info.index, info.id, info.displayName, info.actor, info.line, info.column));
            }
            return new SequenceModel(title, list, root.events, headerLine);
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

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }
}
