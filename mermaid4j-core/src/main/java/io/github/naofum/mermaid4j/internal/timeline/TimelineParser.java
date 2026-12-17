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
package io.github.naofum.mermaid4j.internal.timeline;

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
 * timeline のパーサー。
 */
public final class TimelineParser {

    private TimelineParser() {
    }

    private static final class SectionBuilder {
        final String name;
        final int line;
        final int column;
        final List<PeriodBuilder> periods = new ArrayList<>();

        SectionBuilder(String name, int line, int column) {
            this.name = name;
            this.line = line;
            this.column = column;
        }
    }

    private static final class PeriodBuilder {
        final String label;
        final int line;
        final int column;
        final List<TimelineEvent> events = new ArrayList<>();

        PeriodBuilder(String label, int line, int column) {
            this.label = label;
            this.line = line;
            this.column = column;
        }
    }

    /**
     * 入力を解析する。
     */
    public static TimelineModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Timeline has no time periods");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("timeline")) {
            throw new InternalParseException(header.number(), 1, "Expected 'timeline'");
        }
        if (toks.length > 2) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after timeline: " + toks[2]);
        }
        TimelineDirection direction = TimelineDirection.LR;
        if (toks.length == 2) {
            String dir = toks[1];
            if (dir.equalsIgnoreCase("LR")) {
                direction = TimelineDirection.LR;
            } else if (dir.equalsIgnoreCase("TD")) {
                direction = TimelineDirection.TD;
            } else {
                throw new InternalParseException(header.number(), 1,
                        "Unknown timeline direction: " + dir);
            }
        }
        String title = null;
        List<SectionBuilder> sections = new ArrayList<>();
        SectionBuilder currentSection = null;
        PeriodBuilder currentPeriod = null;
        int periodCount = 0;
        int eventCount = 0;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            if (trimmed.startsWith(":")) {
                if (currentPeriod == null) {
                    throw new InternalParseException(line.number(), col,
                            "Timeline event continuation requires a preceding time period");
                }
                eventCount = addEvents(currentPeriod, trimmed.substring(1), line.number(), col, eventCount);
                continue;
            }
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.startsWith("title:") || isKeywordOrStarts(trimmed, "title")) {
                String rest = lower.startsWith("title:")
                        ? trimmed.substring(6).trim()
                        : trimmed.substring(5).trim();
                if (rest.startsWith(":")) {
                    rest = rest.substring(1).trim();
                }
                title = rest;
                continue;
            }
            if (isKeywordOrStarts(trimmed, "section")) {
                String name = trimmed.substring("section".length()).trim();
                if (name.isEmpty()) {
                    throw new InternalParseException(line.number(), col,
                            "Timeline section requires a name");
                }
                if (sections.size() >= Limits.MAX_TIMELINE_SECTIONS) {
                    throw new MermaidRenderException("Timeline exceeds maximum section count of "
                            + Limits.MAX_TIMELINE_SECTIONS);
                }
                currentSection = new SectionBuilder(name, line.number(), col);
                sections.add(currentSection);
                currentPeriod = null;
                continue;
            }
            if (!trimmed.contains(":")) {
                throw new InternalParseException(line.number(), col,
                        "Timeline time period requires ':' and event");
            }
            String[] parts = trimmed.split(":", -1);
            String label = parts[0].trim();
            if (label.isEmpty()) {
                throw new InternalParseException(line.number(), col, "Timeline time period is empty");
            }
            if (periodCount >= Limits.MAX_TIMELINE_PERIODS) {
                throw new MermaidRenderException("Timeline exceeds maximum period count of "
                        + Limits.MAX_TIMELINE_PERIODS);
            }
            if (currentSection == null) {
                if (sections.size() >= Limits.MAX_TIMELINE_SECTIONS) {
                    throw new MermaidRenderException("Timeline exceeds maximum section count of "
                            + Limits.MAX_TIMELINE_SECTIONS);
                }
                currentSection = new SectionBuilder("", line.number(), col);
                sections.add(currentSection);
            }
            currentPeriod = new PeriodBuilder(label, line.number(), col);
            currentSection.periods.add(currentPeriod);
            periodCount++;
            eventCount = addEvents(currentPeriod, joinAfterFirstColon(trimmed), line.number(), col, eventCount);
        }
        if (periodCount == 0) {
            throw new InternalParseException(header.number(), 1, "Timeline has no time periods");
        }
        List<TimelineSection> built = new ArrayList<>();
        for (SectionBuilder sb : sections) {
            List<TimelinePeriod> periods = new ArrayList<>();
            for (PeriodBuilder pb : sb.periods) {
                periods.add(new TimelinePeriod(pb.label, pb.events, pb.line, pb.column));
            }
            built.add(new TimelineSection(sb.name, periods, sb.line, sb.column));
        }
        return new TimelineModel(direction, title, built);
    }

    private static String joinAfterFirstColon(String trimmed) {
        return trimmed.substring(trimmed.indexOf(':') + 1);
    }

    private static int addEvents(PeriodBuilder period, String rest, int line, int col, int eventCount) {
        String[] parts = rest.split(":", -1);
        for (String part : parts) {
            String text = part.trim();
            if (text.isEmpty()) {
                throw new InternalParseException(line, col, "Timeline event is empty");
            }
            if (eventCount >= Limits.MAX_TIMELINE_EVENTS) {
                throw new MermaidRenderException("Timeline exceeds maximum event count of "
                        + Limits.MAX_TIMELINE_EVENTS);
            }
            period.events.add(new TimelineEvent(text, line, col));
            eventCount++;
        }
        return eventCount;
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
