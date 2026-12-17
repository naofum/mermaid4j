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
 * 対応する Mermaid 図の種類。
 *
 * <p>将来のバージョンで値が追加される可能性がある。</p>
 */
public enum DiagramType {
    /** {@code flowchart} / {@code graph}。 */
    FLOWCHART,
    /** {@code sequenceDiagram}。 */
    SEQUENCE,
    /** {@code pie}。 */
    PIE,
    /** {@code classDiagram} / {@code classDiagram-v2}。 */
    CLASS,
    /** {@code stateDiagram-v2} / {@code stateDiagram}。 */
    STATE,
    /** {@code erDiagram}。 */
    ER,
    /** {@code gantt}。 */
    GANTT,
    /** {@code mindmap}。 */
    MINDMAP,
    /** {@code journey}。 */
    JOURNEY,
    /** {@code gitGraph}。 */
    GITGRAPH,
    /** {@code timeline}。 */
    TIMELINE,
    /** {@code quadrantChart}。 */
    QUADRANTCHART,
    /** {@code requirementDiagram}。 */
    REQUIREMENT,
    /** C4 図（{@code C4Context} / {@code C4Container} / {@code C4Component} / {@code C4Dynamic} / {@code C4Deployment}）。 */
    C4,
    /** Sankey 図（{@code sankey-beta} / {@code sankey}）。 */
    SANKEY,
    /** XY Chart（{@code xychart} / {@code xychart-beta}）。 */
    XYCHART,
    /** Radar 図（{@code radar} / {@code radar-beta}）。 */
    RADAR,
    /** Treemap 図（{@code treemap} / {@code treemap-beta}）。 */
    TREEMAP,
    /** Block 図（{@code block} / {@code block-beta}）。 */
    BLOCK,
    /** Architecture 図（{@code architecture} / {@code architecture-beta}）。 */
    ARCHITECTURE,
    /** Packet 図（{@code packet} / {@code packet-beta}）。 */
    PACKET,
    /** Kanban 図（{@code kanban} / {@code kanban-beta}）。 */
    KANBAN
}
