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
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IconifyJsonParserTest {

    private static final String BASIC = """
            {
              "prefix": "demo",
              "info": {"name": "Self-authored demo pack"},
              "icons": {
                "box": {"body": "<rect x='2' y='2' width='20' height='20' fill='currentColor'/>"},
                "wide": {"body": "<rect width='24' height='12'/>", "width": 24, "height": 12},
                "vb": {"body": "<path d='M0 0h1v1z'/>", "viewBox": "1 2 10 20", "left": 3},
                "arr": {"body": "<path d='M0 0h1v1z'/>", "viewBox": [4, 5, 6, 7], "width": 8},
                "escaped": {"body": "\\u003crect width='2' height='2'/\\u003e", "width": 1e1},
                "neutral": {"body": "<path d='M0 0h4v4z'/>", "rotate": 0, "hFlip": false, "vFlip": false}
              },
              "aliases": {
                "aliasBox": {"parent": "box"},
                "aliasChain": {"parent": "aliasBox"}
              },
              "unknownMetadata": {"anything": [1, 2, 3]}
            }
            """;

    @Test
    void parsesDefaultsAliasesViewBoxAndEscapes() {
        IconPack pack = IconifyJsonParser.parse("\uFEFF" + BASIC);
        assertThat(pack.prefix()).isEqualTo("demo");
        assertThat(pack.size()).isEqualTo(8);
        assertThat(pack.hasIcon("box")).isTrue();
        assertThat(pack.hasIcon("missing")).isFalse();
        assertThat(pack.icon("missing")).isNull();

        IconDefinition box = pack.icon("box");
        assertThat(box.left()).isZero();
        assertThat(box.top()).isZero();
        assertThat(box.width()).isEqualTo(16.0);
        assertThat(box.height()).isEqualTo(16.0);
        assertThat(box.body()).contains("currentColor");
        assertThat(pack.icons()).containsKey("aliasBox");

        IconDefinition wide = pack.icon("wide");
        assertThat(wide.width()).isEqualTo(24.0);
        assertThat(wide.height()).isEqualTo(12.0);

        IconDefinition vb = pack.icon("vb");
        assertThat(vb.left()).isEqualTo(3.0);
        assertThat(vb.top()).isEqualTo(2.0);
        assertThat(vb.width()).isEqualTo(10.0);
        assertThat(vb.height()).isEqualTo(20.0);

        IconDefinition arr = pack.icon("arr");
        assertThat(arr.left()).isEqualTo(4.0);
        assertThat(arr.top()).isEqualTo(5.0);
        assertThat(arr.width()).isEqualTo(8.0);
        assertThat(arr.height()).isEqualTo(7.0);

        IconDefinition escapedBody = pack.icon("escaped");
        assertThat(escapedBody.width()).isEqualTo(10.0);
        assertThat(escapedBody.height()).isEqualTo(16.0);
        assertThat(escapedBody.body()).startsWith("<rect");

        assertThat(pack.icon("aliasBox")).isSameAs(box);
        assertThat(pack.icon("aliasChain")).isSameAs(box);
        assertThat(pack.icon("neutral")).isNotNull();

        IconGraphic first = box.graphic();
        IconGraphic second = box.graphic();
        assertThat(second).isSameAs(first);
        assertThat(first.warnings()).isEmpty();
        assertThat(first.shapes()).hasSize(1);
    }

    @Test
    void packAndIconGeometryOverridesApplyInOrder() {
        String json = """
                {
                  "prefix": "geo",
                  "viewBox": [2, 3, 20, 30],
                  "width": 40,
                  "height": 50,
                  "icons": {
                    "defaults": {"body": "<rect width='1' height='1'/>"},
                    "override": {"body": "<rect width='1' height='1'/>", "viewBox": "0 0 10 12", "left": 5, "width": 7},
                    "fields": {"body": "<rect width='1' height='1'/>", "left": -2, "top": -3, "width": 8, "height": 9}
                  }
                }
                """;
        IconPack pack = IconifyJsonParser.parse(json);
        IconDefinition defaults = pack.icon("defaults");
        assertThat(defaults.left()).isEqualTo(2.0);
        assertThat(defaults.top()).isEqualTo(3.0);
        assertThat(defaults.width()).isEqualTo(40.0);
        assertThat(defaults.height()).isEqualTo(50.0);
        IconDefinition override = pack.icon("override");
        assertThat(override.left()).isEqualTo(5.0);
        assertThat(override.top()).isZero();
        assertThat(override.width()).isEqualTo(7.0);
        assertThat(override.height()).isEqualTo(12.0);
        IconDefinition fields = pack.icon("fields");
        assertThat(fields.left()).isEqualTo(-2.0);
        assertThat(fields.top()).isEqualTo(-3.0);
        assertThat(fields.width()).isEqualTo(8.0);
        assertThat(fields.height()).isEqualTo(9.0);
    }

    @Test
    void rejectsMalformedJsonAndInvalidPackMetadata() {
        assertThatThrownBy(() -> IconifyJsonParser.parse(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be null");
        assertThatThrownBy(() -> IconifyJsonParser.parse(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("position");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("position");
        assertThatThrownBy(() -> IconifyJsonParser.parse(BASIC + " trailing"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("trailing");
        assertThatThrownBy(() -> IconifyJsonParser.parse("[]"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("root must be an object");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"icons\":{\"a\":{\"body\":\"<path/>\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("prefix");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"bad prefix\",\"icons\":{\"a\":{\"body\":\"<path/>\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("prefix");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\"}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("icons must be an object");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no icons");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"bad name\":{\"body\":\"<path/>\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid icon name");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("body");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"   \"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("body");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"width\":0}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("width");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"height\":-1}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("height");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"width\":\"16\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("number");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"viewBox\":\"0 0 10\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("four numbers");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"viewBox\":[0,0,10,\"x\"]}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("numbers");
        assertThatThrownBy(() -> IconifyJsonParser.parse("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"width\":1e999}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("finite");
    }

    @Test
    void rejectsInvalidAliasesTransformsAndLimits() {
        assertThatThrownBy(() -> IconifyJsonParser.parse(
                "{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\"}},\"aliases\":{\"b\":{}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("parent");
        assertThatThrownBy(() -> IconifyJsonParser.parse(
                "{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\"}},\"aliases\":{\"b\":{\"parent\":\"missing\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown icon alias parent");
        assertThatThrownBy(() -> IconifyJsonParser.parse("""
                {"prefix":"p","icons":{"a":{"body":"<path/>"}},"aliases":{
                  "b":{"parent":"c"},"c":{"parent":"b"}}}
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Circular icon alias");
        assertThatThrownBy(() -> IconifyJsonParser.parse("""
                {"prefix":"p","icons":{"a":{"body":"<path/>"}},"aliases":{"a":{"parent":"a"}}}
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate icon name");
        assertThatThrownBy(() -> IconifyJsonParser.parse("""
                {"prefix":"p","icons":{"a":{"body":"<path/>"}},"aliases":{"b":{"parent":"a","hFlip":true}}}
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported icon transform");
        assertThatThrownBy(() -> IconifyJsonParser.parse(
                "{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"rotate\":1}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported icon transform");
        assertThatThrownBy(() -> IconifyJsonParser.parse(
                "{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"vFlip\":true}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported icon transform");
        assertThatThrownBy(() -> IconifyJsonParser.parse(
                "{\"prefix\":\"p\",\"hFlip\":true,\"icons\":{\"a\":{\"body\":\"<path/>\"}}}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported icon transform");

        String oversizedBody = "{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>"
                + " ".repeat(Limits.MAX_ICON_BODY_CHARS + 1) + "\"}}}";
        assertThatThrownBy(() -> IconifyJsonParser.parse(oversizedBody))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maximum length");

        StringBuilder deep = new StringBuilder("{\"prefix\":\"p\",\"icons\":{\"a\":{\"body\":\"<path/>\",\"extra\":");
        for (int i = 0; i <= Limits.MAX_ICON_PACK_JSON_DEPTH; i++) {
            deep.append('[');
        }
        for (int i = 0; i <= Limits.MAX_ICON_PACK_JSON_DEPTH; i++) {
            deep.append(']');
        }
        deep.append("}}}");
        assertThatThrownBy(() -> IconifyJsonParser.parse(deep.toString()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nesting is too deep");

        String longPack = " ".repeat(Limits.MAX_ICON_PACK_JSON + 1);
        assertThatThrownBy(() -> IconifyJsonParser.parse(longPack))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maximum length");
    }

    @Test
    void validatesPrefixAndIconNamePatterns() {
        assertThat(IconifyJsonParser.isValidPrefix("aws")).isTrue();
        assertThat(IconifyJsonParser.isValidPrefix("my-pack_1")).isTrue();
        assertThat(IconifyJsonParser.isValidPrefix("-bad")).isFalse();
        assertThat(IconifyJsonParser.isValidPrefix("bad:name")).isFalse();
        assertThat(IconifyJsonParser.isValidIconName("s3-bucket.v2_a")).isTrue();
        assertThat(IconifyJsonParser.isValidIconName("has space")).isFalse();
        assertThat(IconifyJsonParser.isValidIconName("a:b")).isFalse();
        assertThat(List.of("aws", "logos").stream().allMatch(IconifyJsonParser::isValidPrefix)).isTrue();
    }
}
