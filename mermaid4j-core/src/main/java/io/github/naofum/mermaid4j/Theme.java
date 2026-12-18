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

/**
 * 組み込みテーマ。
 */
public enum Theme {
    /** 既定のテーマ。白背景に淡い紫系のノード。 */
    DEFAULT("default"),
    /** 中立のテーマ。白背景にグレー系。 */
    NEUTRAL("neutral"),
    /** 森林をイメージした緑系のテーマ。 */
    FOREST("forest"),
    /** 暗い背景のテーマ。 */
    DARK("dark"),
    /** 色相を持たないライトのモノクロテーマ。 */
    REDUX("redux"),
    /** 色相を持たないダークのモノクロテーマ。 */
    REDUX_DARK("redux-dark"),
    /** {@code themeVariables} によるカスタマイズの出発点になるライトテーマ。 */
    BASE("base");

    private final String configName;

    Theme(String configName) {
        this.configName = configName;
    }

    /**
     * ソース内設定や md2doc4j のオプションで使う名前を返す。
     *
     * @return 小文字のテーマ名
     */
    public String configName() {
        return configName;
    }

    /**
     * 名前（大文字小文字を無視）からテーマを引く。
     *
     * @param name テーマ名
     * @return 見つかったテーマ。見つからなければ {@code null}
     */
    public static Theme fromName(String name) {
        if (name == null) {
            return null;
        }
        String normalized = name.trim().toLowerCase(java.util.Locale.ROOT);
        for (Theme theme : values()) {
            if (theme.configName.equals(normalized)) {
                return theme;
            }
        }
        return null;
    }
}
