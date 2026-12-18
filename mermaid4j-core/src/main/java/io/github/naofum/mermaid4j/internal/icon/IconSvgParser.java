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

import io.github.naofum.mermaid4j.internal.color.ColorParser;
import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Iconify JSON の SVG ボディを安全なサブセットで解析し、シーングラフ用の図形に変換する。
 */
final class IconSvgParser {

    private static final double KAPPA = 0.5522847498307936;
    private static final double MAX_INPUT_NUMBER = 1_000_000.0;
    private static final double MAX_RESULT_COORDINATE = 100_000_000.0;
    private static final Set<String> IGNORED_ELEMENTS = Set.of(
            "defs", "lineargradient", "radialgradient", "stop", "title", "desc", "metadata");

    private IconSvgParser() {
    }

    static IconGraphic parse(String body, double left, double top, double width, double height) {
        if (body.length() > Limits.MAX_ICON_BODY_CHARS) {
            throw new IconParseException("Icon body exceeds maximum length of "
                    + Limits.MAX_ICON_BODY_CHARS + " characters");
        }
        List<Element> roots = new FragmentParser(body).parse();
        Set<String> warnings = new LinkedHashSet<>();
        Map<String, IconPaint> gradients = new LinkedHashMap<>();
        for (Element root : roots) {
            collectGradients(root, gradients);
        }
        List<IconShape> shapes = new ArrayList<>();
        Style defaultStyle = new Style(IconPaint.current(), IconPaint.none(), 1.0, 1.0, 1.0, 1.0,
                LineCap.BUTT, LineJoin.MITER, List.of(), true);
        for (Element root : roots) {
            process(root, Matrix.IDENTITY, defaultStyle, gradients, warnings, shapes);
        }
        if (shapes.isEmpty()) {
            throw new IconParseException("Icon body contains no drawable shapes");
        }
        return new IconGraphic(left, top, width, height, shapes, new ArrayList<>(warnings));
    }

    private static void collectGradients(Element element, Map<String, IconPaint> gradients) {
        String name = element.name();
        if (name.equals("lineargradient") || name.equals("radialgradient")) {
            String id = element.attributes().get("id");
            if (id != null && !id.isEmpty() && !gradients.containsKey(id)) {
                IconPaint first = firstStopPaint(element, gradients);
                if (first != null) {
                    gradients.put(id, first);
                }
            }
        }
        for (Element child : element.children()) {
            collectGradients(child, gradients);
        }
    }

    private static IconPaint firstStopPaint(Element gradient, Map<String, IconPaint> gradients) {
        for (Element child : gradient.children()) {
            if (!child.name().equals("stop")) {
                continue;
            }
            String color = child.attributes().get("stop-color");
            if (color == null) {
                return IconPaint.solid(new Rgba(0, 0, 0, 1.0));
            }
            return parsePaint(color, gradients, new LinkedHashSet<>(), "stop-color");
        }
        return null;
    }

    private static void process(Element element, Matrix parentMatrix, Style parentStyle,
                                Map<String, IconPaint> gradients, Set<String> warnings, List<IconShape> shapes) {
        String name = element.name();
        if (IGNORED_ELEMENTS.contains(name)) {
            return;
        }
        Map<String, String> attrs = element.attributes();
        if (isDisplayNone(attrs)) {
            return;
        }
        if (!name.equals("g") && !name.equals("svg") && !isShapeName(name)) {
            warnings.add("unsupported SVG element '<" + name + ">' ignored");
            return;
        }
        Style style = applyStyle(parentStyle, attrs, gradients, warnings);
        if (!style.visible()) {
            return;
        }
        Matrix matrix = parentMatrix.multiply(parseTransform(attrs.get("transform"), warnings));
        if (name.equals("g") || name.equals("svg")) {
            for (Element child : element.children()) {
                process(child, matrix, style, gradients, warnings, shapes);
            }
            return;
        }
        Path local = parseShape(name, attrs);
        if (local.segments().isEmpty()) {
            return;
        }
        Path transformed = applyMatrix(local, matrix);
        double transformScale = matrix.scaleFactor();
        if (!Double.isFinite(transformScale) || transformScale < 0.0) {
            throw new IconParseException("Invalid SVG transform scale");
        }
        double strokeWidth = style.strokeWidth() * transformScale;
        if (!Double.isFinite(strokeWidth)) {
            throw new IconParseException("Icon geometry is out of range");
        }
        List<Double> dash = new ArrayList<>(style.dash().size());
        for (double value : style.dash()) {
            double scaled = value * transformScale;
            if (!Double.isFinite(scaled)) {
                throw new IconParseException("Icon geometry is out of range");
            }
            dash.add(scaled);
        }
        shapes.add(new IconShape(transformed,
                style.fill(), clamp(style.fillOpacity() * style.opacity()),
                style.stroke(), clamp(style.strokeOpacity() * style.opacity()),
                strokeWidth, style.lineCap(), style.lineJoin(), dash));
    }

    private static boolean isShapeName(String name) {
        return switch (name) {
            case "path", "rect", "circle", "ellipse", "line", "polyline", "polygon" -> true;
            default -> false;
        };
    }

    private static boolean isDisplayNone(Map<String, String> attrs) {
        String display = attrs.get("display");
        return display != null && display.trim().equalsIgnoreCase("none");
    }

    private static Style applyStyle(Style parent, Map<String, String> attrs,
                                    Map<String, IconPaint> gradients, Set<String> warnings) {
        IconPaint fill = parent.fill();
        IconPaint stroke = parent.stroke();
        double strokeWidth = parent.strokeWidth();
        double fillOpacity = parent.fillOpacity();
        double strokeOpacity = parent.strokeOpacity();
        double opacity = parent.opacity();
        LineCap cap = parent.lineCap();
        LineJoin join = parent.lineJoin();
        List<Double> dash = parent.dash();
        boolean visible = parent.visible();

        String styleText = attrs.get("style");
        if (styleText != null && !styleText.trim().isEmpty()) {
            warnings.add("style attribute is ignored");
        }
        for (String unsupported : List.of("clip-path", "mask", "filter", "stroke-dashoffset")) {
            String value = attrs.get(unsupported);
            if (value != null && !value.trim().isEmpty() && !value.trim().equalsIgnoreCase("none")) {
                warnings.add("unsupported SVG attribute '" + unsupported + "' ignored");
            }
        }
        if (attrs.containsKey("fill")) {
            String value = attrs.get("fill").trim();
            if (!value.equalsIgnoreCase("inherit")) {
                fill = parsePaint(value, gradients, warnings, "fill");
            }
        }
        if (attrs.containsKey("stroke")) {
            String value = attrs.get("stroke").trim();
            if (!value.equalsIgnoreCase("inherit")) {
                stroke = parsePaint(value, gradients, warnings, "stroke");
            }
        }
        if (attrs.containsKey("stroke-width")) {
            Double value = parseLength(attrs.get("stroke-width"));
            if (value == null || value < 0.0) {
                warnings.add("unsupported value for attribute 'stroke-width': " + attrs.get("stroke-width")
                        + " ignored");
            } else {
                strokeWidth = value;
            }
        }
        if (attrs.containsKey("fill-opacity")) {
            Double value = parseOpacity(attrs.get("fill-opacity"));
            if (value == null) {
                warnings.add("unsupported value for attribute 'fill-opacity': " + attrs.get("fill-opacity")
                        + " ignored");
            } else {
                fillOpacity = value;
            }
        }
        if (attrs.containsKey("stroke-opacity")) {
            Double value = parseOpacity(attrs.get("stroke-opacity"));
            if (value == null) {
                warnings.add("unsupported value for attribute 'stroke-opacity': " + attrs.get("stroke-opacity")
                        + " ignored");
            } else {
                strokeOpacity = value;
            }
        }
        if (attrs.containsKey("opacity")) {
            Double value = parseOpacity(attrs.get("opacity"));
            if (value == null) {
                warnings.add("unsupported value for attribute 'opacity': " + attrs.get("opacity") + " ignored");
            } else {
                opacity *= value;
            }
        }
        if (attrs.containsKey("stroke-linecap")) {
            LineCap parsed = parseLineCap(attrs.get("stroke-linecap"));
            if (parsed == null) {
                warnings.add("unsupported value for attribute 'stroke-linecap': " + attrs.get("stroke-linecap")
                        + " ignored");
            } else {
                cap = parsed;
            }
        }
        if (attrs.containsKey("stroke-linejoin")) {
            LineJoin parsed = parseLineJoin(attrs.get("stroke-linejoin"));
            if (parsed == null) {
                warnings.add("unsupported value for attribute 'stroke-linejoin': " + attrs.get("stroke-linejoin")
                        + " ignored");
            } else {
                join = parsed;
            }
        }
        if (attrs.containsKey("stroke-dasharray")) {
            String value = attrs.get("stroke-dasharray").trim();
            if (value.equalsIgnoreCase("none")) {
                dash = List.of();
            } else {
                List<Double> parsed = parseNumberList(value);
                boolean invalid = parsed == null || parsed.isEmpty();
                if (!invalid) {
                    boolean anyPositive = false;
                    for (double item : parsed) {
                        if (item < 0.0) {
                            invalid = true;
                            break;
                        }
                        if (item > 0.0) {
                            anyPositive = true;
                        }
                    }
                    if (!anyPositive) {
                        invalid = true;
                    }
                }
                if (invalid) {
                    warnings.add("unsupported value for attribute 'stroke-dasharray': "
                            + attrs.get("stroke-dasharray") + " ignored");
                } else {
                    dash = parsed;
                }
            }
        }
        if (attrs.containsKey("visibility")) {
            String value = attrs.get("visibility").trim().toLowerCase(Locale.ROOT);
            if (value.equals("hidden") || value.equals("collapse")) {
                visible = false;
            } else if (value.equals("visible")) {
                visible = true;
            } else if (!value.equals("inherit")) {
                warnings.add("unsupported value for attribute 'visibility': " + attrs.get("visibility")
                        + " ignored");
            }
        }
        if (attrs.containsKey("fill-rule") && !attrs.get("fill-rule").trim().equalsIgnoreCase("nonzero")) {
            warnings.add("fill-rule is not supported and is ignored");
        }
        return new Style(fill, stroke, strokeWidth, clamp(fillOpacity), clamp(strokeOpacity), clamp(opacity),
                cap, join, List.copyOf(dash), visible);
    }

    private static IconPaint parsePaint(String value, Map<String, IconPaint> gradients,
                                        Set<String> warnings, String attributeName) {
        String trimmed = value.trim();
        if (trimmed.equalsIgnoreCase("none")) {
            return IconPaint.none();
        }
        if (trimmed.equalsIgnoreCase("currentColor")) {
            return IconPaint.current();
        }
        if (trimmed.toLowerCase(Locale.ROOT).startsWith("url(")) {
            String target = extractUrlTarget(trimmed);
            if (target != null && target.startsWith("#") && target.length() > 1) {
                String id = target.substring(1);
                IconPaint gradient = gradients.get(id);
                if (gradient != null) {
                    warnings.add("gradient '" + id + "' approximated with its first stop color");
                    return gradient;
                }
            }
            warnings.add("unsupported paint '" + value + "' for " + attributeName + "; using currentColor");
            return IconPaint.current();
        }
        try {
            Rgba color = ColorParser.parse(trimmed);
            if (color.alpha() <= 0.0) {
                return IconPaint.none();
            }
            return IconPaint.solid(color);
        } catch (IllegalArgumentException e) {
            warnings.add("unsupported color '" + value + "' for " + attributeName + "; using currentColor");
            return IconPaint.current();
        }
    }

    private static String extractUrlTarget(String value) {
        int open = value.indexOf('(');
        int close = value.indexOf(')');
        if (open < 0 || close != value.length() - 1 || close <= open) {
            return null;
        }
        String inner = value.substring(open + 1, close).trim();
        if (inner.length() >= 2) {
            char first = inner.charAt(0);
            char last = inner.charAt(inner.length() - 1);
            if ((first == '\'' || first == '"') && last == first) {
                inner = inner.substring(1, inner.length() - 1).trim();
            }
        }
        return inner;
    }

    private static LineCap parseLineCap(String text) {
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "butt" -> LineCap.BUTT;
            case "round" -> LineCap.ROUND;
            case "square" -> LineCap.SQUARE;
            default -> null;
        };
    }

    private static LineJoin parseLineJoin(String text) {
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "miter" -> LineJoin.MITER;
            case "round" -> LineJoin.ROUND;
            case "bevel" -> LineJoin.BEVEL;
            default -> null;
        };
    }

    private static Path parseShape(String name, Map<String, String> attrs) {
        return switch (name) {
            case "path" -> parsePath(attrs);
            case "rect" -> parseRect(attrs);
            case "circle" -> parseCircle(attrs, false);
            case "ellipse" -> parseCircle(attrs, true);
            case "line" -> parseLine(attrs);
            case "polyline" -> parsePoly(attrs, false);
            case "polygon" -> parsePoly(attrs, true);
            default -> Path.builder().build();
        };
    }

    private static Path parsePath(Map<String, String> attrs) {
        String data = attrs.get("d");
        if (data == null || data.trim().isEmpty()) {
            return Path.builder().build();
        }
        return IconPathData.parse(data);
    }

    private static Path parseRect(Map<String, String> attrs) {
        double x = numberAttr(attrs, "x", 0.0);
        double y = numberAttr(attrs, "y", 0.0);
        double width = numberAttr(attrs, "width", 0.0);
        double height = numberAttr(attrs, "height", 0.0);
        if (width <= 0.0 || height <= 0.0) {
            return Path.builder().build();
        }
        Double rxValue = optionalNumberAttr(attrs, "rx");
        Double ryValue = optionalNumberAttr(attrs, "ry");
        double rx = rxValue == null ? 0.0 : rxValue;
        double ry = ryValue == null ? 0.0 : ryValue;
        if (rxValue != null && ryValue == null) {
            ry = rx;
        } else if (ryValue != null && rxValue == null) {
            rx = ry;
        }
        rx = Math.max(0.0, Math.min(rx, width / 2.0));
        ry = Math.max(0.0, Math.min(ry, height / 2.0));
        Path.Builder builder = Path.builder();
        if (rx == 0.0 || ry == 0.0) {
            builder.moveTo(x, y);
            builder.lineTo(x + width, y);
            builder.lineTo(x + width, y + height);
            builder.lineTo(x, y + height);
            builder.close();
            return builder.build();
        }
        builder.moveTo(x + rx, y);
        builder.lineTo(x + width - rx, y);
        builder.cubicTo(x + width - rx + rx * KAPPA, y, x + width, y + ry - ry * KAPPA,
                x + width, y + ry);
        builder.lineTo(x + width, y + height - ry);
        builder.cubicTo(x + width, y + height - ry + ry * KAPPA,
                x + width - rx + rx * KAPPA, y + height, x + width - rx, y + height);
        builder.lineTo(x + rx, y + height);
        builder.cubicTo(x + rx - rx * KAPPA, y + height, x, y + height - ry + ry * KAPPA,
                x, y + height - ry);
        builder.lineTo(x, y + ry);
        builder.cubicTo(x, y + ry - ry * KAPPA, x + rx - rx * KAPPA, y, x + rx, y);
        builder.close();
        return builder.build();
    }

    private static Path parseCircle(Map<String, String> attrs, boolean ellipse) {
        double cx = numberAttr(attrs, "cx", 0.0);
        double cy = numberAttr(attrs, "cy", 0.0);
        double rx;
        double ry;
        if (ellipse) {
            rx = numberAttr(attrs, "rx", 0.0);
            ry = numberAttr(attrs, "ry", 0.0);
        } else {
            rx = numberAttr(attrs, "r", 0.0);
            ry = rx;
        }
        if (rx <= 0.0 || ry <= 0.0) {
            return Path.builder().build();
        }
        Path.Builder builder = Path.builder();
        builder.moveTo(cx + rx, cy);
        builder.cubicTo(cx + rx, cy + ry * KAPPA, cx + rx * KAPPA, cy + ry, cx, cy + ry);
        builder.cubicTo(cx - rx * KAPPA, cy + ry, cx - rx, cy + ry * KAPPA, cx - rx, cy);
        builder.cubicTo(cx - rx, cy - ry * KAPPA, cx - rx * KAPPA, cy - ry, cx, cy - ry);
        builder.cubicTo(cx + rx * KAPPA, cy - ry, cx + rx, cy - ry * KAPPA, cx + rx, cy);
        builder.close();
        return builder.build();
    }

    private static Path parseLine(Map<String, String> attrs) {
        double x1 = numberAttr(attrs, "x1", 0.0);
        double y1 = numberAttr(attrs, "y1", 0.0);
        double x2 = numberAttr(attrs, "x2", 0.0);
        double y2 = numberAttr(attrs, "y2", 0.0);
        Path.Builder builder = Path.builder();
        builder.moveTo(x1, y1);
        builder.lineTo(x2, y2);
        return builder.build();
    }

    private static Path parsePoly(Map<String, String> attrs, boolean close) {
        String points = attrs.get("points");
        if (points == null || points.trim().isEmpty()) {
            return Path.builder().build();
        }
        List<Double> numbers = parseNumberList(points);
        if (numbers == null || numbers.size() < 4 || numbers.size() % 2 != 0) {
            throw new IconParseException("Invalid points attribute in <" + (close ? "polygon" : "polyline") + ">");
        }
        Path.Builder builder = Path.builder();
        builder.moveTo(numbers.get(0), numbers.get(1));
        for (int i = 2; i + 1 < numbers.size(); i += 2) {
            builder.lineTo(numbers.get(i), numbers.get(i + 1));
        }
        if (close) {
            builder.close();
        }
        return builder.build();
    }

    private static double numberAttr(Map<String, String> attrs, String name, double defaultValue) {
        Double value = optionalNumberAttr(attrs, name);
        return value == null ? defaultValue : value;
    }

    private static Double optionalNumberAttr(Map<String, String> attrs, String name) {
        String text = attrs.get(name);
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        Double value = parseLength(text);
        if (value == null) {
            throw new IconParseException("Invalid numeric value for attribute '" + name + "': " + text);
        }
        return value;
    }

    private static Double parseLength(String text) {
        String value = text.trim();
        if (value.toLowerCase(Locale.ROOT).endsWith("px")) {
            value = value.substring(0, value.length() - 2).trim();
        }
        if (value.isEmpty()) {
            return null;
        }
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed) || Math.abs(parsed) > MAX_INPUT_NUMBER) {
                return null;
            }
            return parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double parseOpacity(String text) {
        String value = text.trim();
        boolean percent = value.endsWith("%");
        if (percent) {
            value = value.substring(0, value.length() - 1).trim();
        }
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed)) {
                return null;
            }
            if (percent) {
                parsed /= 100.0;
            }
            return Math.max(0.0, Math.min(1.0, parsed));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static List<Double> parseNumberList(String text) {
        List<Double> numbers = new ArrayList<>();
        int pos = 0;
        while (pos < text.length()) {
            while (pos < text.length() && (Character.isWhitespace(text.charAt(pos)) || text.charAt(pos) == ',')) {
                pos++;
            }
            if (pos >= text.length()) {
                break;
            }
            int start = pos;
            if (text.charAt(pos) == '+' || text.charAt(pos) == '-') {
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
                return null;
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
                    return null;
                }
            }
            try {
                double value = Double.parseDouble(text.substring(start, pos));
                if (!Double.isFinite(value) || Math.abs(value) > MAX_INPUT_NUMBER) {
                    return null;
                }
                numbers.add(value);
            } catch (NumberFormatException e) {
                return null;
            }
            if (pos < text.length() && !Character.isWhitespace(text.charAt(pos)) && text.charAt(pos) != ',') {
                return null;
            }
        }
        return numbers;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static Matrix parseTransform(String text, Set<String> warnings) {
        if (text == null || text.trim().isEmpty()) {
            return Matrix.IDENTITY;
        }
        Matrix result = Matrix.IDENTITY;
        int pos = 0;
        while (pos < text.length()) {
            while (pos < text.length() && (Character.isWhitespace(text.charAt(pos)) || text.charAt(pos) == ',')) {
                pos++;
            }
            if (pos >= text.length()) {
                break;
            }
            int nameStart = pos;
            while (pos < text.length() && isAsciiLetter(text.charAt(pos))) {
                pos++;
            }
            if (pos == nameStart) {
                throw new IconParseException("Invalid SVG transform: " + text);
            }
            String name = text.substring(nameStart, pos).toLowerCase(Locale.ROOT);
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
            if (pos >= text.length() || text.charAt(pos) != '(') {
                throw new IconParseException("Invalid SVG transform: " + text);
            }
            pos++;
            int close = text.indexOf(')', pos);
            if (close < 0) {
                throw new IconParseException("Unterminated SVG transform: " + text);
            }
            String argsText = text.substring(pos, close);
            pos = close + 1;
            List<Double> args = parseNumberList(argsText);
            if (args == null) {
                throw new IconParseException("Invalid SVG transform arguments: " + argsText);
            }
            Matrix matrix = transformFor(name, args, warnings);
            if (matrix != null) {
                result = result.multiply(matrix);
            }
        }
        return result;
    }

    private static boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private static Matrix transformFor(String name, List<Double> args, Set<String> warnings) {
        switch (name) {
            case "matrix" -> {
                if (args.size() == 6) {
                    return new Matrix(args.get(0), args.get(1), args.get(2), args.get(3), args.get(4), args.get(5));
                }
            }
            case "translate" -> {
                if (args.size() == 1 || args.size() == 2) {
                    return Matrix.translate(args.get(0), args.size() == 2 ? args.get(1) : 0.0);
                }
            }
            case "scale" -> {
                if (args.size() == 1 || args.size() == 2) {
                    return Matrix.scale(args.get(0), args.size() == 2 ? args.get(1) : args.get(0));
                }
            }
            case "rotate" -> {
                if (args.size() == 1) {
                    return Matrix.rotate(args.get(0), 0.0, 0.0);
                }
                if (args.size() == 3) {
                    return Matrix.rotate(args.get(0), args.get(1), args.get(2));
                }
            }
            case "skewx" -> {
                if (args.size() == 1) {
                    return Matrix.skewX(args.get(0));
                }
            }
            case "skewy" -> {
                if (args.size() == 1) {
                    return Matrix.skewY(args.get(0));
                }
            }
            default -> {
                // Unknown transform; warned below.
            }
        }
        warnings.add("unsupported SVG transform '" + name + "' ignored");
        return null;
    }

    private static Path applyMatrix(Path path, Matrix matrix) {
        Path.Builder builder = Path.builder();
        for (Path.Segment segment : path.segments()) {
            if (segment instanceof Path.MoveTo move) {
                builder.moveTo(matrix.applyX(move.x(), move.y()), matrix.applyY(move.x(), move.y()));
            } else if (segment instanceof Path.LineTo line) {
                builder.lineTo(matrix.applyX(line.x(), line.y()), matrix.applyY(line.x(), line.y()));
            } else if (segment instanceof Path.QuadTo quad) {
                builder.quadTo(matrix.applyX(quad.cx(), quad.cy()), matrix.applyY(quad.cx(), quad.cy()),
                        matrix.applyX(quad.x(), quad.y()), matrix.applyY(quad.x(), quad.y()));
            } else if (segment instanceof Path.CubicTo cubic) {
                builder.cubicTo(matrix.applyX(cubic.c1x(), cubic.c1y()), matrix.applyY(cubic.c1x(), cubic.c1y()),
                        matrix.applyX(cubic.c2x(), cubic.c2y()), matrix.applyY(cubic.c2x(), cubic.c2y()),
                        matrix.applyX(cubic.x(), cubic.y()), matrix.applyY(cubic.x(), cubic.y()));
            } else if (segment instanceof Path.Close) {
                builder.close();
            }
        }
        return builder.build();
    }

    private static double clamp(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private record Style(IconPaint fill, IconPaint stroke, double strokeWidth, double fillOpacity,
                         double strokeOpacity, double opacity, LineCap lineCap, LineJoin lineJoin,
                         List<Double> dash, boolean visible) {
    }

    private record Element(String name, Map<String, String> attributes, List<Element> children) {
    }

    private static final class ElementBuilder {
        final String name;
        final Map<String, String> attributes;
        final List<Element> children = new ArrayList<>();

        ElementBuilder(String name, Map<String, String> attributes) {
            this.name = name;
            this.attributes = attributes;
        }

        Element build() {
            return new Element(name,
                    Collections.unmodifiableMap(new LinkedHashMap<>(attributes)),
                    List.copyOf(children));
        }
    }

    private static final class FragmentParser {
        private final String text;
        private final List<Element> topLevel = new ArrayList<>();
        private int pos;
        private int elementCount;

        FragmentParser(String text) {
            this.text = text;
        }

        List<Element> parse() {
            Deque<ElementBuilder> stack = new ArrayDeque<>();
            while (pos < text.length()) {
                int lt = text.indexOf('<', pos);
                if (lt < 0) {
                    checkText(text.substring(pos));
                    break;
                }
                checkText(text.substring(pos, lt));
                pos = lt;
                if (text.startsWith("<!--", pos)) {
                    int end = text.indexOf("-->", pos + 4);
                    if (end < 0) {
                        throw new IconParseException("Unterminated XML comment in icon body");
                    }
                    pos = end + 3;
                } else if (text.startsWith("<![CDATA[", pos)) {
                    int end = text.indexOf("]]>", pos + 9);
                    if (end < 0) {
                        throw new IconParseException("Unterminated CDATA in icon body");
                    }
                    pos = end + 3;
                } else if (text.startsWith("<?", pos)) {
                    int end = text.indexOf("?>", pos + 2);
                    if (end < 0) {
                        throw new IconParseException("Unterminated processing instruction in icon body");
                    }
                    pos = end + 2;
                } else if (text.startsWith("<!", pos)) {
                    throw new IconParseException("DOCTYPE and entity declarations are not allowed in icon body");
                } else if (text.startsWith("</", pos)) {
                    pos += 2;
                    String name = readName().toLowerCase(Locale.ROOT);
                    skipWhitespace();
                    if (pos >= text.length() || text.charAt(pos) != '>') {
                        throw new IconParseException("Malformed closing tag in icon body");
                    }
                    pos++;
                    if (stack.isEmpty() || !stack.peek().name.equals(name)) {
                        throw new IconParseException("Mismatched closing tag </" + name + "> in icon body");
                    }
                    addChild(stack, stack.pop().build());
                } else {
                    pos++;
                    String name = readName().toLowerCase(Locale.ROOT);
                    Map<String, String> attributes = new LinkedHashMap<>();
                    boolean selfClosing = false;
                    while (true) {
                        skipWhitespace();
                        if (pos >= text.length()) {
                            throw new IconParseException("Unterminated start tag in icon body");
                        }
                        char c = text.charAt(pos);
                        if (c == '>') {
                            pos++;
                            break;
                        }
                        if (c == '/') {
                            pos++;
                            skipWhitespace();
                            if (pos >= text.length() || text.charAt(pos) != '>') {
                                throw new IconParseException("Malformed self-closing tag in icon body");
                            }
                            pos++;
                            selfClosing = true;
                            break;
                        }
                        String attrName = readAttributeName().toLowerCase(Locale.ROOT);
                        skipWhitespace();
                        if (pos >= text.length() || text.charAt(pos) != '=') {
                            throw new IconParseException("Attribute without value in icon body: " + attrName);
                        }
                        pos++;
                        skipWhitespace();
                        if (pos >= text.length() || (text.charAt(pos) != '"' && text.charAt(pos) != '\'')) {
                            throw new IconParseException("Unquoted attribute value in icon body: " + attrName);
                        }
                        char quote = text.charAt(pos++);
                        int end = text.indexOf(quote, pos);
                        if (end < 0) {
                            throw new IconParseException("Unterminated attribute value in icon body");
                        }
                        String rawValue = text.substring(pos, end);
                        pos = end + 1;
                        attributes.put(attrName, decodeEntities(rawValue));
                    }
                    elementCount++;
                    if (elementCount > Limits.MAX_ICON_ELEMENTS) {
                        throw new IconParseException("Icon body exceeds maximum element count of "
                                + Limits.MAX_ICON_ELEMENTS);
                    }
                    if (stack.size() + 1 > Limits.MAX_ICON_DEPTH) {
                        throw new IconParseException("Icon body exceeds maximum element depth of "
                                + Limits.MAX_ICON_DEPTH);
                    }
                    ElementBuilder builder = new ElementBuilder(name, attributes);
                    if (selfClosing) {
                        addChild(stack, builder.build());
                    } else {
                        stack.push(builder);
                    }
                }
            }
            if (!stack.isEmpty()) {
                throw new IconParseException("Unclosed element in icon body: <" + stack.peek().name + ">");
            }
            return Collections.unmodifiableList(new ArrayList<>(topLevel));
        }

        private void addChild(Deque<ElementBuilder> stack, Element element) {
            if (stack.isEmpty()) {
                topLevel.add(element);
            } else {
                stack.peek().children.add(element);
            }
        }

        private void checkText(String value) {
            if (!value.trim().isEmpty() && value.indexOf('<') >= 0) {
                throw new IconParseException("Unexpected text in icon body");
            }
        }

        private String readName() {
            int start = pos;
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (Character.isLetterOrDigit(c) || c == '_' || c == ':' || c == '-' || c == '.') {
                    pos++;
                } else {
                    break;
                }
            }
            if (pos == start) {
                throw new IconParseException("Missing XML tag name in icon body");
            }
            return text.substring(start, pos);
        }

        private String readAttributeName() {
            int start = pos;
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (Character.isWhitespace(c) || c == '=' || c == '>' || c == '/') {
                    break;
                }
                pos++;
            }
            if (pos == start) {
                throw new IconParseException("Missing attribute name in icon body");
            }
            return text.substring(start, pos);
        }

        private void skipWhitespace() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }

        private String decodeEntities(String value) {
            if (value.indexOf('&') < 0) {
                return value;
            }
            StringBuilder sb = new StringBuilder(value.length());
            int i = 0;
            while (i < value.length()) {
                char c = value.charAt(i);
                if (c != '&') {
                    sb.append(c);
                    i++;
                    continue;
                }
                int semi = value.indexOf(';', i + 1);
                if (semi < 0) {
                    sb.append(c);
                    i++;
                    continue;
                }
                String entity = value.substring(i + 1, semi);
                switch (entity) {
                    case "amp" -> sb.append('&');
                    case "lt" -> sb.append('<');
                    case "gt" -> sb.append('>');
                    case "quot" -> sb.append('"');
                    case "apos" -> sb.append('\'');
                    default -> {
                        if (entity.startsWith("#x") || entity.startsWith("#X")) {
                            try {
                                int cp = Integer.parseInt(entity.substring(2), 16);
                                if (Character.isValidCodePoint(cp)) {
                                    sb.appendCodePoint(cp);
                                } else {
                                    sb.append('\uFFFD');
                                }
                            } catch (NumberFormatException e) {
                                sb.append('&').append(entity).append(';');
                            }
                        } else if (entity.startsWith("#")) {
                            try {
                                int cp = Integer.parseInt(entity.substring(1), 10);
                                if (Character.isValidCodePoint(cp)) {
                                    sb.appendCodePoint(cp);
                                } else {
                                    sb.append('\uFFFD');
                                }
                            } catch (NumberFormatException e) {
                                sb.append('&').append(entity).append(';');
                            }
                        } else {
                            sb.append('&').append(entity).append(';');
                        }
                    }
                }
                i = semi + 1;
            }
            return sb.toString();
        }
    }

    private static final class Matrix {
        static final Matrix IDENTITY = new Matrix(1.0, 0.0, 0.0, 1.0, 0.0, 0.0);

        final double a;
        final double b;
        final double c;
        final double d;
        final double e;
        final double f;

        Matrix(double a, double b, double c, double d, double e, double f) {
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.e = e;
            this.f = f;
        }

        static Matrix translate(double x, double y) {
            return new Matrix(1.0, 0.0, 0.0, 1.0, x, y);
        }

        static Matrix scale(double sx, double sy) {
            return new Matrix(sx, 0.0, 0.0, sy, 0.0, 0.0);
        }

        static Matrix rotate(double degrees, double cx, double cy) {
            double radians = Math.toRadians(degrees);
            double cos = Math.cos(radians);
            double sin = Math.sin(radians);
            double e = cx - cos * cx + sin * cy;
            double f = cy - sin * cx - cos * cy;
            return new Matrix(cos, sin, -sin, cos, e, f);
        }

        static Matrix skewX(double degrees) {
            return new Matrix(1.0, 0.0, Math.tan(Math.toRadians(degrees)), 1.0, 0.0, 0.0);
        }

        static Matrix skewY(double degrees) {
            return new Matrix(1.0, Math.tan(Math.toRadians(degrees)), 0.0, 1.0, 0.0, 0.0);
        }

        Matrix multiply(Matrix other) {
            double na = a * other.a + c * other.b;
            double nb = b * other.a + d * other.b;
            double nc = a * other.c + c * other.d;
            double nd = b * other.c + d * other.d;
            double ne = a * other.e + c * other.f + e;
            double nf = b * other.e + d * other.f + f;
            if (!finite(na) || !finite(nb) || !finite(nc) || !finite(nd) || !finite(ne) || !finite(nf)) {
                throw new IconParseException("SVG transform is out of range");
            }
            return new Matrix(na, nb, nc, nd, ne, nf);
        }

        double applyX(double x, double y) {
            double value = a * x + c * y + e;
            if (!finite(value) || Math.abs(value) > MAX_RESULT_COORDINATE) {
                throw new IconParseException("SVG transform produced an out-of-range coordinate");
            }
            return value;
        }

        double applyY(double x, double y) {
            double value = b * x + d * y + f;
            if (!finite(value) || Math.abs(value) > MAX_RESULT_COORDINATE) {
                throw new IconParseException("SVG transform produced an out-of-range coordinate");
            }
            return value;
        }

        double scaleFactor() {
            double det = Math.abs(a * d - b * c);
            if (!finite(det)) {
                throw new IconParseException("SVG transform is out of range");
            }
            return det == 0.0 ? 0.0 : Math.sqrt(det);
        }

        private static boolean finite(double value) {
            return Double.isFinite(value) && Math.abs(value) <= 1e12;
        }
    }
}
