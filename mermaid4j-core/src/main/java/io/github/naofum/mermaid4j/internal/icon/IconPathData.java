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
package io.github.naofum.mermaid4j.internal.icon;

import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.geom.Path;

/**
 * SVG の path データ（d）を {@link Path} に変換する。
 */
final class IconPathData {

    private static final double MAX_INPUT_NUMBER = 1_000_000.0;
    private static final double MAX_COORDINATE = 100_000_000.0;

    private IconPathData() {
    }

    static Path parse(String data) {
        if (data.length() > Limits.MAX_ICON_BODY_CHARS) {
            throw new IconParseException("Icon path data exceeds maximum length of "
                    + Limits.MAX_ICON_BODY_CHARS + " characters");
        }
        return new Parser(data).parse();
    }

    private static final class Parser {
        private final String text;
        private final Path.Builder builder = Path.builder();
        private int pos;
        private int segmentCount;
        private double cx;
        private double cy;
        private double sx;
        private double sy;
        private boolean started;
        private char previousCommand;
        private double previousControlX;
        private double previousControlY;

        Parser(String text) {
            this.text = text;
        }

        Path parse() {
            skipSeparators();
            if (pos >= text.length()) {
                return builder.build();
            }
            while (true) {
                skipSeparators();
                if (pos >= text.length()) {
                    break;
                }
                char command = text.charAt(pos);
                if (!isCommand(command)) {
                    throw error("Expected path command at position " + pos);
                }
                pos++;
                char upper = Character.toUpperCase(command);
                if (!started && upper != 'M') {
                    throw error("Path data must start with moveto");
                }
                execute(command);
                skipSeparators();
            }
            return builder.build();
        }

        private void execute(char command) {
            char upper = Character.toUpperCase(command);
            boolean relative = Character.isLowerCase(command);
            switch (upper) {
                case 'M' -> parseMove(relative);
                case 'L' -> requireNumbers(() -> {
                    double x = readNumber();
                    double y = readNumber();
                    lineTo(relative ? cx + x : x, relative ? cy + y : y);
                });
                case 'H' -> requireNumbers(() -> {
                    double x = readNumber();
                    lineTo(relative ? cx + x : x, cy);
                });
                case 'V' -> requireNumbers(() -> {
                    double y = readNumber();
                    lineTo(cx, relative ? cy + y : y);
                });
                case 'C' -> requireNumbers(() -> {
                    double x1 = readNumber();
                    double y1 = readNumber();
                    double x2 = readNumber();
                    double y2 = readNumber();
                    double x = readNumber();
                    double y = readNumber();
                    if (relative) {
                        x1 += cx;
                        y1 += cy;
                        x2 += cx;
                        y2 += cy;
                        x += cx;
                        y += cy;
                    }
                    cubicTo(x1, y1, x2, y2, x, y);
                });
                case 'S' -> requireNumbers(() -> {
                    double x2 = readNumber();
                    double y2 = readNumber();
                    double x = readNumber();
                    double y = readNumber();
                    if (relative) {
                        x2 += cx;
                        y2 += cy;
                        x += cx;
                        y += cy;
                    }
                    double x1 = (previousCommand == 'C' || previousCommand == 'S')
                            ? 2.0 * cx - previousControlX : cx;
                    double y1 = (previousCommand == 'C' || previousCommand == 'S')
                            ? 2.0 * cy - previousControlY : cy;
                    cubicTo(x1, y1, x2, y2, x, y);
                });
                case 'Q' -> requireNumbers(() -> {
                    double x1 = readNumber();
                    double y1 = readNumber();
                    double x = readNumber();
                    double y = readNumber();
                    if (relative) {
                        x1 += cx;
                        y1 += cy;
                        x += cx;
                        y += cy;
                    }
                    quadTo(x1, y1, x, y);
                });
                case 'T' -> requireNumbers(() -> {
                    double x = readNumber();
                    double y = readNumber();
                    if (relative) {
                        x += cx;
                        y += cy;
                    }
                    double x1 = (previousCommand == 'Q' || previousCommand == 'T')
                            ? 2.0 * cx - previousControlX : cx;
                    double y1 = (previousCommand == 'Q' || previousCommand == 'T')
                            ? 2.0 * cy - previousControlY : cy;
                    quadTo(x1, y1, x, y);
                });
                case 'A' -> {
                    requireNumbers(() -> {
                        double rx = readNumber();
                        double ry = readNumber();
                        double rotation = readNumber();
                        boolean largeArc = readFlag();
                        boolean sweep = readFlag();
                        double x = readNumber();
                        double y = readNumber();
                        if (relative) {
                            x += cx;
                            y += cy;
                        }
                        arcTo(rx, ry, rotation, largeArc, sweep, x, y);
                    });
                    previousCommand = 'A';
                }
                case 'Z' -> {
                    builder.close();
                    countSegment();
                    cx = sx;
                    cy = sy;
                    previousCommand = 'Z';
                }
                default -> throw error("Unsupported path command: " + command);
            }
        }

        private void parseMove(boolean relative) {
            skipSeparators();
            if (!hasNumber()) {
                throw error("Path command requires numbers at position " + pos);
            }
            boolean first = true;
            while (true) {
                double x = readNumber();
                double y = readNumber();
                if (relative) {
                    x += cx;
                    y += cy;
                }
                if (first) {
                    checkCoordinate(x, y);
                    builder.moveTo(x, y);
                    countSegment();
                    cx = x;
                    cy = y;
                    sx = x;
                    sy = y;
                    started = true;
                    previousCommand = 'M';
                    first = false;
                } else {
                    lineTo(x, y);
                }
                skipSeparators();
                if (!hasNumber()) {
                    break;
                }
            }
        }

        private void requireNumbers(Runnable action) {
            skipSeparators();
            if (!hasNumber()) {
                throw error("Path command requires numbers at position " + pos);
            }
            while (true) {
                action.run();
                skipSeparators();
                if (!hasNumber()) {
                    break;
                }
            }
        }

        private void lineTo(double x, double y) {
            checkCoordinate(x, y);
            builder.lineTo(x, y);
            countSegment();
            cx = x;
            cy = y;
            previousCommand = 'L';
        }

        private void cubicTo(double x1, double y1, double x2, double y2, double x, double y) {
            checkCoordinate(x1, y1);
            checkCoordinate(x2, y2);
            checkCoordinate(x, y);
            builder.cubicTo(x1, y1, x2, y2, x, y);
            countSegment();
            previousControlX = x2;
            previousControlY = y2;
            previousCommand = 'C';
            cx = x;
            cy = y;
        }

        private void quadTo(double x1, double y1, double x, double y) {
            checkCoordinate(x1, y1);
            checkCoordinate(x, y);
            builder.quadTo(x1, y1, x, y);
            countSegment();
            previousControlX = x1;
            previousControlY = y1;
            previousCommand = 'Q';
            cx = x;
            cy = y;
        }

        private void arcTo(double rx, double ry, double rotation, boolean largeArc, boolean sweep,
                           double x, double y) {
            checkCoordinate(x, y);
            if (x == cx && y == cy) {
                return;
            }
            double radiusX = Math.abs(rx);
            double radiusY = Math.abs(ry);
            if (radiusX == 0.0 || radiusY == 0.0) {
                lineTo(x, y);
                return;
            }
            double phi = Math.toRadians(rotation % 360.0);
            double cosPhi = Math.cos(phi);
            double sinPhi = Math.sin(phi);
            double dx = (cx - x) / 2.0;
            double dy = (cy - y) / 2.0;
            double x1p = cosPhi * dx + sinPhi * dy;
            double y1p = -sinPhi * dx + cosPhi * dy;
            double rx2 = radiusX * radiusX;
            double ry2 = radiusY * radiusY;
            double x1p2 = x1p * x1p;
            double y1p2 = y1p * y1p;
            double lambda = x1p2 / rx2 + y1p2 / ry2;
            if (!Double.isFinite(lambda)) {
                throw error("Invalid SVG arc parameters");
            }
            if (lambda > 1.0) {
                double scale = Math.sqrt(lambda);
                radiusX *= scale;
                radiusY *= scale;
                rx2 = radiusX * radiusX;
                ry2 = radiusY * radiusY;
            }
            double numerator = rx2 * ry2 - rx2 * y1p2 - ry2 * x1p2;
            double denominator = rx2 * y1p2 + ry2 * x1p2;
            double coefficient = 0.0;
            if (denominator > 0.0) {
                double ratio = Math.max(0.0, numerator / denominator);
                if (!Double.isFinite(ratio)) {
                    throw error("Invalid SVG arc parameters");
                }
                coefficient = Math.sqrt(ratio);
                if (largeArc == sweep) {
                    coefficient = -coefficient;
                }
            }
            if (!Double.isFinite(coefficient)) {
                throw error("Invalid SVG arc parameters");
            }
            double cxp = coefficient * (radiusX * y1p / radiusY);
            double cyp = coefficient * (-radiusY * x1p / radiusX);
            double centerX = cosPhi * cxp - sinPhi * cyp + (cx + x) / 2.0;
            double centerY = sinPhi * cxp + cosPhi * cyp + (cy + y) / 2.0;
            double ux = (x1p - cxp) / radiusX;
            double uy = (y1p - cyp) / radiusY;
            double vx = (-x1p - cxp) / radiusX;
            double vy = (-y1p - cyp) / radiusY;
            double theta1 = angle(1.0, 0.0, ux, uy);
            double delta = angle(ux, uy, vx, vy);
            if (!sweep && delta > 0.0) {
                delta -= 2.0 * Math.PI;
            } else if (sweep && delta < 0.0) {
                delta += 2.0 * Math.PI;
            }
            if (!Double.isFinite(theta1) || !Double.isFinite(delta) || !Double.isFinite(centerX)
                    || !Double.isFinite(centerY)) {
                throw error("Invalid SVG arc parameters");
            }
            int count = Math.max(1, (int) Math.ceil(Math.abs(delta) / (Math.PI / 2.0)));
            double step = delta / count;
            double alpha = 4.0 / 3.0 * Math.tan(step / 4.0);
            for (int i = 0; i < count; i++) {
                double t1 = theta1 + i * step;
                double t2 = t1 + step;
                double cos1 = Math.cos(t1);
                double sin1 = Math.sin(t1);
                double cos2 = Math.cos(t2);
                double sin2 = Math.sin(t2);
                double ex1 = centerX + cosPhi * radiusX * cos1 - sinPhi * radiusY * sin1;
                double ey1 = centerY + sinPhi * radiusX * cos1 + cosPhi * radiusY * sin1;
                double ex2 = centerX + cosPhi * radiusX * cos2 - sinPhi * radiusY * sin2;
                double ey2 = centerY + sinPhi * radiusX * cos2 + cosPhi * radiusY * sin2;
                double d1x = -cosPhi * radiusX * sin1 - sinPhi * radiusY * cos1;
                double d1y = -sinPhi * radiusX * sin1 + cosPhi * radiusY * cos1;
                double d2x = -cosPhi * radiusX * sin2 - sinPhi * radiusY * cos2;
                double d2y = -sinPhi * radiusX * sin2 + cosPhi * radiusY * cos2;
                double c1x = ex1 + alpha * d1x;
                double c1y = ey1 + alpha * d1y;
                double c2x = ex2 - alpha * d2x;
                double c2y = ey2 - alpha * d2y;
                cubicTo(c1x, c1y, c2x, c2y, ex2, ey2);
            }
            cx = x;
            cy = y;
        }

        private void checkCoordinate(double x, double y) {
            if (!Double.isFinite(x) || !Double.isFinite(y)
                    || Math.abs(x) > MAX_COORDINATE || Math.abs(y) > MAX_COORDINATE) {
                throw error("Path coordinate is out of range");
            }
        }

        private void countSegment() {
            segmentCount++;
            if (segmentCount > Limits.MAX_ICON_PATH_SEGMENTS) {
                throw error("Icon path contains too many segments");
            }
        }

        private static double angle(double ux, double uy, double vx, double vy) {
            double dot = ux * vx + uy * vy;
            double len = Math.sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy));
            if (len == 0.0) {
                return 0.0;
            }
            double cos = Math.max(-1.0, Math.min(1.0, dot / len));
            double value = Math.acos(cos);
            return (ux * vy - uy * vx) < 0.0 ? -value : value;
        }

        private void skipSeparators() {
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (Character.isWhitespace(c) || c == ',') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private boolean hasNumber() {
            if (pos >= text.length()) {
                return false;
            }
            char c = text.charAt(pos);
            return (c >= '0' && c <= '9') || c == '+' || c == '-' || c == '.';
        }

        private double readNumber() {
            skipSeparators();
            int start = pos;
            if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                pos++;
            }
            boolean digits = false;
            while (pos < text.length() && isDigit(text.charAt(pos))) {
                pos++;
                digits = true;
            }
            if (pos < text.length() && text.charAt(pos) == '.') {
                pos++;
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                    digits = true;
                }
            }
            if (!digits) {
                throw error("Invalid number at position " + start);
            }
            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                int expStart = pos;
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
                if (pos == expStart) {
                    throw error("Invalid exponent at position " + start);
                }
            }
            double value;
            try {
                value = Double.parseDouble(text.substring(start, pos));
            } catch (NumberFormatException e) {
                throw error("Invalid number at position " + start);
            }
            if (!Double.isFinite(value) || Math.abs(value) > MAX_INPUT_NUMBER) {
                throw error("Number is out of range at position " + start);
            }
            return value;
        }

        private boolean readFlag() {
            skipSeparators();
            if (pos >= text.length()) {
                throw error("Expected arc flag");
            }
            char c = text.charAt(pos);
            if (c != '0' && c != '1') {
                throw error("Arc flag must be 0 or 1 at position " + pos);
            }
            pos++;
            return c == '1';
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static boolean isCommand(char c) {
            return switch (c) {
                case 'M', 'm', 'L', 'l', 'H', 'h', 'V', 'v', 'C', 'c', 'S', 's', 'Q', 'q', 'T', 't',
                        'A', 'a', 'Z', 'z' -> true;
                default -> false;
            };
        }

        private IconParseException error(String message) {
            return new IconParseException("Invalid SVG path data: " + message);
        }
    }
}
