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
 * ASCII テキスト出力のオプション。不変かつスレッドセーフである。
 */
public final class AsciiOptions {

    private static final AsciiOptions DEFAULT = new AsciiOptions(AsciiCharset.UNICODE);

    private final AsciiCharset charset;

    private AsciiOptions(AsciiCharset charset) {
        this.charset = charset;
    }

    /**
     * すべて既定値のオプションを返す。
     *
     * @return 既定のオプション（文字集合は {@link AsciiCharset#UNICODE}）
     */
    public static AsciiOptions defaults() {
        return DEFAULT;
    }

    /**
     * オプションを指定するビルダーを返す。
     *
     * @return ビルダー
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * 罫線・矢印の文字集合を返す。
     *
     * @return 文字集合
     */
    public AsciiCharset charset() {
        return charset;
    }

    /**
     * {@link AsciiOptions} のビルダー。スレッドセーフではない。
     */
    public static final class Builder {

        private AsciiCharset charset = AsciiCharset.UNICODE;

        private Builder() {
        }

        /**
         * 罫線・矢印の文字集合を指定する。
         *
         * @param charset 文字集合（null 不可）
         * @return このビルダー
         */
        public Builder charset(AsciiCharset charset) {
            if (charset == null) {
                throw new IllegalArgumentException("charset must not be null");
            }
            this.charset = charset;
            return this;
        }

        /**
         * オプションを生成する。
         *
         * @return オプション
         */
        public AsciiOptions build() {
            return charset == AsciiCharset.UNICODE ? DEFAULT : new AsciiOptions(charset);
        }
    }
}
