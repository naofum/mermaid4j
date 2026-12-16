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

/**
 * 軸に平行な矩形（左上原点、y 下方向）。
 *
 * @param x      左
 * @param y      上
 * @param width  幅
 * @param height 高さ
 */
public record Rect(double x, double y, double width, double height) {

    public Rect {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(width) || !Double.isFinite(height)) {
            throw new IllegalArgumentException("Non-finite rect");
        }
    }

    public static Rect of(double x, double y, double width, double height) {
        return new Rect(x, y, width, height);
    }

    public static Rect centered(double cx, double cy, double width, double height) {
        return new Rect(cx - width / 2.0, cy - height / 2.0, width, height);
    }

    public double right() {
        return x + width;
    }

    public double bottom() {
        return y + height;
    }

    public double centerX() {
        return x + width / 2.0;
    }

    public double centerY() {
        return y + height / 2.0;
    }

    public Rect translate(double dx, double dy) {
        return new Rect(x + dx, y + dy, width, height);
    }

    public Rect expand(double dx, double dy) {
        return new Rect(x - dx, y - dy, width + 2 * dx, height + 2 * dy);
    }

    public Rect expand(double amount) {
        return expand(amount, amount);
    }

    public Rect withX(double newX) {
        return new Rect(newX, y, width, height);
    }

    public Rect withY(double newY) {
        return new Rect(x, newY, width, height);
    }

    public boolean contains(double px, double py) {
        return px >= x && px <= right() && py >= y && py <= bottom();
    }

    public boolean intersects(Rect other) {
        return x < other.right() && right() > other.x && y < other.bottom() && bottom() > other.y;
    }

    public boolean intersects(Rect other, double margin) {
        return x - margin < other.right() && right() + margin > other.x
                && y - margin < other.bottom() && bottom() + margin > other.y;
    }

    public static Rect union(Rect a, Rect b) {
        double minX = Math.min(a.x, b.x);
        double minY = Math.min(a.y, b.y);
        double maxX = Math.max(a.right(), b.right());
        double maxY = Math.max(a.bottom(), b.bottom());
        return new Rect(minX, minY, maxX - minX, maxY - minY);
    }

    /** 空矩形（union の初期値）。 */
    public static Rect empty() {
        return new Rect(0, 0, 0, 0);
    }
}
