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

import io.github.naofum.mermaid4j.AsciiDiagram;
import io.github.naofum.mermaid4j.AsciiOptions;
import io.github.naofum.mermaid4j.MermaidDiagram;
import io.github.naofum.mermaid4j.MermaidException;
import io.github.naofum.mermaid4j.MermaidRenderer;
import io.github.naofum.mermaid4j.RenderWarning;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;

/**
 * CLI の実行処理。引数解析、描画、ファイル入出力、警告・エラー出力を担当する。
 */
final class Cli {

    static final int EXIT_OK = 0;
    static final int EXIT_ERROR = 1;
    static final int EXIT_USAGE = 2;

    private static final String HELP_TEXT = """
            Usage: mermaid4j [options] <input>

            Render a Mermaid diagram from a UTF-8 file to SVG, PNG, or ASCII text.

            Options:
              -o, --output <file>       Output file; .svg, .png, or .txt selects the format,
                                        or - for ASCII text to standard output (required)
                  --charset <name>      ASCII drawing glyphs: unicode or ascii (default: unicode, .txt or - only)
                  --scale <factor>      PNG scale factor from 0.25 to 4.0 (default: 1.0, PNG only)
                  --theme <name>        Theme: default, neutral, forest, dark, redux, redux-dark, or base (SVG/PNG only)
                  --look <name>         Look: classic or handDrawn (SVG/PNG only)
                  --font-family <list>  CSS font-family list (SVG/PNG only)
                  --font-size <px>      Base font size from 6 to 72 (SVG/PNG only)
                  --background <color>  Background color: #rrggbb or transparent (SVG/PNG only)
                  --icon-pack <file>    Local Iconify JSON icon pack file (SVG/PNG only, repeatable)
              -h, --help                Show this help and exit
                  --version             Show the version and exit
            """;

    private Cli() {
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        CliArguments.Parsed parsed;
        try {
            parsed = CliArguments.parse(args);
        } catch (CliArguments.UsageException e) {
            error(err, e.getMessage());
            return EXIT_USAGE;
        }

        if (parsed.action() == CliArguments.Action.HELP) {
            out.print(HELP_TEXT);
            out.flush();
            return EXIT_OK;
        }
        if (parsed.action() == CliArguments.Action.VERSION) {
            out.println(version());
            out.flush();
            return EXIT_OK;
        }

        CliArguments.Options options = parsed.options();
        MermaidRenderer renderer;
        try {
            renderer = buildRenderer(options);
        } catch (CliArguments.UsageException e) {
            error(err, e.getMessage());
            return EXIT_USAGE;
        } catch (IconPackException e) {
            error(err, e.getMessage());
            return EXIT_ERROR;
        }
        return execute(options, renderer, out, err);
    }

    private static MermaidRenderer buildRenderer(CliArguments.Options options)
            throws CliArguments.UsageException, IconPackException {
        MermaidRenderer.Builder builder = MermaidRenderer.builder();
        if (options.theme() != null) {
            builder.theme(options.theme());
        }
        if (options.look() != null) {
            builder.look(options.look());
        }
        if (options.fontFamily() != null) {
            try {
                builder.fontFamily(options.fontFamily());
            } catch (IllegalArgumentException e) {
                throw new CliArguments.UsageException("Invalid value for --font-family: " + e.getMessage());
            }
        }
        if (options.fontSize() != null) {
            builder.fontSize(options.fontSize());
        }
        if (options.background() != null) {
            try {
                builder.backgroundColor(options.background());
            } catch (IllegalArgumentException e) {
                throw new CliArguments.UsageException("Invalid value for --background: " + e.getMessage());
            }
        }
        for (String path : options.iconPacks()) {
            String json;
            try {
                json = Files.readString(Path.of(path), StandardCharsets.UTF_8);
            } catch (IOException | InvalidPathException e) {
                throw new IconPackException("Failed to read icon pack file '" + path + "': " + detail(e));
            }
            try {
                builder.iconPack(json);
            } catch (IllegalArgumentException e) {
                throw new IconPackException("Failed to load icon pack '" + path + "': " + e.getMessage());
            }
        }
        return builder.build();
    }

    private static final class IconPackException extends Exception {

        private static final long serialVersionUID = 1L;

        IconPackException(String message) {
            super(message);
        }
    }

    private static int execute(CliArguments.Options options, MermaidRenderer renderer, PrintStream out,
                               PrintStream err) {
        String source;
        try {
            source = Files.readString(Path.of(options.input()), StandardCharsets.UTF_8);
        } catch (IOException | InvalidPathException e) {
            error(err, "Failed to read input file '" + options.input() + "': " + detail(e));
            return EXIT_ERROR;
        }

        byte[] outputBytes;
        List<RenderWarning> warnings;
        try {
            if (options.format() == CliArguments.Format.ASCII) {
                AsciiDiagram diagram = renderer.renderAscii(source,
                        AsciiOptions.builder().charset(options.asciiCharset()).build());
                outputBytes = diagram.text().getBytes(StandardCharsets.UTF_8);
                warnings = diagram.warnings();
            } else {
                MermaidDiagram diagram = renderer.render(source);
                if (options.format() == CliArguments.Format.PNG) {
                    outputBytes = diagram.png(options.scale());
                } else {
                    outputBytes = diagram.svg().getBytes(StandardCharsets.UTF_8);
                }
                warnings = diagram.warnings();
            }
        } catch (MermaidException e) {
            error(err, "Failed to render '" + options.input() + "': " + e.getMessage());
            return EXIT_ERROR;
        }

        if (options.output().equals("-")) {
            out.write(outputBytes, 0, outputBytes.length);
            out.flush();
        } else {
            try {
                Files.write(Path.of(options.output()), outputBytes);
            } catch (IOException | InvalidPathException e) {
                error(err, "Failed to write output file '" + options.output() + "': " + detail(e));
                return EXIT_ERROR;
            }
        }

        for (RenderWarning warning : warnings) {
            printWarning(err, warning);
        }
        err.flush();
        return EXIT_OK;
    }

    static String version() {
        String implementationVersion = Main.class.getPackage().getImplementationVersion();
        return "mermaid4j-cli " + (implementationVersion == null || implementationVersion.isBlank()
                ? "dev" : implementationVersion);
    }

    private static void printWarning(PrintStream err, RenderWarning warning) {
        String location = warning.line() > 0 || warning.column() > 0
                ? " (line " + warning.line() + ", column " + warning.column() + ")"
                : "";
        err.println("warning: " + warning.code() + location + ": " + warning.message());
    }

    private static void error(PrintStream err, String message) {
        err.println("error: " + message);
        err.flush();
    }

    private static String detail(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
