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
package io.github.naofum.mermaid4j.internal.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * ロケール非依存の数値整形。
 */
public final class NumFmt {

    private NumFmt() {
    }

    /** 小数 2 桁に丸め、末尾の 0 を落とした文字列。 */
    public static String coord(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Non-finite coordinate");
        }
        BigDecimal bd = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        if (bd.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        return bd.toPlainString();
    }

    /** 0〜1 の小数を桁数を保って整形する（opacity 用）。 */
    public static String opacity(double value) {
        if (!Double.isFinite(value)) {
            return "1";
        }
        double clamped = Math.max(0.0, Math.min(1.0, value));
        BigDecimal bd = BigDecimal.valueOf(clamped).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros();
        if (bd.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        return bd.toPlainString();
    }
}
