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
package io.github.naofum.mermaid4j.internal.journey;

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
 * journey のパーサー。
 */
public final class JourneyParser {

    private JourneyParser() {
    }

    private static final class SectionBuilder {
        final String name;
        final int line;
        final int column;
        final List<JourneyTask> tasks = new ArrayList<>();

        SectionBuilder(String name, int line, int column) {
            this.name = name;
            this.line = line;
            this.column = column;
        }
    }

    /**
     * 入力を解析する。
     */
    public static JourneyModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Journey has no tasks");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        while (ht.endsWith(";")) {
            ht = ht.substring(0, ht.length() - 1).trim();
        }
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("journey")) {
            throw new InternalParseException(header.number(), 1, "Expected 'journey'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after journey: " + toks[1]);
        }
        String title = null;
        List<SectionBuilder> sections = new ArrayList<>();
        SectionBuilder current = null;
        int taskCount = 0;
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.startsWith("title:") || isKeywordOrStarts(trimmed, "title")) {
                String rest = lower.startsWith("title:")
                        ? trimmed.substring(6).trim()
                        : trimmed.substring(5).trim();
                if (rest.startsWith(":")) {
                    rest = rest.substring(1).trim();
                }
                title = rest.isEmpty() ? "" : rest;
                continue;
            }
            if (isKeywordOrStarts(trimmed, "section")) {
                String name = trimmed.substring("section".length()).trim();
                if (name.isEmpty()) {
                    throw new InternalParseException(line.number(), col, "Journey section requires a name");
                }
                if (sections.size() >= Limits.MAX_JOURNEY_SECTIONS) {
                    throw new MermaidRenderException("Journey exceeds maximum section count of "
                            + Limits.MAX_JOURNEY_SECTIONS);
                }
                current = new SectionBuilder(name, line.number(), col);
                sections.add(current);
                continue;
            }
            if (taskCount >= Limits.MAX_JOURNEY_TASKS) {
                throw new MermaidRenderException("Journey exceeds maximum task count of "
                        + Limits.MAX_JOURNEY_TASKS);
            }
            if (current == null) {
                if (sections.size() >= Limits.MAX_JOURNEY_SECTIONS) {
                    throw new MermaidRenderException("Journey exceeds maximum section count of "
                            + Limits.MAX_JOURNEY_SECTIONS);
                }
                current = new SectionBuilder("", line.number(), col);
                sections.add(current);
            }
            current.tasks.add(parseTask(trimmed, line.number(), col));
            taskCount++;
        }
        if (taskCount == 0) {
            throw new InternalParseException(header.number(), 1, "Journey has no tasks");
        }
        List<JourneySection> built = new ArrayList<>();
        for (SectionBuilder sb : sections) {
            built.add(new JourneySection(sb.name, sb.tasks, sb.line, sb.column));
        }
        return new JourneyModel(title, built);
    }

    private static JourneyTask parseTask(String text, int line, int col) {
        int first = text.indexOf(':');
        if (first < 0) {
            throw new InternalParseException(line, col, "Journey task requires ': score: actors'");
        }
        int second = text.indexOf(':', first + 1);
        if (second < 0) {
            throw new InternalParseException(line, col, "Journey task requires score and actors separated by ':'");
        }
        String title = text.substring(0, first).trim();
        if (title.isEmpty()) {
            throw new InternalParseException(line, col, "Journey task title is empty");
        }
        String scoreText = text.substring(first + 1, second).trim();
        if (!scoreText.matches("[1-5]")) {
            throw new InternalParseException(line, col,
                    "Journey score must be an integer between 1 and 5: " + scoreText);
        }
        int score = Integer.parseInt(scoreText);
        String actorsText = text.substring(second + 1).trim();
        if (actorsText.isEmpty()) {
            throw new InternalParseException(line, col, "Journey task requires at least one actor");
        }
        List<String> actors = new ArrayList<>();
        for (String part : actorsText.split(",", -1)) {
            String actor = part.trim();
            if (actor.isEmpty()) {
                throw new InternalParseException(line, col, "Journey actor is empty");
            }
            actors.add(actor);
        }
        return new JourneyTask(title, score, actors, line, col);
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
