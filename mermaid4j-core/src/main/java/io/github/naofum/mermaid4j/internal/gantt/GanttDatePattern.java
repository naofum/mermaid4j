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

import io.github.naofum.mermaid4j.internal.common.InternalParseException;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gantt の入力日付書式（YYYY/YY, MM/M, DD/D, HH, mm, ss）を解析する。
 */
public final class GanttDatePattern {

    private enum Kind {
        YEAR4, YEAR2, MONTH2, MONTH1, DAY2, DAY1, HOUR2, MINUTE2, SECOND2
    }

    private final Pattern regex;
    private final List<Kind> kinds;
    private final String format;

    private GanttDatePattern(Pattern regex, List<Kind> kinds, String format) {
        this.regex = regex;
        this.kinds = List.copyOf(kinds);
        this.format = format;
    }

    /**
     * 入力書式を検証してコンパイルする。
     */
    public static GanttDatePattern compile(String format, int line, int column) {
        if (format == null || format.trim().isEmpty()) {
            throw new InternalParseException(line, column, "dateFormat requires a format");
        }
        String fmt = format.trim();
        StringBuilder regex = new StringBuilder();
        List<Kind> kinds = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();
        counts.put("year", 0);
        counts.put("month", 0);
        counts.put("day", 0);
        counts.put("hour", 0);
        counts.put("minute", 0);
        counts.put("second", 0);
        int i = 0;
        while (i < fmt.length()) {
            String token = null;
            Kind kind = null;
            if (fmt.startsWith("YYYY", i)) {
                token = "YYYY";
                kind = Kind.YEAR4;
            } else if (fmt.startsWith("YY", i)) {
                token = "YY";
                kind = Kind.YEAR2;
            } else if (fmt.startsWith("MM", i)) {
                token = "MM";
                kind = Kind.MONTH2;
            } else if (fmt.startsWith("DD", i)) {
                token = "DD";
                kind = Kind.DAY2;
            } else if (fmt.startsWith("HH", i)) {
                token = "HH";
                kind = Kind.HOUR2;
            } else if (fmt.startsWith("mm", i)) {
                token = "mm";
                kind = Kind.MINUTE2;
            } else if (fmt.startsWith("ss", i)) {
                token = "ss";
                kind = Kind.SECOND2;
            } else {
                char c = fmt.charAt(i);
                if (c == 'M') {
                    token = "M";
                    kind = Kind.MONTH1;
                } else if (c == 'D') {
                    token = "D";
                    kind = Kind.DAY1;
                } else if (Character.isLetter(c)) {
                    throw new InternalParseException(line, column, "Unsupported dateFormat token: " + c);
                }
            }
            if (kind != null) {
                String bucket = switch (kind) {
                    case YEAR4, YEAR2 -> "year";
                    case MONTH2, MONTH1 -> "month";
                    case DAY2, DAY1 -> "day";
                    case HOUR2 -> "hour";
                    case MINUTE2 -> "minute";
                    case SECOND2 -> "second";
                };
                int old = counts.get(bucket);
                if (old > 0) {
                    throw new InternalParseException(line, column,
                            "Duplicate dateFormat token for " + bucket + ": " + token);
                }
                counts.put(bucket, old + 1);
                kinds.add(kind);
                switch (kind) {
                    case YEAR4 -> regex.append("(\\d{4})");
                    case YEAR2 -> regex.append("(\\d{2})");
                    case MONTH2, DAY2, HOUR2, MINUTE2, SECOND2 -> regex.append("(\\d{2})");
                    case MONTH1, DAY1 -> regex.append("(\\d{1,2})");
                }
                i += token.length();
            } else {
                char c = fmt.charAt(i);
                if (Character.isWhitespace(c)) {
                    regex.append("\\s+");
                } else {
                    regex.append(Pattern.quote(String.valueOf(c)));
                }
                i++;
            }
        }
        if (counts.get("year") != 1 || counts.get("month") != 1 || counts.get("day") != 1) {
            throw new InternalParseException(line, column,
                    "dateFormat must include year, month, and day tokens");
        }
        return new GanttDatePattern(Pattern.compile(regex.toString()), kinds, fmt);
    }

    /** 元の入力書式。 */
    public String format() {
        return format;
    }

    /** 日付文字列を解析する。形式不一致や存在しない日付は行・列付きエラーにする。 */
    public LocalDateTime parse(String value, int line, int column) {
        String text = value == null ? "" : value.trim();
        Matcher m = regex.matcher(text);
        if (!m.matches()) {
            throw new InternalParseException(line, column,
                    "Invalid date '" + text + "' for dateFormat " + format);
        }
        int year = -1;
        int month = -1;
        int day = -1;
        int hour = 0;
        int minute = 0;
        int second = 0;
        for (int i = 0; i < kinds.size(); i++) {
            int v;
            try {
                v = Integer.parseInt(m.group(i + 1));
            } catch (NumberFormatException e) {
                throw new InternalParseException(line, column, "Invalid date: " + text);
            }
            switch (kinds.get(i)) {
                case YEAR4 -> year = v;
                case YEAR2 -> year = 2000 + v;
                case MONTH2, MONTH1 -> month = v;
                case DAY2, DAY1 -> day = v;
                case HOUR2 -> hour = v;
                case MINUTE2 -> minute = v;
                case SECOND2 -> second = v;
            }
        }
        if (year < 1 || year > 9999) {
            throw new InternalParseException(line, column, "Year out of range: " + year);
        }
        try {
            LocalDate date = LocalDate.of(year, month, day);
            LocalTime time = LocalTime.of(hour, minute, second);
            return LocalDateTime.of(date, time);
        } catch (DateTimeException e) {
            throw new InternalParseException(line, column, "Invalid date: " + text);
        }
    }
}
