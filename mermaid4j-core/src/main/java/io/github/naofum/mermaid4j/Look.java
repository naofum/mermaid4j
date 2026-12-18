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
package io.github.naofum.mermaid4j;

import java.util.Locale;

/**
 * 図の描画ルック。
 */
public enum Look {
    /** 既定のクリーンな描画。 */
    CLASSIC("classic"),
    /**
     * 手書き風の輪郭で描く。
     *
     * <p>対象は {@code flowchart}、{@code classDiagram}、{@code stateDiagram}、
     * {@code erDiagram}、{@code sequenceDiagram}。他の図種では {@code CLASSIC} として描く。</p>
     */
    HAND_DRAWN("handDrawn");

    private final String configName;

    Look(String configName) {
        this.configName = configName;
    }

    /**
     * ソース内設定や CLI で使う名前を返す。
     *
     * @return 設定名
     */
    public String configName() {
        return configName;
    }

    /**
     * 名前（大文字小文字を無視）からルックを引く。
     *
     * @param name ルック名
     * @return 見つかったルック。見つからなければ {@code null}
     */
    public static Look fromName(String name) {
        if (name == null) {
            return null;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (Look look : values()) {
            if (look.configName.toLowerCase(Locale.ROOT).equals(normalized)) {
                return look;
            }
        }
        return null;
    }
}
