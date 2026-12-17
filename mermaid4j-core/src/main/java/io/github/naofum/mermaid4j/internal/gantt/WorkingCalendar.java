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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * 除外日を圧縮した稼働時間軸（1 日 = 24 稼働時間）を扱う。
 *
 * <p>基準日時は 1970-01-01 00:00（稼働時間軸 0）。除外曜日・除外日付は幅 0 に写像する。</p>
 */
public final class WorkingCalendar {

    /** 1 稼働日のミリ秒数。 */
    public static final long DAY_MS = 86_400_000L;

    private static final LocalDate EPOCH = LocalDate.of(1970, 1, 1);
    private static final LocalDate MIN_DATE = LocalDate.of(1, 1, 1);
    private static final LocalDate HIGH_DATE = LocalDate.of(10000, 1, 1);

    private final EnumSet<DayOfWeek> excludedWeekdays;
    private final TreeSet<LocalDate> excludedDates;
    private final int weeklyExcludedCount;

    /**
     * @param excludedWeekdays 曜日単位の除外
     * @param excludedDates    個別日付の除外
     */
    public WorkingCalendar(Set<DayOfWeek> excludedWeekdays, Set<LocalDate> excludedDates) {
        this.excludedWeekdays = excludedWeekdays.isEmpty()
                ? EnumSet.noneOf(DayOfWeek.class)
                : EnumSet.copyOf(excludedWeekdays);
        TreeSet<LocalDate> effective = new TreeSet<>();
        if (excludedDates != null) {
            for (LocalDate date : excludedDates) {
                if (!this.excludedWeekdays.contains(date.getDayOfWeek())) {
                    effective.add(date);
                }
            }
        }
        this.excludedDates = effective;
        this.weeklyExcludedCount = this.excludedWeekdays.size();
    }

    /** 指定日の曜日・日付が除外されているか。 */
    public boolean isWorking(LocalDate date) {
        return !excludedWeekdays.contains(date.getDayOfWeek()) && !excludedDates.contains(date);
    }

    private long excludedWeekdaysBetween(LocalDate a, LocalDate b) {
        if (!a.isBefore(b) || weeklyExcludedCount == 0) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(a, b);
        long weeks = days / 7;
        int rem = (int) (days % 7);
        long excluded = weeks * weeklyExcludedCount;
        DayOfWeek dow = a.getDayOfWeek();
        for (int i = 0; i < rem; i++) {
            if (excludedWeekdays.contains(dow)) {
                excluded++;
            }
            dow = dow.plus(1);
        }
        return excluded;
    }

    private long excludedDatesBetween(LocalDate a, LocalDate b) {
        if (excludedDates.isEmpty() || !a.isBefore(b)) {
            return 0;
        }
        return excludedDates.subSet(a, true, b, false).size();
    }

    private long workingDaysBetween(LocalDate a, LocalDate b) {
        if (!a.isBefore(b)) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(a, b);
        return days - excludedWeekdaysBetween(a, b) - excludedDatesBetween(a, b);
    }

    /** 1970-01-01 を 0 とする稼働日インデックス。除外日は次の稼働日と同じ値になる。 */
    public long workingDaysSinceEpoch(LocalDate date) {
        if (!date.isBefore(EPOCH)) {
            return workingDaysBetween(EPOCH, date);
        }
        return -workingDaysBetween(date, EPOCH);
    }

    /** 日時を稼働時間軸のミリ秒へ写像する。除外日はその日の開始境界に写像する。 */
    public long axisMillis(LocalDateTime dateTime) {
        LocalDate date = dateTime.toLocalDate();
        long dayIndex = workingDaysSinceEpoch(date);
        if (!isWorking(date)) {
            return dayIndex * DAY_MS;
        }
        long millisOfDay = dateTime.toLocalTime().toNanoOfDay() / 1_000_000L;
        return dayIndex * DAY_MS + millisOfDay;
    }

    /** 稼働時間軸のミリ秒から日時へ戻す。 */
    public LocalDateTime fromAxisMillis(long axisMillis) {
        long dayIndex = Math.floorDiv(axisMillis, DAY_MS);
        long remainder = Math.floorMod(axisMillis, DAY_MS);
        LocalDate date = dateAtWorkingIndex(dayIndex);
        return LocalDateTime.of(date, LocalTime.ofNanoOfDay(remainder * 1_000_000L));
    }

    /**
     * 稼働日インデックスに対応する稼働日を返す。
     */
    private LocalDate dateAtWorkingIndex(long index) {
        long lowOffset = ChronoUnit.DAYS.between(EPOCH, MIN_DATE);
        long highOffset = ChronoUnit.DAYS.between(EPOCH, HIGH_DATE);
        if (workingDaysSinceEpoch(MIN_DATE) > index
                || workingDaysSinceEpoch(HIGH_DATE) <= index) {
            throw new MermaidRenderException("Gantt date is out of supported range");
        }
        long low = lowOffset;
        long high = highOffset;
        while (low < high) {
            long mid = low + (high - low) / 2;
            LocalDate candidate = EPOCH.plusDays(mid);
            if (workingDaysSinceEpoch(candidate) > index) {
                high = mid;
            } else {
                low = mid + 1;
            }
        }
        LocalDate date = EPOCH.plusDays(low);
        int guard = 0;
        while (!(isWorking(date) && workingDaysSinceEpoch(date) == index)) {
            date = date.minusDays(1);
            if (date.isBefore(MIN_DATE) || ++guard > 100) {
                throw new MermaidRenderException("Gantt date is out of supported range");
            }
        }
        return date;
    }

    /** 除外日にあたる開始日時を、時刻を保ったまま次の稼働日へ進める。 */
    public LocalDateTime normalizeStart(LocalDateTime start) {
        LocalDate date = start.toLocalDate();
        int guard = 0;
        while (!isWorking(date)) {
            date = date.plusDays(1);
            if (++guard > 1_000_000) {
                throw new MermaidRenderException("Unable to find a working day in gantt chart");
            }
        }
        return LocalDateTime.of(date, start.toLocalTime());
    }

    /** 稼働時間軸で durationMillis を加算する。 */
    public LocalDateTime addWorkingMillis(LocalDateTime start, long durationMillis) {
        LocalDateTime normalized = normalizeStart(start);
        long target;
        try {
            target = Math.addExact(axisMillis(normalized), durationMillis);
        } catch (ArithmeticException e) {
            throw new MermaidRenderException("Gantt date is out of supported range");
        }
        return fromAxisMillis(target);
    }
}
