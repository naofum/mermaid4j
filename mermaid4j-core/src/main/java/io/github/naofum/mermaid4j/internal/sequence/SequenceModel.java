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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * シーケンス図の確定モデル。
 */
public final class SequenceModel {

    private final String title;
    private final List<Participant> participants;
    private final List<SeqBox> boxes;
    private final List<SeqEvent> events;
    private final Map<String, Integer> indexById;
    private final int headerLine;

    SequenceModel(String title, List<Participant> participants, List<SeqBox> boxes, List<SeqEvent> events,
                  int headerLine) {
        this.title = title;
        this.participants = List.copyOf(participants);
        this.boxes = List.copyOf(boxes);
        this.events = List.copyOf(events);
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Participant p : participants) {
            map.put(p.id(), p.index());
        }
        this.indexById = Map.copyOf(map);
        this.headerLine = headerLine;
    }

    public String title() {
        return title;
    }

    public List<Participant> participants() {
        return participants;
    }

    public List<SeqBox> boxes() {
        return boxes;
    }

    public List<SeqEvent> events() {
        return events;
    }

    public int headerLine() {
        return headerLine;
    }

    public int indexOf(String id) {
        Integer i = indexById.get(id);
        return i == null ? -1 : i;
    }

    public Participant participant(int index) {
        return participants.get(index);
    }
}
