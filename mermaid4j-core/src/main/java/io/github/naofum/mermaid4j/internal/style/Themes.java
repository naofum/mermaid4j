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
package io.github.naofum.mermaid4j.internal.style;

import io.github.naofum.mermaid4j.Theme;
import io.github.naofum.mermaid4j.internal.color.Rgba;

import java.util.List;

/**
 * 組み込み 4 テーマのパレット。
 */
public final class Themes {

    private static final List<Rgba> DEFAULT_PIE = colors(
            "#4e79a7", "#f28e2b", "#e15759", "#76b7b2", "#59a14f", "#edc948",
            "#b07aa1", "#ff9da7", "#9c755f", "#bab0ac", "#86bcb6", "#d37295");

    private static final List<Rgba> NEUTRAL_PIE = colors(
            "#6b8e9e", "#c49a6c", "#a86a6a", "#8fa88f", "#8a80a8", "#c9b26b",
            "#7d9aa8", "#b08c9e", "#9a8f80", "#a5a5a5", "#6f9a8d", "#c08b7a");

    private static final List<Rgba> FOREST_PIE = colors(
            "#4f8f3a", "#8ab84b", "#c9b458", "#2f7f6f", "#7aa6a1", "#d18b47",
            "#9c6b3f", "#6ca36b", "#b5cf6b", "#3f6b4a", "#e0c068", "#8c7a5b");

    private static final List<Rgba> DARK_PIE = colors(
            "#6ea8fe", "#f4a261", "#e76f51", "#64b5a6", "#8ac926", "#ffd166",
            "#b388eb", "#ff8fab", "#c9ada7", "#9aa5b1", "#5ec8e5", "#e5989b");

    private static final ThemePalette DEFAULT = new ThemePalette(
            Rgba.fromHex("#ffffff"), Rgba.fromHex("#333333"),
            Rgba.fromHex("#ececff"), Rgba.fromHex("#9370db"), Rgba.fromHex("#333333"),
            Rgba.fromHex("#333333"), Rgba.fromHex("#ffffff"),
            Rgba.fromHex("#ffffde"), Rgba.fromHex("#aaaa33"), Rgba.fromHex("#333333"),
            Rgba.fromHex("#fff5ad"), Rgba.fromHex("#aaaa33"),
            Rgba.fromHex("#eaeaff"), Rgba.fromHex("#666666"), Rgba.fromHex("#f4f4f4"),
            Rgba.fromHex("#ffffff"), Rgba.fromHex("#666666"),
            Rgba.fromHex("#333333"), DEFAULT_PIE,
            Rgba.fromHex("#d5f5d5"), Rgba.fromHex("#2e7d32"),
            Rgba.fromHex("#dbeafe"), Rgba.fromHex("#1565c0"),
            Rgba.fromHex("#ffcdd2"), Rgba.fromHex("#c62828"));

    private static final ThemePalette NEUTRAL = new ThemePalette(
            Rgba.fromHex("#ffffff"), Rgba.fromHex("#333333"),
            Rgba.fromHex("#eeeeee"), Rgba.fromHex("#666666"), Rgba.fromHex("#333333"),
            Rgba.fromHex("#666666"), Rgba.fromHex("#ffffff"),
            Rgba.fromHex("#f9f9f9"), Rgba.fromHex("#cccccc"), Rgba.fromHex("#333333"),
            Rgba.fromHex("#fff5ad"), Rgba.fromHex("#aaaa33"),
            Rgba.fromHex("#f0f0f0"), Rgba.fromHex("#666666"), Rgba.fromHex("#e4e4e4"),
            Rgba.fromHex("#ffffff"), Rgba.fromHex("#666666"),
            Rgba.fromHex("#333333"), NEUTRAL_PIE,
            Rgba.fromHex("#e3efe3"), Rgba.fromHex("#3f6b3f"),
            Rgba.fromHex("#dce7ef"), Rgba.fromHex("#3f5f7a"),
            Rgba.fromHex("#f4dede"), Rgba.fromHex("#8a3b3b"));

    private static final ThemePalette FOREST = new ThemePalette(
            Rgba.fromHex("#ffffff"), Rgba.fromHex("#2f3b2b"),
            Rgba.fromHex("#cde498"), Rgba.fromHex("#13540c"), Rgba.fromHex("#1f2a1b"),
            Rgba.fromHex("#13540c"), Rgba.fromHex("#ffffff"),
            Rgba.fromHex("#e8f5d0"), Rgba.fromHex("#7a9a5b"), Rgba.fromHex("#2f3b2b"),
            Rgba.fromHex("#fff7c2"), Rgba.fromHex("#b59b2c"),
            Rgba.fromHex("#e3f0c8"), Rgba.fromHex("#4f6b3a"), Rgba.fromHex("#edf5df"),
            Rgba.fromHex("#ffffff"), Rgba.fromHex("#5c7a45"),
            Rgba.fromHex("#2f3b2b"), FOREST_PIE,
            Rgba.fromHex("#d9f0c4"), Rgba.fromHex("#2f6b1f"),
            Rgba.fromHex("#d6e8f5"), Rgba.fromHex("#2d5a7a"),
            Rgba.fromHex("#f7d6c4"), Rgba.fromHex("#a23b1f"));

    private static final ThemePalette DARK = new ThemePalette(
            Rgba.fromHex("#1f2020"), Rgba.fromHex("#e0e0e0"),
            Rgba.fromHex("#3a3f5c"), Rgba.fromHex("#a6a6e8"), Rgba.fromHex("#f0f0f0"),
            Rgba.fromHex("#cfcfcf"), Rgba.fromHex("#1f2020"),
            Rgba.fromHex("#2c3142"), Rgba.fromHex("#7f88ad"), Rgba.fromHex("#e0e0e0"),
            Rgba.fromHex("#4a4426"), Rgba.fromHex("#b3a85c"),
            Rgba.fromHex("#343a52"), Rgba.fromHex("#9aa3c7"), Rgba.fromHex("#565d7a"),
            Rgba.fromHex("#252938"), Rgba.fromHex("#7f88ad"),
            Rgba.fromHex("#f3f3f3"), DARK_PIE,
            Rgba.fromHex("#2e4a36"), Rgba.fromHex("#7bd88f"),
            Rgba.fromHex("#2e405a"), Rgba.fromHex("#7fb3ff"),
            Rgba.fromHex("#5a2f33"), Rgba.fromHex("#ff8a8a"));

    private Themes() {
    }

    public static ThemePalette of(Theme theme) {
        return switch (theme == null ? Theme.DEFAULT : theme) {
            case DEFAULT -> DEFAULT;
            case NEUTRAL -> NEUTRAL;
            case FOREST -> FOREST;
            case DARK -> DARK;
        };
    }

    private static List<Rgba> colors(String... hex) {
        return java.util.Arrays.stream(hex).map(Rgba::fromHex).toList();
    }
}
