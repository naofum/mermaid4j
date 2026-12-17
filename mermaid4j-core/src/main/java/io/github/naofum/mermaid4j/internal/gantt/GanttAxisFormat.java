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

import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Gantt の axisFormat を検証し、日時を目盛りラベルへ整形する。
 */
public final class GanttAxisFormat {

    /**
     * 整形の構成要素。token が非 null なら {@code %X} の X、null なら literal。
     */
    private record Part(Character token, String literal) {
    }

    private final List<Part> parts;
    private final String spec;

    private GanttAxisFormat(List<Part> parts, String spec) {
        this.parts = List.copyOf(parts);
        this.spec = spec;
    }

    /**
     * axisFormat を検証して構文木を作る。
     */
    public static GanttAxisFormat parse(String spec, int line, int column) {
        if (spec == null || spec.trim().isEmpty()) {
            throw new InternalParseException(line, column, "axisFormat requires a format");
        }
        List<Part> parts = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        int i = 0;
        while (i < spec.length()) {
            char c = spec.charAt(i);
            if (c == '%') {
                if (i + 1 >= spec.length()) {
                    throw new InternalParseException(line, column, "Unsupported axisFormat token: %");
                }
                char token = spec.charAt(i + 1);
                if (!isSupported(token)) {
                    throw new InternalParseException(line, column,
                            "Unsupported axisFormat token: %" + token);
                }
                if (literal.length() > 0) {
                    parts.add(new Part(null, literal.toString()));
                    literal.setLength(0);
                }
                parts.add(new Part(token, null));
                i += 2;
            } else {
                literal.append(c);
                i++;
            }
        }
        if (literal.length() > 0) {
            parts.add(new Part(null, literal.toString()));
        }
        return new GanttAxisFormat(parts, spec);
    }

    private static boolean isSupported(char token) {
        return switch (token) {
            case '%', 'Y', 'y', 'm', 'd', 'e', 'b', 'B', 'a', 'H', 'M', 'S' -> true;
            default -> false;
        };
    }

    /** 元の書式文字列。 */
    public String spec() {
        return spec;
    }

    /** 日時を軸ラベル文字列へ整形する。月名・曜日は英語ロケールで固定する。 */
    public String format(LocalDateTime dateTime) {
        StringBuilder sb = new StringBuilder();
        for (Part part : parts) {
            if (part.token() == null) {
                sb.append(part.literal());
                continue;
            }
            switch (part.token()) {
                case '%' -> sb.append('%');
                case 'Y' -> sb.append(String.format(Locale.ROOT, "%04d", dateTime.getYear()));
                case 'y' -> sb.append(String.format(Locale.ROOT, "%02d", Math.floorMod(dateTime.getYear(), 100)));
                case 'm' -> sb.append(String.format(Locale.ROOT, "%02d", dateTime.getMonthValue()));
                case 'd' -> sb.append(String.format(Locale.ROOT, "%02d", dateTime.getDayOfMonth()));
                case 'e' -> sb.append(String.format(Locale.ROOT, "%2d", dateTime.getDayOfMonth()));
                case 'b' -> sb.append(dateTime.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
                case 'B' -> sb.append(dateTime.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
                case 'a' -> sb.append(dateTime.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
                case 'H' -> sb.append(String.format(Locale.ROOT, "%02d", dateTime.getHour()));
                case 'M' -> sb.append(String.format(Locale.ROOT, "%02d", dateTime.getMinute()));
                case 'S' -> sb.append(String.format(Locale.ROOT, "%02d", dateTime.getSecond()));
                default -> throw new IllegalStateException("Unsupported axisFormat token: " + part.token());
            }
        }
        return sb.toString();
    }
}
