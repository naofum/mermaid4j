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

import io.github.naofum.mermaid4j.MermaidDiagram;
import io.github.naofum.mermaid4j.MermaidRenderer;
import io.github.naofum.mermaid4j.Theme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class CliTest {

    private static final String SIMPLE_FLOW = "flowchart LR\n  A[開始] --> B[終了]\n";

    @Test
    void convertsMermaidFileToSvg(@TempDir Path dir) throws Exception {
        Path input = writeInput(dir, SIMPLE_FLOW);
        Path output = dir.resolve("flow.svg");

        Result result = run(input.toString(), "-o", output.toString());

        assertThat(result.exitCode()).isZero();
        assertThat(result.stdout()).isEmpty();
        assertThat(result.stderr()).isEmpty();
        String svg = Files.readString(output, StandardCharsets.UTF_8);
        assertThat(svg).isEqualTo(MermaidRenderer.create().render(SIMPLE_FLOW).svg());
        assertThat(svg)
                .startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .contains("<svg", "開始", "終了");
    }

    @Test
    void convertsMermaidFileToPngAtDefaultAndCustomScales(@TempDir Path dir) throws Exception {
        Path input = writeInput(dir, SIMPLE_FLOW);
        MermaidDiagram diagram = MermaidRenderer.create().render(SIMPLE_FLOW);

        Path defaultPng = dir.resolve("default.png");
        Result defaultResult = run(input.toString(), "--output", defaultPng.toString());
        assertThat(defaultResult.exitCode()).isZero();
        assertThat(defaultResult.stdout()).isEmpty();
        assertThat(defaultResult.stderr()).isEmpty();
        byte[] png = Files.readAllBytes(defaultPng);
        assertThat(png[0] & 0xff).isEqualTo(0x89);
        assertThat(png[1] & 0xff).isEqualTo(0x50);
        assertThat(png[2] & 0xff).isEqualTo(0x4e);
        assertThat(png[3] & 0xff).isEqualTo(0x47);
        BufferedImage defaultImage = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(defaultImage.getWidth()).isEqualTo(diagram.width());
        assertThat(defaultImage.getHeight()).isEqualTo(diagram.height());

        Path scaledPng = dir.resolve("SCALED.PNG");
        Result scaledResult = run(input.toString(), "-o", scaledPng.toString(), "--scale", "0.5");
        assertThat(scaledResult.exitCode()).isZero();
        assertThat(scaledResult.stdout()).isEmpty();
        assertThat(scaledResult.stderr()).isEmpty();
        BufferedImage scaledImage = ImageIO.read(new ByteArrayInputStream(Files.readAllBytes(scaledPng)));
        assertThat(scaledImage.getWidth()).isEqualTo(Math.max(1, (int) Math.ceil(diagram.width() * 0.5)));
        assertThat(scaledImage.getHeight()).isEqualTo(Math.max(1, (int) Math.ceil(diagram.height() * 0.5)));
    }

    @Test
    void passesThemeFontBackgroundAndFontSizeOptions(@TempDir Path dir) throws Exception {
        Path input = writeInput(dir, SIMPLE_FLOW);
        Path output = dir.resolve("styled.svg");

        Result result = run(input.toString(),
                "--theme=dark",
                "--font-family=Meiryo, sans-serif",
                "--font-size=20",
                "--background=#112233",
                "--output=" + output);

        assertThat(result.exitCode()).isZero();
        String expected = MermaidRenderer.builder()
                .theme(Theme.DARK)
                .fontFamily("Meiryo, sans-serif")
                .fontSize(20)
                .backgroundColor("#112233")
                .build()
                .render(SIMPLE_FLOW)
                .svg();
        assertThat(Files.readString(output, StandardCharsets.UTF_8)).isEqualTo(expected);
    }

    @Test
    void printsWarningsToStderrAndStillWritesOutput(@TempDir Path dir) throws Exception {
        String source = "---\nconfig:\n  unknownKey: true\n---\nflowchart LR\n  A --> B\n"
                + "  click A \"https://example.com\"\n";
        Path input = writeInput(dir, source);
        Path output = dir.resolve("warning.svg");

        Result result = run(input.toString(), "-o", output.toString());

        assertThat(result.exitCode()).isZero();
        assertThat(result.stdout()).isEmpty();
        assertThat(output).exists();
        assertThat(result.stderr())
                .contains("warning: CONFIG_UNKNOWN_KEY:")
                .contains("warning: DIRECTIVE_IGNORED (line 7, column 3):");
    }

    @Test
    void renderErrorsExitOneWithoutCreatingOutput(@TempDir Path dir) throws Exception {
        Path parseError = writeInput(dir, "flowchart LR\n  A[unterminated --> B\n");
        Path parseOutput = dir.resolve("parse.svg");
        Files.writeString(parseOutput, "keep", StandardCharsets.UTF_8);
        Result parseResult = run(parseError.toString(), "-o", parseOutput.toString());
        assertThat(parseResult.exitCode()).isEqualTo(1);
        assertThat(parseResult.stdout()).isEmpty();
        assertThat(parseResult.stderr()).contains("error: Failed to render").contains("line 2");
        assertThat(Files.readString(parseOutput, StandardCharsets.UTF_8)).isEqualTo("keep");

        Path unsupported = writeInput(dir, "flowchart-elk\n  A --> B\n");
        Path unsupportedOutput = dir.resolve("unsupported.svg");
        Result unsupportedResult = run(unsupported.toString(), "-o", unsupportedOutput.toString());
        assertThat(unsupportedResult.exitCode()).isEqualTo(1);
        assertThat(unsupportedResult.stdout()).isEmpty();
        assertThat(unsupportedResult.stderr()).contains("error: Failed to render", "Unsupported diagram type");
        assertThat(unsupportedOutput).doesNotExist();
    }

    @Test
    void readAndWriteErrorsExitOne(@TempDir Path dir) throws Exception {
        Path missing = dir.resolve("missing.mmd");
        Path output = dir.resolve("out.svg");
        Result missingResult = run(missing.toString(), "-o", output.toString());
        assertThat(missingResult.exitCode()).isEqualTo(1);
        assertThat(missingResult.stdout()).isEmpty();
        assertThat(missingResult.stderr()).contains("error: Failed to read input file").contains("missing.mmd");
        assertThat(output).doesNotExist();

        Path input = writeInput(dir, SIMPLE_FLOW);
        Path unwritable = dir.resolve("no-such-dir").resolve("out.svg");
        Result writeResult = run(input.toString(), "-o", unwritable.toString());
        assertThat(writeResult.exitCode()).isEqualTo(1);
        assertThat(writeResult.stdout()).isEmpty();
        assertThat(writeResult.stderr()).contains("error: Failed to write output file").contains("out.svg");
        assertThat(unwritable).doesNotExist();
    }

    @Test
    void missingUnknownAndDuplicateArgumentsExitTwo(@TempDir Path dir) throws Exception {
        Path input = writeInput(dir, SIMPLE_FLOW);
        Path output = dir.resolve("out.svg");

        Result noArgs = run();
        assertThat(noArgs.exitCode()).isEqualTo(2);
        assertThat(noArgs.stdout()).isEmpty();
        assertThat(noArgs.stderr()).isEqualTo("error: Missing input file" + System.lineSeparator());

        Result missingOutput = run(input.toString());
        assertThat(missingOutput.exitCode()).isEqualTo(2);
        assertThat(missingOutput.stderr()).contains("error: Missing required option: --output");

        Result unknown = run(input.toString(), "-o", output.toString(), "--bogus");
        assertThat(unknown.exitCode()).isEqualTo(2);
        assertThat(unknown.stderr()).contains("error: Unknown option: --bogus");

        Result missingValue = run(input.toString(), "-o");
        assertThat(missingValue.exitCode()).isEqualTo(2);
        assertThat(missingValue.stderr()).contains("error: Missing value for option: -o");

        Result extra = run(input.toString(), input.toString(), "-o", output.toString());
        assertThat(extra.exitCode()).isEqualTo(2);
        assertThat(extra.stderr()).contains("error: Unexpected argument:");

        Result duplicate = run(input.toString(), "-o", output.toString(), "--theme", "dark", "--theme", "forest");
        assertThat(duplicate.exitCode()).isEqualTo(2);
        assertThat(duplicate.stderr()).contains("error: Option --theme may only be specified once");

        Result stdin = run("-", "-o", output.toString());
        assertThat(stdin.exitCode()).isEqualTo(2);
        assertThat(stdin.stderr()).contains("error: Input from standard input is not supported");

        Result stdout = run(input.toString(), "-o", "-");
        assertThat(stdout.exitCode()).isEqualTo(2);
        assertThat(stdout.stderr()).contains("error: Output to standard output is not supported");

        assertThat(output).doesNotExist();
    }

    @Test
    void invalidOptionValuesExitTwoWithoutCreatingOutput(@TempDir Path dir) throws Exception {
        Path input = writeInput(dir, SIMPLE_FLOW);
        Path output = dir.resolve("out.svg");

        assertUsageError(input, output, "--theme", "blue");
        assertUsageError(input, output, "--font-size", "5");
        assertUsageError(input, output, "--font-size", "73");
        assertUsageError(input, output, "--font-size", "abc");
        assertUsageError(input, output, "--font-family", " ");
        assertUsageError(input, output, "--background", "red");

        Path pngOutput = dir.resolve("out.png");
        assertUsageError(input, pngOutput, "--scale", "0.2");
        assertUsageError(input, pngOutput, "--scale", "4.1");
        assertUsageError(input, pngOutput, "--scale", "NaN");
        assertUsageError(input, pngOutput, "--scale", "1d");
        Result badScale = run(input.toString(), "-o", pngOutput.toString(), "--scale", "0.24");
        assertThat(badScale.exitCode()).isEqualTo(2);
        assertThat(badScale.stderr()).contains("Invalid value for --scale");
        assertThat(pngOutput).doesNotExist();
    }

    @Test
    void scaleWithSvgAndUnsupportedOutputExtensionExitTwo(@TempDir Path dir) throws Exception {
        Path input = writeInput(dir, SIMPLE_FLOW);
        Path svg = dir.resolve("out.svg");
        Result scaleOnSvg = run(input.toString(), "-o", svg.toString(), "--scale", "2");
        assertThat(scaleOnSvg.exitCode()).isEqualTo(2);
        assertThat(scaleOnSvg.stderr()).contains("Option --scale can only be used with PNG output");
        assertThat(svg).doesNotExist();

        Path txt = dir.resolve("out.txt");
        Result badExtension = run(input.toString(), "-o", txt.toString());
        assertThat(badExtension.exitCode()).isEqualTo(2);
        assertThat(badExtension.stderr()).contains("Output file must end with .svg or .png");
        assertThat(txt).doesNotExist();
    }

    @Test
    void helpAndVersionPrintToStdoutAndExitZero() {
        for (String option : new String[] {"-h", "--help"}) {
            Result result = run(option);
            assertThat(result.exitCode()).isZero();
            assertThat(result.stderr()).isEmpty();
            assertThat(result.stdout())
                    .contains("Usage: mermaid4j [options] <input>")
                    .contains("--output", "--scale", "--theme", "--font-family", "--font-size", "--background",
                            "--help", "--version");
        }

        Result version = run("--version");
        assertThat(version.exitCode()).isZero();
        assertThat(version.stderr()).isEmpty();
        assertThat(version.stdout().trim()).isEqualTo(Cli.version());
    }

    private static void assertUsageError(Path input, Path output, String... extraArgs) {
        String[] args = new String[3 + extraArgs.length];
        args[0] = input.toString();
        System.arraycopy(extraArgs, 0, args, 1, extraArgs.length);
        args[1 + extraArgs.length] = "-o";
        args[2 + extraArgs.length] = output.toString();
        Result result = run(args);
        assertThat(result.exitCode()).as("args %s", String.join(" ", args)).isEqualTo(2);
        assertThat(result.stdout()).isEmpty();
        assertThat(result.stderr()).startsWith("error: ");
        assertThat(output).doesNotExist();
    }

    private static Path writeInput(Path dir, String source) throws Exception {
        Path input = dir.resolve("input.mmd");
        Files.writeString(input, source, StandardCharsets.UTF_8);
        return input;
    }

    private static Result run(String... args) {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        int exitCode;
        try (PrintStream out = new PrintStream(stdout, true, StandardCharsets.UTF_8);
             PrintStream err = new PrintStream(stderr, true, StandardCharsets.UTF_8)) {
            exitCode = Cli.run(args, out, err);
        }
        return new Result(exitCode, stdout.toString(StandardCharsets.UTF_8), stderr.toString(StandardCharsets.UTF_8));
    }

    private record Result(int exitCode, String stdout, String stderr) {
    }
}
