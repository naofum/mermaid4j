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

import io.github.naofum.mermaid4j.AsciiCharset;
import io.github.naofum.mermaid4j.Look;
import io.github.naofum.mermaid4j.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * CLI のコマンドライン引数を解析・検証する。
 */
final class CliArguments {

    enum Action {
        RENDER,
        HELP,
        VERSION
    }

    enum Format {
        SVG,
        PNG,
        ASCII
    }

    record Options(String input, String output, Format format, Theme theme, Look look, String fontFamily,
                   Double fontSize, String background, double scale, List<String> iconPacks,
                   AsciiCharset asciiCharset) {

        Options {
            iconPacks = List.copyOf(iconPacks);
        }
    }

    record Parsed(Action action, Options options) {
    }

    static final class UsageException extends Exception {

        private static final long serialVersionUID = 1L;

        UsageException(String message) {
            super(message);
        }
    }

    private static final Pattern DECIMAL =
            Pattern.compile("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");

    private CliArguments() {
    }

    static Parsed parse(String[] args) throws UsageException {
        String input = null;
        String output = null;
        String themeValue = null;
        String lookValue = null;
        String fontFamily = null;
        String fontSizeValue = null;
        String background = null;
        String scaleValue = null;
        String charsetValue = null;
        List<String> iconPacks = new ArrayList<>();
        boolean optionsEnded = false;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!optionsEnded && arg.equals("--")) {
                optionsEnded = true;
                continue;
            }
            if (!optionsEnded && arg.startsWith("--")) {
                if (arg.equals("--help")) {
                    return new Parsed(Action.HELP, null);
                }
                if (arg.equals("--version")) {
                    return new Parsed(Action.VERSION, null);
                }
                int equals = arg.indexOf('=');
                String name = equals >= 0 ? arg.substring(0, equals) : arg;
                String inlineValue = equals >= 0 ? arg.substring(equals + 1) : null;
                switch (name) {
                    case "--output" -> {
                        if (output != null) {
                            throw duplicate("--output");
                        }
                        if (inlineValue != null) {
                            output = inlineValue;
                        } else {
                            output = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--theme" -> {
                        if (themeValue != null) {
                            throw duplicate("--theme");
                        }
                        if (inlineValue != null) {
                            themeValue = inlineValue;
                        } else {
                            themeValue = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--look" -> {
                        if (lookValue != null) {
                            throw duplicate("--look");
                        }
                        if (inlineValue != null) {
                            lookValue = inlineValue;
                        } else {
                            lookValue = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--font-family" -> {
                        if (fontFamily != null) {
                            throw duplicate("--font-family");
                        }
                        if (inlineValue != null) {
                            fontFamily = inlineValue;
                        } else {
                            fontFamily = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--font-size" -> {
                        if (fontSizeValue != null) {
                            throw duplicate("--font-size");
                        }
                        if (inlineValue != null) {
                            fontSizeValue = inlineValue;
                        } else {
                            fontSizeValue = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--background" -> {
                        if (background != null) {
                            throw duplicate("--background");
                        }
                        if (inlineValue != null) {
                            background = inlineValue;
                        } else {
                            background = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--icon-pack" -> {
                        String value = inlineValue != null ? inlineValue : requireNext(args, i, name);
                        if (inlineValue == null) {
                            i++;
                        }
                        if (value.isEmpty()) {
                            throw new UsageException("Option --icon-pack requires a non-empty file path");
                        }
                        iconPacks.add(value);
                    }
                    case "--scale" -> {
                        if (scaleValue != null) {
                            throw duplicate("--scale");
                        }
                        if (inlineValue != null) {
                            scaleValue = inlineValue;
                        } else {
                            scaleValue = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--charset" -> {
                        if (charsetValue != null) {
                            throw duplicate("--charset");
                        }
                        if (inlineValue != null) {
                            charsetValue = inlineValue;
                        } else {
                            charsetValue = requireNext(args, i, name);
                            i++;
                        }
                    }
                    case "--help", "--version" -> throw new UsageException("Option " + name + " does not take a value");
                    default -> throw new UsageException("Unknown option: " + name);
                }
                continue;
            }
            if (!optionsEnded && arg.startsWith("-") && !arg.equals("-")) {
                if (arg.equals("-h")) {
                    return new Parsed(Action.HELP, null);
                }
                if (arg.equals("-o")) {
                    if (output != null) {
                        throw duplicate("--output");
                    }
                    if (i + 1 >= args.length) {
                        throw new UsageException("Missing value for option: -o");
                    }
                    output = args[++i];
                    continue;
                }
                throw new UsageException("Unknown option: " + arg);
            }
            if (input != null) {
                throw new UsageException("Unexpected argument: " + arg);
            }
            input = arg;
        }

        if (input == null || input.isEmpty()) {
            throw new UsageException("Missing input file");
        }
        if (output == null || output.isEmpty()) {
            throw new UsageException("Missing required option: --output");
        }
        if (input.equals("-")) {
            throw new UsageException("Input from standard input is not supported; specify a file path");
        }

        String lowerOutput = output.toLowerCase(Locale.ROOT);
        Format format;
        if (output.equals("-")) {
            format = Format.ASCII;
        } else if (lowerOutput.endsWith(".svg")) {
            format = Format.SVG;
        } else if (lowerOutput.endsWith(".png")) {
            format = Format.PNG;
        } else if (lowerOutput.endsWith(".txt")) {
            format = Format.ASCII;
        } else {
            throw new UsageException("Output file must end with .svg, .png, or .txt (or be - for ASCII output): "
                    + output);
        }

        AsciiCharset charset = null;
        if (charsetValue != null) {
            charset = switch (charsetValue.toLowerCase(Locale.ROOT)) {
                case "unicode" -> AsciiCharset.UNICODE;
                case "ascii" -> AsciiCharset.ASCII;
                default -> throw new UsageException(
                        "Invalid value for --charset: '" + charsetValue + "' (expected unicode or ascii)");
            };
        }
        if (format != Format.ASCII && charset != null) {
            throw new UsageException("Option --charset can only be used with ASCII text output (.txt or -)");
        }

        Theme theme = null;
        if (themeValue != null) {
            if (format == Format.ASCII) {
                throw new UsageException("Option --theme cannot be used with ASCII text output");
            }
            theme = switch (themeValue.toLowerCase(Locale.ROOT)) {
                case "default" -> Theme.DEFAULT;
                case "neutral" -> Theme.NEUTRAL;
                case "forest" -> Theme.FOREST;
                case "dark" -> Theme.DARK;
                case "redux" -> Theme.REDUX;
                case "redux-dark" -> Theme.REDUX_DARK;
                case "base" -> Theme.BASE;
                default -> throw new UsageException(
                        "Invalid value for --theme: '" + themeValue
                                + "' (expected default, neutral, forest, dark, redux, redux-dark, or base)");
            };
        }

        Look look = null;
        if (lookValue != null) {
            if (format == Format.ASCII) {
                throw new UsageException("Option --look cannot be used with ASCII text output");
            }
            look = Look.fromName(lookValue);
            if (look == null) {
                throw new UsageException(
                        "Invalid value for --look: '" + lookValue + "' (expected classic or handDrawn)");
            }
        }

        if (format == Format.ASCII) {
            if (fontFamily != null) {
                throw new UsageException("Option --font-family cannot be used with ASCII text output");
            }
            if (fontSizeValue != null) {
                throw new UsageException("Option --font-size cannot be used with ASCII text output");
            }
            if (background != null) {
                throw new UsageException("Option --background cannot be used with ASCII text output");
            }
            if (!iconPacks.isEmpty()) {
                throw new UsageException("Option --icon-pack cannot be used with ASCII text output");
            }
        }

        Double fontSize = null;
        if (fontSizeValue != null) {
            double value = parseNumber("--font-size", fontSizeValue);
            if (!Double.isFinite(value) || value < 6.0 || value > 72.0) {
                throw new UsageException("Invalid value for --font-size: must be a number between 6 and 72");
            }
            fontSize = value;
        }

        double scale = 1.0;
        if (scaleValue != null) {
            if (format != Format.PNG) {
                throw new UsageException("Option --scale can only be used with PNG output");
            }
            scale = parseNumber("--scale", scaleValue);
            if (!Double.isFinite(scale) || scale < 0.25 || scale > 4.0) {
                throw new UsageException("Invalid value for --scale: must be a number between 0.25 and 4.0");
            }
        }

        return new Parsed(Action.RENDER,
                new Options(input, output, format, theme, look, fontFamily, fontSize, background, scale, iconPacks,
                        charset == null ? AsciiCharset.UNICODE : charset));
    }

    private static String requireNext(String[] args, int index, String name) throws UsageException {
        if (index + 1 >= args.length) {
            throw new UsageException("Missing value for option: " + name);
        }
        return args[index + 1];
    }

    private static UsageException duplicate(String name) {
        return new UsageException("Option " + name + " may only be specified once");
    }

    private static double parseNumber(String option, String value) throws UsageException {
        if (!DECIMAL.matcher(value).matches()) {
            throw new UsageException("Invalid value for " + option + ": '" + value + "' is not a number");
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new UsageException("Invalid value for " + option + ": '" + value + "' is not a number");
        }
    }
}
