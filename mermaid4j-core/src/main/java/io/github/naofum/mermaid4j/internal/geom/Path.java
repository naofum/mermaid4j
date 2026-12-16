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
package io.github.naofum.mermaid4j.internal.geom;

import java.util.ArrayList;
import java.util.List;

/**
 * 直線・2 次ベジェ・3 次ベジェ・閉路からなるパス。
 */
public final class Path {

    /** パスセグメント。 */
    public sealed interface Segment permits MoveTo, LineTo, QuadTo, CubicTo, Close {
    }

    public record MoveTo(double x, double y) implements Segment {
    }

    public record LineTo(double x, double y) implements Segment {
    }

    public record QuadTo(double cx, double cy, double x, double y) implements Segment {
    }

    public record CubicTo(double c1x, double c1y, double c2x, double c2y, double x, double y) implements Segment {
    }

    public record Close() implements Segment {
    }

    private final List<Segment> segments;

    private Path(List<Segment> segments) {
        this.segments = List.copyOf(segments);
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<Segment> segments() {
        return segments;
    }

    public boolean isEmpty() {
        return segments.isEmpty();
    }

    /** パスの組み立て。 */
    public static final class Builder {
        private final List<Segment> segments = new ArrayList<>();

        public Builder moveTo(double x, double y) {
            segments.add(new MoveTo(x, y));
            return this;
        }

        public Builder lineTo(double x, double y) {
            segments.add(new LineTo(x, y));
            return this;
        }

        public Builder quadTo(double cx, double cy, double x, double y) {
            segments.add(new QuadTo(cx, cy, x, y));
            return this;
        }

        public Builder cubicTo(double c1x, double c1y, double c2x, double c2y, double x, double y) {
            segments.add(new CubicTo(c1x, c1y, c2x, c2y, x, y));
            return this;
        }

        public Builder close() {
            segments.add(new Close());
            return this;
        }

        public Path build() {
            return new Path(new ArrayList<>(segments));
        }
    }
}
