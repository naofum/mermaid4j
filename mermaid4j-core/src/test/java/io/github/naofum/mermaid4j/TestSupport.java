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

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

final class TestSupport {

    static final Set<String> ALLOWED_ELEMENTS = Set.of("svg", "title", "desc", "g", "rect", "circle", "ellipse", "line",
            "polyline", "polygon", "path", "text", "tspan");

    private TestSupport() {
    }

    static Document parse(String svg) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return f.newDocumentBuilder().parse(new InputSource(new StringReader(svg)));
    }

    static void assertCompatibleSvg(MermaidDiagram diagram) throws Exception {
        assertCompatibleSvg(diagram.svg(), diagram.width(), diagram.height(), "m4j");
    }

    static void assertGrayscaleSvg(String svg) throws Exception {
        Document doc = parse(svg);
        List<Element> elements = new ArrayList<>();
        collect(doc.getDocumentElement(), elements);
        for (Element element : elements) {
            for (String attribute : List.of("fill", "stroke")) {
                String value = element.getAttribute(attribute);
                if (value.isEmpty() || value.equals("none")) {
                    continue;
                }
                assertThat(value).as("%s on <%s>", attribute, element.getLocalName())
                        .matches("#[0-9a-fA-F]{6}");
                int r = Integer.parseInt(value.substring(1, 3), 16);
                int g = Integer.parseInt(value.substring(3, 5), 16);
                int b = Integer.parseInt(value.substring(5, 7), 16);
                assertThat(r).as("%s=%s on <%s> is grayscale", attribute, value, element.getLocalName())
                        .isEqualTo(g).isEqualTo(b);
            }
        }
    }

    static void assertCompatibleSvg(String svg, int width, int height, String idPrefix) throws Exception {
        assertThat(svg).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        assertThat(svg).endsWith("\n");
        Document doc = parse(svg);
        Element root = doc.getDocumentElement();
        assertThat(root.getNamespaceURI()).isEqualTo("http://www.w3.org/2000/svg");
        assertThat(root.getLocalName()).isEqualTo("svg");
        assertThat(root.getAttribute("width")).isEqualTo(Integer.toString(width));
        assertThat(root.getAttribute("height")).isEqualTo(Integer.toString(height));
        assertThat(root.getAttribute("viewBox")).isEqualTo("0 0 " + width + " " + height);
        assertThat(width).isPositive();
        assertThat(height).isPositive();

        List<Element> elements = new ArrayList<>();
        collect(root, elements);
        Set<String> ids = new HashSet<>();
        for (Element e : elements) {
            assertThat(ALLOWED_ELEMENTS).contains(e.getLocalName());
            NamedNodeMap attrs = e.getAttributes();
            for (int i = 0; i < attrs.getLength(); i++) {
                Node attr = attrs.item(i);
                String name = attr.getNodeName();
                String value = attr.getNodeValue();
                assertThat(name).doesNotStartWith("on");
                assertThat(name).isNotIn("style", "href", "xlink:href", "class");
                assertThat(value.toLowerCase()).doesNotContain("url(").doesNotContain("javascript:")
                        .doesNotContain("data:").doesNotContain("var(--");
                if (name.equals("id")) {
                    assertThat(value).matches(java.util.regex.Pattern.quote(idPrefix) + "-\\d+");
                    assertThat(ids.add(value)).as("unique id %s", value).isTrue();
                }
            }
        }
        assertThat(svg).doesNotContain("<foreignObject").doesNotContain("<script").doesNotContain("<style")
                .doesNotContain("<marker").doesNotContain("<a ").doesNotContain("<image");
    }

    static void collect(Element e, List<Element> out) {
        out.add(e);
        NodeList children = e.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n instanceof Element child) {
                collect(child, out);
            }
        }
    }

    static List<Element> elementsByLocalName(Document doc, String localName) {
        List<Element> all = new ArrayList<>();
        collect(doc.getDocumentElement(), all);
        List<Element> out = new ArrayList<>();
        for (Element e : all) {
            if (e.getLocalName().equals(localName)) {
                out.add(e);
            }
        }
        return out;
    }

    static String allText(Document doc) {
        List<Element> texts = elementsByLocalName(doc, "tspan");
        StringBuilder sb = new StringBuilder();
        for (Element e : texts) {
            sb.append(e.getTextContent()).append('\n');
        }
        return sb.toString();
    }

    static BufferedImage assertPng(byte[] png, int expectedWidth, int expectedHeight) throws Exception {
        assertThat(png).hasSizeGreaterThan(8);
        assertThat(png[0] & 0xff).isEqualTo(0x89);
        assertThat(png[1] & 0xff).isEqualTo('P');
        assertThat(png[2] & 0xff).isEqualTo('N');
        assertThat(png[3] & 0xff).isEqualTo('G');
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(expectedWidth);
        assertThat(image.getHeight()).isEqualTo(expectedHeight);
        return image;
    }

    static MermaidDiagram render(String source) {
        return MermaidRenderer.create().render(source);
    }

    static String readSvg(MermaidDiagram diagram) {
        return new String(diagram.svg().getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }
}
