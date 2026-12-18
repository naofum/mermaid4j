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
package io.github.naofum.mermaid4j.cli;

/**
 * {@code mermaid4j} コマンドのエントリーポイント。
 *
 * <p>UTF-8 の Mermaid 図ファイルを読み込み、SVG または PNG に変換して書き出す。
 * 終了コードは成功時が 0、描画または入出力の失敗時が 1、コマンドライン引数の誤り時が 2 である。</p>
 */
public final class Main {

    private Main() {
    }

    /**
     * コマンドラインから実行する。
     *
     * @param args コマンドライン引数
     */
    public static void main(String[] args) {
        int exitCode = Cli.run(args, System.out, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }
}
