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
 * 図の構文エラー。行・列は 1 始まり。
 */
public class MermaidParseException extends MermaidException {

    private static final long serialVersionUID = 1L;

    private final int line;
    private final int column;

    public MermaidParseException(int line, int column, String detail) {
        super("line " + Math.max(1, line) + ", column " + Math.max(1, column) + ": " + detail);
        this.line = Math.max(1, line);
        this.column = Math.max(1, column);
    }

    public MermaidParseException(int line, int column, String detail, Throwable cause) {
        super("line " + Math.max(1, line) + ", column " + Math.max(1, column) + ": " + detail, cause);
        this.line = Math.max(1, line);
        this.column = Math.max(1, column);
    }

    /**
     * エラーの行番号（1 始まり）。
     *
     * @return 行番号
     */
    public int line() {
        return line;
    }

    /**
     * エラーの列番号（1 始まり、行頭からのコードポイント数 + 1）。
     *
     * @return 列番号
     */
    public int column() {
        return column;
    }
}
