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
package io.github.naofum.mermaid4j.internal.gantt;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * gantt のパーサー。
 */
public final class GanttParser {

    private static final Pattern TASK_ID = Pattern.compile("[A-Za-z_][A-Za-z0-9_-]*");
    private static final Pattern DURATION = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)(ms|s|m|h|d|w)$");
    private static final Pattern DURATION_LIKE = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)([A-Za-z]+)$");

    private GanttParser() {
    }

    /**
     * 入力を解析する。
     */
    public static GanttModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "Gantt chart has no tasks");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0 || !toks[0].equalsIgnoreCase("gantt")) {
            throw new InternalParseException(header.number(), 1, "Expected 'gantt'");
        }
        if (toks.length > 1) {
            throw new InternalParseException(header.number(), 1, "Unexpected token after gantt: " + toks[1]);
        }

        List<RawLine> body = new ArrayList<>();
        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            int col = firstColumn(raw);
            String trimmedRaw = raw.trim();
            String text;
            if (isKeywordOrStarts(trimmedRaw, "axisFormat")) {
                // axisFormat の %% はリテラル % なので、行中コメントとして切り落とさない。
                text = trimmedRaw;
            } else {
                int comment = raw.indexOf("%%");
                text = (comment >= 0 ? raw.substring(0, comment) : raw).trim();
            }
            if (!text.isEmpty()) {
                body.add(new RawLine(line.number(), col, text));
            }
        }

        // 先に dateFormat / axisFormat を確定させる（どちらも最後の指定を全体に適用）。
        RawLine dateFormatLine = null;
        RawLine axisFormatLine = null;
        for (RawLine r : body) {
            if (isKeywordOrStarts(r.text, "dateFormat")) {
                dateFormatLine = r;
            } else if (isKeywordOrStarts(r.text, "axisFormat")) {
                axisFormatLine = r;
            }
        }
        GanttDatePattern datePattern = dateFormatLine == null
                ? GanttDatePattern.compile("YYYY-MM-DD", header.number(), 1)
                : GanttDatePattern.compile(dateFormatLine.text.substring("dateFormat".length()).trim(),
                        dateFormatLine.line, dateFormatLine.col);
        GanttAxisFormat axisFormat = axisFormatLine == null
                ? GanttAxisFormat.parse("%Y-%m-%d", header.number(), 1)
                : GanttAxisFormat.parse(axisFormatLine.text.substring("axisFormat".length()).trim(),
                        axisFormatLine.line, axisFormatLine.col);

        Set<DayOfWeek> excludedWeekdays = EnumSet.noneOf(DayOfWeek.class);
        Set<LocalDate> excludedDates = new LinkedHashSet<>();
        List<SectionBuilder> sections = new ArrayList<>();
        List<TaskRaw> rawTasks = new ArrayList<>();
        String title = null;
        int currentSection = -1;
        int lastExcludeLine = header.number();
        int lastExcludeCol = 1;

        for (RawLine r : body) {
            String text = r.text;
            if (isKeywordOrStarts(text, "dateFormat") || isKeywordOrStarts(text, "axisFormat")) {
                continue;
            }
            if (isKeywordOrStarts(text, "title")) {
                String rest = text.substring("title".length()).trim();
                if (rest.startsWith(":")) {
                    rest = rest.substring(1).trim();
                }
                title = rest.isEmpty() ? null : rest;
                continue;
            }
            if (isKeywordOrStarts(text, "excludes")) {
                String rest = text.substring("excludes".length()).trim();
                if (rest.isEmpty()) {
                    throw new InternalParseException(r.line, r.col, "excludes requires at least one token");
                }
                lastExcludeLine = r.line;
                lastExcludeCol = r.col;
                for (String token : rest.split("\\s+")) {
                    parseExcludeToken(token, r.line, r.col, datePattern, excludedWeekdays, excludedDates);
                }
                continue;
            }
            if (isKeywordOrStarts(text, "section")) {
                String rest = text.substring("section".length()).trim();
                if (rest.isEmpty()) {
                    throw new InternalParseException(r.line, r.col, "section requires a name");
                }
                sections.add(new SectionBuilder(rest, r.line, r.col));
                currentSection = sections.size() - 1;
                continue;
            }
            if (isUnsupportedDirective(text)) {
                throw new InternalParseException(r.line, r.col,
                        "Unsupported syntax: " + firstWord(text) + " is not supported");
            }
            if (currentSection < 0) {
                sections.add(new SectionBuilder("", r.line, r.col));
                currentSection = 0;
            }
            TaskRaw task = parseTask(r, datePattern, currentSection);
            if (rawTasks.size() >= Limits.MAX_GANTT_TASKS) {
                throw new MermaidRenderException("Gantt chart exceeds maximum task count of "
                        + Limits.MAX_GANTT_TASKS);
            }
            rawTasks.add(task);
        }

        if (rawTasks.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "Gantt chart has no tasks");
        }
        if (excludedWeekdays.size() >= 7) {
            throw new InternalParseException(lastExcludeLine, lastExcludeCol, "All weekdays are excluded");
        }
        WorkingCalendar calendar = new WorkingCalendar(excludedWeekdays, excludedDates);

        List<GanttSection> modelSections = new ArrayList<>(sections.size());
        for (SectionBuilder sb : sections) {
            modelSections.add(new GanttSection(sb.name, sb.line, sb.col));
        }
        Map<String, GanttTask> byId = new LinkedHashMap<>();
        List<GanttTask> tasks = new ArrayList<>();
        LocalDateTime previousEnd = null;
        long minAxis = Long.MAX_VALUE;
        long maxAxis = Long.MIN_VALUE;
        for (TaskRaw raw : rawTasks) {
            LocalDateTime start;
            List<String> deps = new ArrayList<>();
            if (raw.afterIds != null) {
                LocalDateTime maxEnd = null;
                for (String id : raw.afterIds) {
                    GanttTask ref = byId.get(id);
                    if (ref == null) {
                        throw new InternalParseException(raw.line, raw.col,
                                "Unknown task id in after: " + id);
                    }
                    if (maxEnd == null || ref.end().isAfter(maxEnd)) {
                        maxEnd = ref.end();
                    }
                    if (!deps.contains(id)) {
                        deps.add(id);
                    }
                }
                start = calendar.normalizeStart(maxEnd);
            } else if (raw.startDate != null) {
                start = calendar.normalizeStart(raw.startDate);
            } else {
                if (previousEnd == null) {
                    throw new InternalParseException(raw.line, raw.col,
                            "First task requires a start date or after dependency");
                }
                start = calendar.normalizeStart(previousEnd);
            }
            LocalDateTime end = raw.durationMs != null
                    ? calendar.addWorkingMillis(start, raw.durationMs)
                    : raw.endDate;
            if (end.getYear() < 1 || end.getYear() > 9999) {
                throw new InternalParseException(raw.line, raw.col, "Task date is out of supported range");
            }
            if (end.isBefore(start)) {
                throw new InternalParseException(raw.line, raw.col, "Task end must not be before start");
            }
            if (!raw.milestone && !end.isAfter(start)) {
                throw new InternalParseException(raw.line, raw.col, "Task end must be after start");
            }
            if (raw.id != null && byId.containsKey(raw.id)) {
                throw new InternalParseException(raw.line, raw.col, "Duplicate task id: " + raw.id);
            }
            GanttTask task = new GanttTask(tasks.size(), raw.id, raw.title, raw.sectionIndex,
                    raw.done, raw.active, raw.critical, raw.milestone, start, end, deps,
                    raw.line, raw.col);
            tasks.add(task);
            if (raw.id != null) {
                byId.put(raw.id, task);
            }
            previousEnd = end;
            minAxis = Math.min(minAxis, calendar.axisMillis(start));
            maxAxis = Math.max(maxAxis, calendar.axisMillis(end));
        }
        if (maxAxis - minAxis > Limits.MAX_GANTT_SPAN_DAYS * WorkingCalendar.DAY_MS) {
            throw new MermaidRenderException("Gantt chart date span exceeds maximum of "
                    + Limits.MAX_GANTT_SPAN_DAYS + " days");
        }
        return new GanttModel(title, modelSections, tasks, calendar, axisFormat);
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

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }

    private static boolean isUnsupportedDirective(String text) {
        for (String kw : List.of("tickInterval", "weekend", "todayMarker", "inclusiveEndDates", "topAxis",
                "displayMode", "accTitle", "accDescr", "classDef", "class", "style", "click", "linkStyle")) {
            if (isKeywordOrStarts(text, kw)) {
                return true;
            }
        }
        return false;
    }

    private static void parseExcludeToken(String token, int line, int col, GanttDatePattern datePattern,
                                          Set<DayOfWeek> excludedWeekdays, Set<LocalDate> excludedDates) {
        if (token.equalsIgnoreCase("weekends")) {
            excludedWeekdays.add(DayOfWeek.SATURDAY);
            excludedWeekdays.add(DayOfWeek.SUNDAY);
            return;
        }
        if (token.equalsIgnoreCase("weekdays")) {
            throw new InternalParseException(line, col,
                    "Unsupported syntax: excludes weekdays is not supported");
        }
        DayOfWeek dow = parseWeekday(token);
        if (dow != null) {
            excludedWeekdays.add(dow);
            return;
        }
        LocalDateTime dt = datePattern.parse(token, line, col);
        excludedDates.add(dt.toLocalDate());
    }

    private static DayOfWeek parseWeekday(String token) {
        return switch (token.toLowerCase(Locale.ROOT)) {
            case "sunday" -> DayOfWeek.SUNDAY;
            case "monday" -> DayOfWeek.MONDAY;
            case "tuesday" -> DayOfWeek.TUESDAY;
            case "wednesday" -> DayOfWeek.WEDNESDAY;
            case "thursday" -> DayOfWeek.THURSDAY;
            case "friday" -> DayOfWeek.FRIDAY;
            case "saturday" -> DayOfWeek.SATURDAY;
            default -> null;
        };
    }

    private static boolean isTag(String item) {
        String lower = item.toLowerCase(Locale.ROOT);
        return lower.equals("done") || lower.equals("active") || lower.equals("crit")
                || lower.equals("milestone");
    }

    private static TaskRaw parseTask(RawLine r, GanttDatePattern datePattern, int sectionIndex) {
        String text = r.text;
        int colon = text.indexOf(':');
        if (colon < 0) {
            throw new InternalParseException(r.line, r.col, "Invalid gantt statement");
        }
        String title = text.substring(0, colon).trim();
        if (title.isEmpty()) {
            throw new InternalParseException(r.line, r.col, "Task title is empty");
        }
        String metadata = text.substring(colon + 1).trim();
        if (metadata.isEmpty()) {
            throw new InternalParseException(r.line, r.col, "Task metadata is empty");
        }
        List<String> items = new ArrayList<>();
        for (String part : metadata.split(",", -1)) {
            String item = part.trim();
            if (item.isEmpty()) {
                throw new InternalParseException(r.line, r.col, "Empty task metadata item");
            }
            items.add(item);
        }
        boolean done = false;
        boolean active = false;
        boolean crit = false;
        boolean milestone = false;
        int pos = 0;
        while (pos < items.size() && isTag(items.get(pos))) {
            switch (items.get(pos).toLowerCase(Locale.ROOT)) {
                case "done" -> done = true;
                case "active" -> active = true;
                case "crit" -> crit = true;
                case "milestone" -> milestone = true;
                default -> {
                }
            }
            pos++;
        }
        List<String> rest = items.subList(pos, items.size());
        if (rest.isEmpty()) {
            throw new InternalParseException(r.line, r.col, "Task requires duration or end date");
        }
        for (String item : rest) {
            if (isTag(item)) {
                throw new InternalParseException(r.line, r.col,
                        "Task tags must be specified first: " + item);
            }
        }
        if (rest.size() > 3) {
            throw new InternalParseException(r.line, r.col, "Too many task metadata items");
        }
        String id = null;
        String startSpec = null;
        String endSpec;
        if (rest.size() == 1) {
            endSpec = rest.get(0);
        } else if (rest.size() == 2) {
            startSpec = rest.get(0);
            endSpec = rest.get(1);
        } else {
            id = rest.get(0);
            if (!TASK_ID.matcher(id).matches()) {
                throw new InternalParseException(r.line, r.col, "Invalid task id: " + id);
            }
            startSpec = rest.get(1);
            endSpec = rest.get(2);
        }

        LocalDateTime startDate = null;
        List<String> afterIds = null;
        if (startSpec != null) {
            String s = startSpec.trim();
            if (isKeywordOrStarts(s, "until")) {
                throw new InternalParseException(r.line, r.col,
                        "Unsupported syntax: 'until' dependencies are not supported");
            }
            if (isKeywordOrStarts(s, "after")) {
                String restIds = s.substring("after".length()).trim();
                if (restIds.isEmpty()) {
                    throw new InternalParseException(r.line, r.col, "after requires at least one task id");
                }
                afterIds = new ArrayList<>();
                for (String idToken : restIds.split("\\s+")) {
                    if (!TASK_ID.matcher(idToken).matches()) {
                        throw new InternalParseException(r.line, r.col,
                                "Invalid task id in after: " + idToken);
                    }
                    afterIds.add(idToken);
                }
            } else {
                startDate = datePattern.parse(s, r.line, r.col);
            }
        }

        String endText = endSpec.trim();
        if (isKeywordOrStarts(endText, "until")) {
            throw new InternalParseException(r.line, r.col,
                    "Unsupported syntax: 'until' dependencies are not supported");
        }
        Long durationMs = null;
        LocalDateTime endDate = null;
        Matcher dm = DURATION.matcher(endText);
        if (dm.matches()) {
            double amount = Double.parseDouble(dm.group(1));
            long factor = durationFactor(dm.group(2));
            double total = amount * factor;
            if (!Double.isFinite(total)
                    || total > Limits.MAX_GANTT_SPAN_DAYS * (double) WorkingCalendar.DAY_MS) {
                throw new MermaidRenderException("Gantt chart date span exceeds maximum of "
                        + Limits.MAX_GANTT_SPAN_DAYS + " days");
            }
            durationMs = Math.round(total);
        } else if (DURATION_LIKE.matcher(endText).matches()) {
            Matcher invalid = DURATION_LIKE.matcher(endText);
            invalid.matches();
            String unit = invalid.group(2);
            if (unit.equals("M") || unit.equals("y")) {
                throw new InternalParseException(r.line, r.col,
                        "Unsupported syntax: duration unit " + unit + " is not supported");
            }
            throw new InternalParseException(r.line, r.col, "Invalid duration: " + endText);
        } else {
            endDate = datePattern.parse(endText, r.line, r.col);
        }
        return new TaskRaw(title, sectionIndex, done, active, crit, milestone, id, startDate, afterIds,
                durationMs, endDate, r.line, r.col);
    }

    private static long durationFactor(String unit) {
        return switch (unit) {
            case "ms" -> 1L;
            case "s" -> 1_000L;
            case "m" -> 60_000L;
            case "h" -> 3_600_000L;
            case "d" -> WorkingCalendar.DAY_MS;
            case "w" -> 7L * WorkingCalendar.DAY_MS;
            default -> throw new IllegalArgumentException("Unknown duration unit: " + unit);
        };
    }

    private record RawLine(int line, int col, String text) {
    }

    private static final class SectionBuilder {
        final String name;
        final int line;
        final int col;

        SectionBuilder(String name, int line, int col) {
            this.name = name;
            this.line = line;
            this.col = col;
        }
    }

    private static final class TaskRaw {
        final String title;
        final int sectionIndex;
        final boolean done;
        final boolean active;
        final boolean critical;
        final boolean milestone;
        final String id;
        final LocalDateTime startDate;
        final List<String> afterIds;
        final Long durationMs;
        final LocalDateTime endDate;
        final int line;
        final int col;

        TaskRaw(String title, int sectionIndex, boolean done, boolean active, boolean critical,
                boolean milestone, String id, LocalDateTime startDate, List<String> afterIds,
                Long durationMs, LocalDateTime endDate, int line, int col) {
            this.title = title;
            this.sectionIndex = sectionIndex;
            this.done = done;
            this.active = active;
            this.critical = critical;
            this.milestone = milestone;
            this.id = id;
            this.startDate = startDate;
            this.afterIds = afterIds;
            this.durationMs = durationMs;
            this.endDate = endDate;
            this.line = line;
            this.col = col;
        }
    }
}
