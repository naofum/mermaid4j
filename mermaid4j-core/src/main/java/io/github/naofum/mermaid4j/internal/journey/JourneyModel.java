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

import java.util.List;

/**
 * ユーザージャーニーの確定モデル。
 */
public final class JourneyModel {

    private final String title;
    private final List<JourneySection> sections;

    JourneyModel(String title, List<JourneySection> sections) {
        this.title = title;
        this.sections = List.copyOf(sections);
    }

    /** 図固有のタイトル（指定なしは null、空指定は空文字）。 */
    public String title() {
        return title;
    }

    public List<JourneySection> sections() {
        return sections;
    }
}
