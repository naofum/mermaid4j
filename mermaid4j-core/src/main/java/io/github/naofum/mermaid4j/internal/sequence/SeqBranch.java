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
package io.github.naofum.mermaid4j.internal.sequence;

import java.util.List;

/**
 * ALT / PAR の 1 区間。
 *
 * @param label  区間ラベル（先頭区間はブロックのラベル）
 * @param events イベント
 */
public record SeqBranch(String label, List<SeqEvent> events) {

    public SeqBranch {
        events = List.copyOf(events);
    }
}
