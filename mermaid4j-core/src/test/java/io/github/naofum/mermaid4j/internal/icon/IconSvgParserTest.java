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

import io.github.naofum.mermaid4j.internal.color.Rgba;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.geom.Path;
import io.github.naofum.mermaid4j.internal.geom.Rect;
import io.github.naofum.mermaid4j.internal.scene.Fill;
import io.github.naofum.mermaid4j.internal.scene.LineCap;
import io.github.naofum.mermaid4j.internal.scene.LineJoin;
import io.github.naofum.mermaid4j.internal.scene.PathNode;
import io.github.naofum.mermaid4j.internal.scene.SceneNode;
import io.github.naofum.mermaid4j.internal.scene.Stroke;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

class IconSvgParserTest {

    private static IconGraphic parse(String body) {
        return IconSvgParser.parse(body, 0.0, 0.0, 24.0, 24.0);
    }

    private static Path.MoveTo move(Path path) {
        return (Path.MoveTo) path.segments().get(0);
    }

    private static void assertPoint(double actualX, double actualY, double expectedX, double expectedY) {
        assertThat(actualX).isCloseTo(expectedX, offset(1e-6));
        assertThat(actualY).isCloseTo(expectedY, offset(1e-6));
    }

    @Test
    void convertsBasicShapesStylesAndInheritedColors() {
        IconGraphic graphic = IconSvgParser.parse("""
                <g fill='#112233' stroke='currentColor' stroke-width='2' stroke-linecap='round'
                   stroke-linejoin='bevel' stroke-dasharray='2 1' opacity='0.5'>
                  <path d='M1 1h4v4z'/>
                  <rect x='10' y='1' width='4' height='4' rx='1' fill='rgb(255, 0, 0)' fill-opacity='0.5'/>
                  <circle cx='20' cy='5' r='2' fill='none'/>
                  <ellipse cx='5' cy='15' rx='3' ry='2' stroke='#00ff00'/>
                  <line x1='10' y1='15' x2='14' y2='15' stroke='blue'/>
                  <polyline points='1,20 2,22 3,20' fill='none' stroke='currentColor'/>
                  <polygon points='15,20 18,20 16.5,22'/>
                </g>
                """, 0.0, 0.0, 24.0, 24.0);
        assertThat(graphic.warnings()).isEmpty();
        assertThat(graphic.shapes()).hasSize(7);

        IconShape path = graphic.shapes().get(0);
        assertThat(path.path().segments()).hasSize(4);
        assertPoint(move(path.path()).x(), move(path.path()).y(), 1, 1);
        assertThat(path.path().segments().get(3)).isInstanceOf(Path.Close.class);
        assertThat(path.fill().present()).isTrue();
        assertThat(path.fill().currentColor()).isFalse();
        assertThat(path.fill().color().hex()).isEqualTo("#112233");
        assertThat(path.fillOpacity()).isCloseTo(0.5, offset(1e-9));
        assertThat(path.stroke().present()).isTrue();
        assertThat(path.stroke().currentColor()).isTrue();
        assertThat(path.strokeOpacity()).isCloseTo(0.5, offset(1e-9));
        assertThat(path.strokeWidth()).isCloseTo(2.0, offset(1e-9));
        assertThat(path.lineCap()).isEqualTo(LineCap.ROUND);
        assertThat(path.lineJoin()).isEqualTo(LineJoin.BEVEL);
        assertThat(path.dash()).containsExactly(2.0, 1.0);

        IconShape rounded = graphic.shapes().get(1);
        assertThat(rounded.path().segments()).hasSize(10);
        assertThat(rounded.fill().color().hex()).isEqualTo("#ff0000");
        assertThat(rounded.fillOpacity()).isCloseTo(0.25, offset(1e-9));
        assertThat(rounded.stroke().currentColor()).isTrue();

        IconShape circle = graphic.shapes().get(2);
        assertThat(circle.fill().present()).isFalse();
        assertThat(circle.path().segments()).hasSize(6);
        assertThat(circle.stroke().currentColor()).isTrue();

        IconShape ellipse = graphic.shapes().get(3);
        assertThat(ellipse.fill().color().hex()).isEqualTo("#112233");
        assertThat(ellipse.stroke().present()).isTrue();
        assertThat(ellipse.stroke().currentColor()).isFalse();
        assertThat(ellipse.stroke().color().hex()).isEqualTo("#00ff00");

        IconShape line = graphic.shapes().get(4);
        assertThat(line.path().segments()).hasSize(2);
        assertThat(line.stroke().color().hex()).isEqualTo("#0000ff");
        Path.LineTo lineEnd = (Path.LineTo) line.path().segments().get(1);
        assertPoint(lineEnd.x(), lineEnd.y(), 14, 15);

        IconShape polyline = graphic.shapes().get(5);
        assertThat(polyline.fill().present()).isFalse();
        assertThat(polyline.path().segments()).hasSize(3);

        IconShape polygon = graphic.shapes().get(6);
        assertThat(polygon.path().segments()).hasSize(4);
        assertThat(polygon.fill().color().hex()).isEqualTo("#112233");
        assertThat(polygon.path().segments().get(3)).isInstanceOf(Path.Close.class);
    }

    @Test
    void appliesTransformsNestedGroupsAndScalesStroke() {
        IconGraphic translated = parse("""
                <path transform='translate(2 3) scale(2 4)' d='M1 1L2 1'
                      fill='none' stroke='currentColor' stroke-width='1'/>
                """);
        assertThat(translated.warnings()).isEmpty();
        IconShape shape = translated.shapes().get(0);
        Path.MoveTo start = move(shape.path());
        Path.LineTo end = (Path.LineTo) shape.path().segments().get(1);
        assertPoint(start.x(), start.y(), 4, 7);
        assertPoint(end.x(), end.y(), 6, 7);
        assertThat(shape.strokeWidth()).isCloseTo(Math.sqrt(8.0), offset(1e-9));

        IconGraphic rotated = parse("""
                <rect x='0' y='0' width='2' height='1' transform='rotate(90)' fill='currentColor'/>
                """);
        List<Path.Segment> rotatedSegments = rotated.shapes().get(0).path().segments();
        Path.LineTo r1 = (Path.LineTo) rotatedSegments.get(1);
        Path.LineTo r2 = (Path.LineTo) rotatedSegments.get(2);
        Path.LineTo r3 = (Path.LineTo) rotatedSegments.get(3);
        assertPoint(move(rotated.shapes().get(0).path()).x(), move(rotated.shapes().get(0).path()).y(), 0, 0);
        assertPoint(r1.x(), r1.y(), 0, 2);
        assertPoint(r2.x(), r2.y(), -1, 2);
        assertPoint(r3.x(), r3.y(), -1, 0);

        IconGraphic matrix = parse("""
                <path transform='matrix(1 2 3 4 5 6)' d='M1 2L0 0' fill='none' stroke='currentColor'/>
                """);
        Path.MoveTo mStart = move(matrix.shapes().get(0).path());
        Path.LineTo mEnd = (Path.LineTo) matrix.shapes().get(0).path().segments().get(1);
        assertPoint(mStart.x(), mStart.y(), 12, 16);
        assertPoint(mEnd.x(), mEnd.y(), 5, 6);

        IconGraphic nested = parse("""
                <g transform='translate(10)'><g transform='scale(2)'>
                  <path transform='translate(1)' d='M0 0h1v1z' fill='currentColor'/>
                </g></g>
                """);
        List<Path.Segment> nestedSegments = nested.shapes().get(0).path().segments();
        Path.MoveTo n0 = (Path.MoveTo) nestedSegments.get(0);
        Path.LineTo n1 = (Path.LineTo) nestedSegments.get(1);
        Path.LineTo n2 = (Path.LineTo) nestedSegments.get(2);
        assertPoint(n0.x(), n0.y(), 12, 0);
        assertPoint(n1.x(), n1.y(), 14, 0);
        assertPoint(n2.x(), n2.y(), 14, 2);
        assertThat(nestedSegments.get(3)).isInstanceOf(Path.Close.class);

        IconGraphic skewX = parse("<path transform='skewX(45)' d='M0 1L1 0' fill='none' stroke='currentColor'/>");
        Path.MoveTo sx0 = move(skewX.shapes().get(0).path());
        Path.LineTo sx1 = (Path.LineTo) skewX.shapes().get(0).path().segments().get(1);
        assertThat(sx0.x()).isCloseTo(1.0, offset(1e-6));
        assertThat(sx0.y()).isCloseTo(1.0, offset(1e-6));
        assertPoint(sx1.x(), sx1.y(), 1, 0);

        IconGraphic skewY = parse("<path transform='skewY(45)' d='M1 0L0 0' fill='none' stroke='currentColor'/>");
        Path.MoveTo sy0 = move(skewY.shapes().get(0).path());
        assertThat(sy0.x()).isCloseTo(1.0, offset(1e-6));
        assertThat(sy0.y()).isCloseTo(1.0, offset(1e-6));
    }

    @Test
    void parsesPathCommandsSmoothCurvesAndArcs() {
        Path hvz = IconPathData.parse("M1 1 h2 v3 h-1 v-1 Z");
        List<Path.Segment> hvzSegments = hvz.segments();
        assertThat(hvzSegments).hasSize(6);
        Path.LineTo hv1 = (Path.LineTo) hvzSegments.get(1);
        Path.LineTo hv2 = (Path.LineTo) hvzSegments.get(2);
        Path.LineTo hv3 = (Path.LineTo) hvzSegments.get(3);
        Path.LineTo hv4 = (Path.LineTo) hvzSegments.get(4);
        assertPoint(hv1.x(), hv1.y(), 3, 1);
        assertPoint(hv2.x(), hv2.y(), 3, 4);
        assertPoint(hv3.x(), hv3.y(), 2, 4);
        assertPoint(hv4.x(), hv4.y(), 2, 3);
        assertThat(hvzSegments.get(5)).isInstanceOf(Path.Close.class);

        Path implicit = IconPathData.parse("M0 0 1 1 2 2");
        assertThat(implicit.segments()).hasSize(3);
        Path.LineTo implicitEnd = (Path.LineTo) implicit.segments().get(2);
        assertPoint(implicitEnd.x(), implicitEnd.y(), 2, 2);

        Path relativeMove = IconPathData.parse("m1 2 3 4");
        Path.LineTo relEnd = (Path.LineTo) relativeMove.segments().get(1);
        assertPoint(move(relativeMove).x(), move(relativeMove).y(), 1, 2);
        assertPoint(relEnd.x(), relEnd.y(), 4, 6);

        Path cubics = IconPathData.parse("M0 0 C0 10 10 10 10 0 S20 -10 20 0");
        Path.CubicTo secondCubic = (Path.CubicTo) cubics.segments().get(2);
        assertThat(secondCubic.c1x()).isCloseTo(10.0, offset(1e-9));
        assertThat(secondCubic.c1y()).isCloseTo(-10.0, offset(1e-9));
        assertThat(secondCubic.c2x()).isCloseTo(20.0, offset(1e-9));
        assertThat(secondCubic.c2y()).isCloseTo(-10.0, offset(1e-9));

        Path quads = IconPathData.parse("M0 0 Q5 10 10 0 T20 0");
        Path.QuadTo secondQuad = (Path.QuadTo) quads.segments().get(2);
        assertThat(secondQuad.cx()).isCloseTo(15.0, offset(1e-9));
        assertThat(secondQuad.cy()).isCloseTo(-10.0, offset(1e-9));
        assertThat(secondQuad.x()).isCloseTo(20.0, offset(1e-9));
        assertThat(secondQuad.y()).isCloseTo(0.0, offset(1e-9));

        Path arc = IconPathData.parse("M10 0 A10 10 0 0 1 0 10");
        assertThat(arc.segments()).hasSize(2);
        Path.CubicTo arcCubic = (Path.CubicTo) arc.segments().get(1);
        assertThat(arcCubic.c1x()).isCloseTo(10.0, offset(1e-6));
        assertThat(arcCubic.c1y()).isCloseTo(5.522847498307936, offset(1e-6));
        assertThat(arcCubic.c2x()).isCloseTo(5.522847498307936, offset(1e-6));
        assertThat(arcCubic.c2y()).isCloseTo(10.0, offset(1e-6));
        assertPoint(arcCubic.x(), arcCubic.y(), 0, 10);

        Path compactArc = IconPathData.parse("M0 0 a5 5 0 0110 0");
        assertThat(compactArc.segments()).hasSize(3);
        assertThat(compactArc.segments().get(1)).isInstanceOf(Path.CubicTo.class);
        Path.CubicTo compactLast = (Path.CubicTo) compactArc.segments().get(2);
        assertPoint(compactLast.x(), compactLast.y(), 10, 0);

        Path scaledArc = IconPathData.parse("M0 0 A1 1 0 0 0 10 0");
        assertThat(scaledArc.segments()).hasSize(3);
        Path.CubicTo scaledLast = (Path.CubicTo) scaledArc.segments().get(2);
        assertPoint(scaledLast.x(), scaledLast.y(), 10, 0);

        Path zeroRadius = IconPathData.parse("M0 0 A0 5 0 0 1 4 0");
        assertThat(zeroRadius.segments()).hasSize(2);
        Path.LineTo zeroEnd = (Path.LineTo) zeroRadius.segments().get(1);
        assertPoint(zeroEnd.x(), zeroEnd.y(), 4, 0);

        Path samePoint = IconPathData.parse("M0 0 A5 5 0 0 1 0 0");
        assertThat(samePoint.segments()).hasSize(1);

        Path afterClose = IconPathData.parse("M5 5 l2 0 Z l1 1");
        assertThat(afterClose.segments()).hasSize(4);
        Path.LineTo afterCloseEnd = (Path.LineTo) afterClose.segments().get(3);
        assertPoint(afterCloseEnd.x(), afterCloseEnd.y(), 6, 6);

        assertThat(IconPathData.parse("").segments()).isEmpty();
    }

    @Test
    void rejectsMalformedOrOversizedPathData() {
        for (String invalid : List.of(
                "L0 0", "M0", "M0 0 X", "M0 0 A5 5 0 2 0 10 10", "M0 0 C1 1 2 2 3 3 4",
                "M0 0 Z 1", "M0 0 L1e9 0", "M0 0 L.", "M0 0 L1 1e")) {
            assertThatThrownBy(() -> IconPathData.parse(invalid))
                    .as(invalid)
                    .isInstanceOf(IconParseException.class);
        }
        String tooManySegments = "M0 0H" + "1 ".repeat(Limits.MAX_ICON_PATH_SEGMENTS + 1);
        assertThatThrownBy(() -> IconPathData.parse(tooManySegments))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("too many segments");
        String tooLong = "M0 0" + " ".repeat(Limits.MAX_ICON_BODY_CHARS + 1);
        assertThatThrownBy(() -> IconPathData.parse(tooLong))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("maximum length");
    }

    @Test
    void approximatesGradientsAndWarnsForUnsupportedFeatures() {
        IconGraphic graphic = IconSvgParser.parse("""
                <defs>
                  <linearGradient id='g1'><stop stop-color='#ff0000'/><stop stop-color='#0000ff'/></linearGradient>
                  <radialGradient id='g2'><stop stop-color='currentColor'/></radialGradient>
                </defs>
                <path d='M0 0h10v10z' fill='url(#g1)' stroke='url(#g2)' style='fill:green'
                      fill-rule='evenodd' clip-path='url(#c)' mask='url(#m)' filter='url(#f)'/>
                <rect x='3' y='3' width='4' height='4' fill='url(http://example.com/icon.svg#g)'
                      stroke='notacolor' stroke-width='bad' opacity='bad' stroke-linecap='bad'
                      stroke-linejoin='bad' stroke-dasharray='1 x' visibility='sometimes' stroke-dashoffset='2'/>
                <use href='#x'/>
                <image href='https://example.com/a.png' x='0' y='0' width='1' height='1'/>
                <style>.x{fill:red}</style>
                <rect x='0' y='0' width='1' height='1' fill='url(#missing)'/>
                <g transform='bogus(1)' fill='#000000'>
                  <rect x='1' y='1' width='1' height='1' fill='#abcdef' stroke-dasharray='none' fill-rule='nonzero'/>
                </g>
                <g transform='translate(1)' display='none'><rect x='0' y='0' width='2' height='2'/></g>
                <g visibility='hidden'><rect x='0' y='0' width='2' height='2'/></g>
                """, 0.0, 0.0, 24.0, 24.0);
        assertThat(graphic.shapes()).hasSize(4);
        IconShape gradientShape = graphic.shapes().get(0);
        assertThat(gradientShape.fill().present()).isTrue();
        assertThat(gradientShape.fill().color().hex()).isEqualTo("#ff0000");
        assertThat(gradientShape.stroke().currentColor()).isTrue();

        IconShape fallbackShape = graphic.shapes().get(1);
        assertThat(fallbackShape.fill().currentColor()).isTrue();
        assertThat(fallbackShape.stroke().currentColor()).isTrue();
        assertThat(fallbackShape.strokeWidth()).isCloseTo(1.0, offset(1e-9));
        assertThat(fallbackShape.fillOpacity()).isCloseTo(1.0, offset(1e-9));
        assertThat(fallbackShape.strokeOpacity()).isCloseTo(1.0, offset(1e-9));

        IconShape missingGradient = graphic.shapes().get(2);
        assertThat(missingGradient.fill().currentColor()).isTrue();

        IconShape transformedGroup = graphic.shapes().get(3);
        assertThat(transformedGroup.fill().color().hex()).isEqualTo("#abcdef");
        assertThat(transformedGroup.dash()).isEmpty();

        List<String> warnings = graphic.warnings();
        assertThat(warnings).doesNotHaveDuplicates();
        assertThat(warnings).contains(
                "style attribute is ignored",
                "unsupported SVG attribute 'clip-path' ignored",
                "unsupported SVG attribute 'mask' ignored",
                "unsupported SVG attribute 'filter' ignored",
                "unsupported SVG attribute 'stroke-dashoffset' ignored",
                "gradient 'g1' approximated with its first stop color",
                "gradient 'g2' approximated with its first stop color",
                "fill-rule is not supported and is ignored",
                "unsupported paint 'url(http://example.com/icon.svg#g)' for fill; using currentColor",
                "unsupported color 'notacolor' for stroke; using currentColor",
                "unsupported value for attribute 'stroke-width': bad ignored",
                "unsupported value for attribute 'opacity': bad ignored",
                "unsupported value for attribute 'stroke-linecap': bad ignored",
                "unsupported value for attribute 'stroke-linejoin': bad ignored",
                "unsupported value for attribute 'stroke-dasharray': 1 x ignored",
                "unsupported value for attribute 'visibility': sometimes ignored",
                "unsupported SVG element '<use>' ignored",
                "unsupported SVG element '<image>' ignored",
                "unsupported SVG element '<style>' ignored",
                "unsupported paint 'url(#missing)' for fill; using currentColor",
                "unsupported SVG transform 'bogus' ignored");
    }

    @Test
    void rendersCenteredAspectRatioGraphicsAndResolvesColors() {
        IconGraphic wide = IconSvgParser.parse(
                "<rect x='0' y='0' width='24' height='12' fill='currentColor'/>", 0.0, 0.0, 24.0, 12.0);
        Rgba accent = Rgba.of(0x12, 0x34, 0x56);
        List<SceneNode> nodes = wide.render(new Rect(10, 20, 32, 32), accent);
        assertThat(nodes).hasSize(1);
        PathNode node = (PathNode) nodes.get(0);
        assertThat(node.fill().color().hex()).isEqualTo("#123456");
        assertThat(node.fill().opacity()).isCloseTo(1.0, offset(1e-9));
        assertThat(node.stroke()).isNull();
        List<Path.Segment> segments = node.path().segments();
        Path.MoveTo m = (Path.MoveTo) segments.get(0);
        Path.LineTo l1 = (Path.LineTo) segments.get(1);
        Path.LineTo l2 = (Path.LineTo) segments.get(2);
        Path.LineTo l3 = (Path.LineTo) segments.get(3);
        assertPoint(m.x(), m.y(), 10, 28);
        assertPoint(l1.x(), l1.y(), 42, 28);
        assertPoint(l2.x(), l2.y(), 42, 44);
        assertPoint(l3.x(), l3.y(), 10, 44);

        List<SceneNode> headerNodes = wide.render(new Rect(0, 0, 18, 18), accent);
        PathNode header = (PathNode) headerNodes.get(0);
        Path.LineTo headerTopRight = (Path.LineTo) header.path().segments().get(1);
        assertPoint(headerTopRight.x(), headerTopRight.y(), 18, 4.5);

        IconGraphic offset = IconSvgParser.parse(
                "<rect x='100' y='50' width='10' height='10' fill='currentColor'/>",
                100.0, 50.0, 10.0, 10.0);
        PathNode offsetNode = (PathNode) offset.render(new Rect(0, 0, 32, 32), accent).get(0);
        Path.MoveTo offsetMove = (Path.MoveTo) offsetNode.path().segments().get(0);
        Path.LineTo offsetEnd = (Path.LineTo) offsetNode.path().segments().get(2);
        assertPoint(offsetMove.x(), offsetMove.y(), 0, 0);
        assertPoint(offsetEnd.x(), offsetEnd.y(), 32, 32);

        IconGraphic styled = IconSvgParser.parse("""
                <path d='M0 0h10v10H0z' fill='#ff000080' fill-opacity='0.5' stroke='#00ff00'
                      stroke-width='2' stroke-opacity='0.5' opacity='0.5' stroke-linecap='round'
                      stroke-linejoin='bevel' stroke-dasharray='2 1'/>
                """, 0.0, 0.0, 24.0, 24.0);
        PathNode styledNode = (PathNode) styled.render(new Rect(0, 0, 24, 24), accent).get(0);
        Fill fill = styledNode.fill();
        assertThat(fill.color().hex()).isEqualTo("#ff0000");
        assertThat(fill.opacity()).isCloseTo(0.25, offset(1e-9));
        assertThat(fill.effectiveAlpha()).isCloseTo((128.0 / 255.0) * 0.25, offset(1e-9));
        Stroke stroke = styledNode.stroke();
        assertThat(stroke.color().hex()).isEqualTo("#00ff00");
        assertThat(stroke.opacity()).isCloseTo(0.25, offset(1e-9));
        assertThat(stroke.width()).isCloseTo(2.0, offset(1e-9));
        assertThat(stroke.dash()).containsExactly(2.0, 1.0);
        assertThat(stroke.cap()).isEqualTo(LineCap.ROUND);
        assertThat(stroke.join()).isEqualTo(LineJoin.BEVEL);

        IconGraphic invisible = parse("<path d='M0 0h1v1z' fill='none' stroke='none'/>");
        assertThat(invisible.render(new Rect(0, 0, 32, 32), accent)).isEmpty();
    }

    @Test
    void rejectsMalformedXmlUnsafeDeclarationsAndLimits() {
        assertThatThrownBy(() -> IconSvgParser.parse("<!DOCTYPE svg><path d='M0 0h1v1z'/>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("DOCTYPE");
        assertThatThrownBy(() -> IconSvgParser.parse("<g><path d='M0 0h1v1z'/></g></g>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("Mismatched closing tag");
        assertThatThrownBy(() -> IconSvgParser.parse("<g><path d='M0 0h1v1z'/>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("Unclosed element");
        assertThatThrownBy(() -> IconSvgParser.parse("<!-- broken", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("comment");
        assertThatThrownBy(() -> IconSvgParser.parse("<rect x='abc' y='0' width='1' height='1'/>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("Invalid numeric value");
        assertThatThrownBy(() -> IconSvgParser.parse("<polygon points='1 2 3'/>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("points");
        assertThatThrownBy(() -> IconSvgParser.parse(
                "<path transform='translate(1' d='M0 0h1v1z'/>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("transform");
        assertThatThrownBy(() -> IconSvgParser.parse(
                "<path transform='scale(1000000)' d='M1000000 1000000L1 1'/>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("out-of-range");
        assertThatThrownBy(() -> IconSvgParser.parse("<defs><path d='M0 0h1v1z'/></defs>", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("no drawable shapes");
        assertThatThrownBy(() -> IconSvgParser.parse("", 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("no drawable shapes");

        String tooManyElements = "<line/>".repeat(Limits.MAX_ICON_ELEMENTS + 1);
        assertThatThrownBy(() -> IconSvgParser.parse(tooManyElements, 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("maximum element count");
        String tooDeep = "<g>".repeat(Limits.MAX_ICON_DEPTH + 1) + "<path d='M0 0h1v1z'/>"
                + "</g>".repeat(Limits.MAX_ICON_DEPTH + 1);
        assertThatThrownBy(() -> IconSvgParser.parse(tooDeep, 0, 0, 24, 24))
                .isInstanceOf(IconParseException.class)
                .hasMessageContaining("maximum element depth");
    }
}
