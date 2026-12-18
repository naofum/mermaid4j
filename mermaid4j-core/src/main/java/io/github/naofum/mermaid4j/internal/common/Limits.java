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

/**
 * v0.1 の固定の資源上限。
 */
public final class Limits {

    public static final int MAX_SOURCE_CHARS = 1_048_576;
    public static final int MAX_FLOWCHART_NODES = 2_000;
    public static final int MAX_FLOWCHART_EDGES = 10_000;
    public static final int MAX_SEQUENCE_PARTICIPANTS = 500;
    public static final int MAX_SEQUENCE_EVENTS = 10_000;
    public static final int MAX_PIE_SLICES = 1_000;
    public static final int MAX_CLASSES = 1_000;
    public static final int MAX_CLASS_RELATIONS = 5_000;
    public static final int MAX_STATES = 1_000;
    public static final int MAX_TRANSITIONS = 5_000;
    public static final int MAX_ER_ENTITIES = 1_000;
    public static final int MAX_ER_RELATIONSHIPS = 5_000;
    public static final int MAX_GANTT_TASKS = 1_000;
    public static final int MAX_GANTT_SPAN_DAYS = 36_500;
    public static final int MAX_MINDMAP_NODES = 1_000;
    public static final int MAX_MINDMAP_DEPTH = 100;
    public static final int MAX_JOURNEY_TASKS = 500;
    public static final int MAX_JOURNEY_SECTIONS = 100;
    public static final int MAX_GITGRAPH_COMMITS = 1_000;
    public static final int MAX_GITGRAPH_BRANCHES = 100;
    public static final int MAX_TIMELINE_PERIODS = 500;
    public static final int MAX_TIMELINE_EVENTS = 1_000;
    public static final int MAX_TIMELINE_SECTIONS = 100;
    public static final int MAX_QUADRANT_POINTS = 1_000;
    public static final int MAX_QUADRANT_CLASSES = 200;
    public static final int MAX_REQUIREMENT_NODES = 1_000;
    public static final int MAX_REQUIREMENT_RELATIONSHIPS = 2_000;
    public static final int MAX_C4_ELEMENTS = 500;
    public static final int MAX_C4_BOUNDARIES = 100;
    public static final int MAX_C4_RELATIONSHIPS = 1_000;
    public static final int MAX_C4_BOUNDARY_DEPTH = 20;
    public static final int MAX_SANKEY_NODES = 1_000;
    public static final int MAX_SANKEY_LINKS = 5_000;
    public static final int MAX_XYCHART_CATEGORIES = 1_000;
    public static final int MAX_XYCHART_SERIES = 100;
    public static final int MAX_XYCHART_POINTS = 10_000;
    public static final int MAX_RADAR_AXES = 100;
    public static final int MAX_RADAR_CURVES = 100;
    public static final int MAX_RADAR_TICKS = 50;
    public static final int MAX_TREEMAP_NODES = 1_000;
    public static final int MAX_TREEMAP_DEPTH = 20;
    public static final int MAX_BLOCK_COUNT = 1_000;
    public static final int MAX_BLOCK_LINKS = 2_000;
    public static final int MAX_BLOCK_DEPTH = 20;
    public static final int MAX_BLOCK_COLUMNS = 100;
    public static final int MAX_ARCHITECTURE_GROUPS = 200;
    public static final int MAX_ARCHITECTURE_NODES = 1_000;
    public static final int MAX_ARCHITECTURE_EDGES = 2_000;
    public static final int MAX_ARCHITECTURE_DEPTH = 20;
    public static final int MAX_PACKET_FIELDS = 1_000;
    public static final int MAX_PACKET_BITS = 4_096;
    public static final int MAX_KANBAN_COLUMNS = 100;
    public static final int MAX_KANBAN_TASKS = 1_000;
    public static final int MAX_ICON_PACK_JSON = 33_554_432;
    public static final int MAX_ICON_BODY_CHARS = 65_536;
    public static final int MAX_ICON_ELEMENTS = 4_096;
    public static final int MAX_ICON_DEPTH = 32;
    public static final int MAX_ICON_PATH_SEGMENTS = 16_384;
    public static final int MAX_ICON_PACK_JSON_DEPTH = 64;
    public static final double MAX_LOGICAL_DIMENSION = 32_768.0;
    public static final int MAX_PNG_DIMENSION = 16_384;
    public static final long MAX_PNG_PIXELS = 64_000_000L;
    public static final double MIN_PNG_SCALE = 0.25;
    public static final double MAX_PNG_SCALE = 4.0;
    public static final double DEFAULT_PADDING = 16.0;

    private Limits() {
    }
}
