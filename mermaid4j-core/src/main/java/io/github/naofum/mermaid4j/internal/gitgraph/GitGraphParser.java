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
package io.github.naofum.mermaid4j.internal.gitgraph;

import io.github.naofum.mermaid4j.MermaidRenderException;
import io.github.naofum.mermaid4j.internal.common.InternalParseException;
import io.github.naofum.mermaid4j.internal.common.Limits;
import io.github.naofum.mermaid4j.internal.config.RenderContext;
import io.github.naofum.mermaid4j.internal.preprocess.PreprocessedSource;
import io.github.naofum.mermaid4j.internal.preprocess.SourceLine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * gitGraph のパーサー。
 */
public final class GitGraphParser {

    private GitGraphParser() {
    }

    private static final class BranchBuilder {
        final String name;
        final int index;
        int head;
        final int line;
        final int column;

        BranchBuilder(String name, int index, int head, int line, int column) {
            this.name = name;
            this.index = index;
            this.head = head;
            this.line = line;
            this.column = column;
        }
    }

    private record NameRest(String name, String rest) {
    }

    /**
     * 入力を解析する。
     */
    public static GitGraphModel parse(PreprocessedSource source, RenderContext ctx) {
        List<SourceLine> lines = source.lines();
        int headerIdx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).text().trim().isEmpty()) {
                headerIdx = i;
                break;
            }
        }
        if (headerIdx < 0) {
            throw new InternalParseException(1, 1, "GitGraph has no commits");
        }
        SourceLine header = lines.get(headerIdx);
        String ht = header.text().trim();
        String[] toks = ht.isEmpty() ? new String[0] : ht.split("\\s+");
        if (toks.length == 0) {
            throw new InternalParseException(header.number(), 1, "Expected 'gitGraph'");
        }
        String firstToken = toks[0].endsWith(":") ? toks[0].substring(0, toks[0].length() - 1) : toks[0];
        if (!firstToken.equalsIgnoreCase("gitGraph")) {
            throw new InternalParseException(header.number(), 1, "Expected 'gitGraph'");
        }
        if (toks.length > 2) {
            throw new InternalParseException(header.number(), 1,
                    "Unexpected token after gitGraph: " + toks[2]);
        }
        GitGraphOrientation orientation = GitGraphOrientation.LR;
        if (toks.length == 2) {
            String o = toks[1].endsWith(":") ? toks[1].substring(0, toks[1].length() - 1) : toks[1];
            switch (o.toUpperCase(Locale.ROOT)) {
                case "LR" -> orientation = GitGraphOrientation.LR;
                case "TB" -> orientation = GitGraphOrientation.TB;
                case "BT" -> orientation = GitGraphOrientation.BT;
                default -> throw new InternalParseException(header.number(), 1,
                        "Unknown gitGraph orientation: " + toks[1]);
            }
        }

        List<BranchBuilder> branches = new ArrayList<>();
        Map<String, Integer> branchByName = new HashMap<>();
        BranchBuilder main = new BranchBuilder("main", 0, -1, header.number(), 1);
        branches.add(main);
        branchByName.put("main", 0);
        int current = 0;
        List<GitCommit> commits = new ArrayList<>();
        Map<String, Integer> commitById = new HashMap<>();
        Set<String> usedIds = new HashSet<>();

        for (int i = headerIdx + 1; i < lines.size(); i++) {
            ctx.checkDeadline();
            SourceLine line = lines.get(i);
            String raw = line.text();
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int col = firstColumn(raw);
            String keyword = firstWord(trimmed);
            String rest = trimmed.length() > keyword.length() ? trimmed.substring(keyword.length()).trim() : "";
            switch (keyword.toLowerCase(Locale.ROOT)) {
                case "commit" -> {
                    Map<String, String> attrs = parseAttributes(rest,
                            Set.of("id", "tag", "type"), line.number(), col);
                    String id = attrs.get("id");
                    if (id != null && id.isEmpty()) {
                        throw new InternalParseException(line.number(), col, "Commit id is empty");
                    }
                    String tag = attrs.get("tag");
                    if (tag != null && tag.isEmpty()) {
                        throw new InternalParseException(line.number(), col, "Commit tag is empty");
                    }
                    GitCommitType type = attrs.containsKey("type")
                            ? parseExplicitType(attrs.get("type"), line.number(), col)
                            : GitCommitType.NORMAL;
                    BranchBuilder cur = branches.get(current);
                    List<Integer> parents = cur.head >= 0 ? List.of(cur.head) : List.of();
                    addCommit(commits, commitById, usedIds, branches, current, parents, type, tag, -1, id,
                            line.number(), col, ctx);
                }
                case "branch" -> {
                    NameRest nr = parseNameAndRest(rest, line.number(), col);
                    if (nr.name().isEmpty()) {
                        throw new InternalParseException(line.number(), col, "branch requires a name");
                    }
                    String tail = nr.rest().trim();
                    if (!tail.isEmpty()) {
                        if (tail.equalsIgnoreCase("order") || tail.toLowerCase(Locale.ROOT).startsWith("order:")
                                || tail.toLowerCase(Locale.ROOT).startsWith("order ")) {
                            throw new InternalParseException(line.number(), col,
                                    "Unsupported syntax: branch order is not supported");
                        }
                        throw new InternalParseException(line.number(), col,
                                "Unexpected text after branch name: " + tail);
                    }
                    BranchBuilder cur = branches.get(current);
                    if (cur.head < 0) {
                        throw new InternalParseException(line.number(), col,
                                "Cannot create a branch before any commit on the current branch");
                    }
                    if (branchByName.containsKey(nr.name())) {
                        throw new InternalParseException(line.number(), col,
                                "Duplicate branch name: " + nr.name());
                    }
                    if (branches.size() >= Limits.MAX_GITGRAPH_BRANCHES) {
                        throw new MermaidRenderException("GitGraph exceeds maximum branch count of "
                                + Limits.MAX_GITGRAPH_BRANCHES);
                    }
                    BranchBuilder nb = new BranchBuilder(nr.name(), branches.size(), cur.head, line.number(), col);
                    branches.add(nb);
                    branchByName.put(nb.name, nb.index);
                    current = nb.index;
                }
                case "checkout", "switch" -> {
                    NameRest nr = parseNameAndRest(rest, line.number(), col);
                    if (nr.name().isEmpty()) {
                        throw new InternalParseException(line.number(), col,
                                keyword.toLowerCase(Locale.ROOT) + " requires a branch name");
                    }
                    if (!nr.rest().trim().isEmpty()) {
                        throw new InternalParseException(line.number(), col,
                                "Unexpected text after branch name: " + nr.rest().trim());
                    }
                    Integer idx = branchByName.get(nr.name());
                    if (idx == null) {
                        throw new InternalParseException(line.number(), col, "Unknown branch: " + nr.name());
                    }
                    current = idx;
                }
                case "merge" -> {
                    NameRest nr = parseNameAndRest(rest, line.number(), col);
                    if (nr.name().isEmpty()) {
                        throw new InternalParseException(line.number(), col, "merge requires a source branch");
                    }
                    Map<String, String> attrs = parseAttributes(nr.rest().trim(),
                            Set.of("id", "tag", "type"), line.number(), col);
                    String id = attrs.get("id");
                    if (id != null && id.isEmpty()) {
                        throw new InternalParseException(line.number(), col, "Commit id is empty");
                    }
                    String tag = attrs.get("tag");
                    if (tag != null && tag.isEmpty()) {
                        throw new InternalParseException(line.number(), col, "Commit tag is empty");
                    }
                    GitCommitType type = attrs.containsKey("type")
                            ? parseExplicitType(attrs.get("type"), line.number(), col)
                            : GitCommitType.MERGE;
                    Integer srcIdx = branchByName.get(nr.name());
                    if (srcIdx == null) {
                        throw new InternalParseException(line.number(), col, "Unknown branch: " + nr.name());
                    }
                    if (srcIdx == current) {
                        throw new InternalParseException(line.number(), col,
                                "Cannot merge branch into itself: " + nr.name());
                    }
                    BranchBuilder cur = branches.get(current);
                    BranchBuilder src = branches.get(srcIdx);
                    if (cur.head < 0 || src.head < 0) {
                        throw new InternalParseException(line.number(), col,
                                "Cannot merge branch without commits: " + nr.name());
                    }
                    if (cur.head == src.head) {
                        throw new InternalParseException(line.number(), col,
                                "Cannot merge branch with identical head: " + nr.name());
                    }
                    addCommit(commits, commitById, usedIds, branches, current, List.of(cur.head, src.head), type,
                            tag, -1, id, line.number(), col, ctx);
                }
                case "cherry-pick" -> {
                    Map<String, String> attrs = parseAttributes(rest, Set.of("id", "parent"),
                            line.number(), col);
                    String id = attrs.get("id");
                    if (id == null || id.isEmpty()) {
                        throw new InternalParseException(line.number(), col, "cherry-pick requires id");
                    }
                    Integer srcIdx = commitById.get(id);
                    if (srcIdx == null) {
                        throw new InternalParseException(line.number(), col, "Unknown commit id: " + id);
                    }
                    GitCommit src = commits.get(srcIdx);
                    BranchBuilder cur = branches.get(current);
                    if (src.branchIndex() == current) {
                        throw new InternalParseException(line.number(), col,
                                "Cannot cherry-pick a commit on the current branch: " + id);
                    }
                    if (cur.head < 0) {
                        throw new InternalParseException(line.number(), col,
                                "Cannot cherry-pick into a branch without commits");
                    }
                    String parentId = attrs.get("parent");
                    if (src.parents().size() == 2) {
                        if (parentId == null || parentId.isEmpty()) {
                            throw new InternalParseException(line.number(), col,
                                    "cherry-pick of a merge commit requires parent");
                        }
                        Integer parentIdx = commitById.get(parentId);
                        if (parentIdx == null) {
                            throw new InternalParseException(line.number(), col,
                                    "Unknown parent commit id: " + parentId);
                        }
                        if (!src.parents().contains(parentIdx)) {
                            throw new InternalParseException(line.number(), col,
                                    "parent is not a parent of the merge commit: " + parentId);
                        }
                    } else if (parentId != null) {
                        throw new InternalParseException(line.number(), col,
                                "parent is only valid when cherry-picking a merge commit");
                    }
                    addCommit(commits, commitById, usedIds, branches, current, List.of(cur.head),
                            GitCommitType.CHERRY_PICK, null, srcIdx, null, line.number(), col, ctx);
                }
                default -> throw new InternalParseException(line.number(), col,
                        "Invalid gitGraph statement: " + trimmed);
            }
        }
        if (commits.isEmpty()) {
            throw new InternalParseException(header.number(), 1, "GitGraph has no commits");
        }
        List<GitBranch> builtBranches = new ArrayList<>();
        for (BranchBuilder b : branches) {
            builtBranches.add(new GitBranch(b.name, b.index, b.line, b.column));
        }
        return new GitGraphModel(orientation, builtBranches, commits);
    }

    private static void addCommit(List<GitCommit> commits, Map<String, Integer> commitById, Set<String> usedIds,
                                  List<BranchBuilder> branches, int branchIndex, List<Integer> parents,
                                  GitCommitType type, String tag, int cherrySource, String explicitId, int line,
                                  int col, RenderContext ctx) {
        if (commits.size() >= Limits.MAX_GITGRAPH_COMMITS) {
            throw new MermaidRenderException("GitGraph exceeds maximum commit count of "
                    + Limits.MAX_GITGRAPH_COMMITS);
        }
        int index = commits.size();
        String id;
        if (explicitId != null) {
            if (usedIds.contains(explicitId)) {
                throw new InternalParseException(line, col, "Duplicate commit id: " + explicitId);
            }
            id = explicitId;
        } else {
            id = "C" + index;
            while (usedIds.contains(id)) {
                id = id + "_";
            }
        }
        usedIds.add(id);
        commitById.put(id, index);
        GitCommit commit = new GitCommit(index, id, branchIndex, parents, type, tag, cherrySource, line, col);
        commits.add(commit);
        branches.get(branchIndex).head = index;
    }

    private static GitCommitType parseExplicitType(String value, int line, int col) {
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "NORMAL" -> GitCommitType.NORMAL;
            case "REVERSE" -> GitCommitType.REVERSE;
            case "HIGHLIGHT" -> GitCommitType.HIGHLIGHT;
            default -> throw new InternalParseException(line, col, "Unknown commit type: " + value);
        };
    }

    private static NameRest parseNameAndRest(String s, int line, int col) {
        int p = skipWs(s, 0);
        if (p >= s.length()) {
            return new NameRest("", "");
        }
        if (s.charAt(p) == '"') {
            StringBuilder sb = new StringBuilder();
            p++;
            boolean closed = false;
            while (p < s.length()) {
                char c = s.charAt(p);
                if (c == '\\' && p + 1 < s.length()) {
                    char next = s.charAt(p + 1);
                    if (next == '"' || next == '\\') {
                        sb.append(next);
                        p += 2;
                        continue;
                    }
                }
                if (c == '"') {
                    p++;
                    closed = true;
                    break;
                }
                sb.append(c);
                p++;
            }
            if (!closed) {
                throw new InternalParseException(line, col, "Unterminated quoted branch name");
            }
            return new NameRest(sb.toString(), s.substring(p));
        }
        int start = p;
        while (p < s.length() && !Character.isWhitespace(s.charAt(p))) {
            p++;
        }
        return new NameRest(s.substring(start, p), s.substring(p));
    }

    private static Map<String, String> parseAttributes(String s, Set<String> allowed, int line, int col) {
        Map<String, String> out = new LinkedHashMap<>();
        int p = 0;
        while (true) {
            p = skipWs(s, p);
            if (p >= s.length()) {
                break;
            }
            int keyStart = p;
            while (p < s.length() && (Character.isLetterOrDigit(s.charAt(p)) || s.charAt(p) == '_'
                    || s.charAt(p) == '-')) {
                p++;
            }
            if (p == keyStart) {
                throw new InternalParseException(line, col, "Invalid attribute: " + s.substring(keyStart));
            }
            String key = s.substring(keyStart, p);
            if (!allowed.contains(key)) {
                throw new InternalParseException(line, col, "Unknown attribute: " + key);
            }
            p = skipWs(s, p);
            if (p >= s.length() || s.charAt(p) != ':') {
                throw new InternalParseException(line, col, "Expected ':' after attribute: " + key);
            }
            p++;
            p = skipWs(s, p);
            if (p >= s.length()) {
                throw new InternalParseException(line, col, "Missing value for attribute: " + key);
            }
            String value;
            if (s.charAt(p) == '"') {
                StringBuilder sb = new StringBuilder();
                p++;
                boolean closed = false;
                while (p < s.length()) {
                    char c = s.charAt(p);
                    if (c == '\\' && p + 1 < s.length()) {
                        char next = s.charAt(p + 1);
                        if (next == '"' || next == '\\') {
                            sb.append(next);
                            p += 2;
                            continue;
                        }
                    }
                    if (c == '"') {
                        p++;
                        closed = true;
                        break;
                    }
                    sb.append(c);
                    p++;
                }
                if (!closed) {
                    throw new InternalParseException(line, col,
                            "Unterminated quoted value for attribute: " + key);
                }
                value = sb.toString();
            } else {
                int start = p;
                while (p < s.length() && !Character.isWhitespace(s.charAt(p))) {
                    p++;
                }
                value = s.substring(start, p);
            }
            if (out.containsKey(key)) {
                throw new InternalParseException(line, col, "Duplicate attribute: " + key);
            }
            out.put(key, value);
        }
        return out;
    }

    private static int skipWs(String s, int from) {
        int i = from;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int firstColumn(String text) {
        int i = 0;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.codePointCount(0, Math.min(i, text.length())) + 1;
    }

    private static String firstWord(String text) {
        int i = 0;
        while (i < text.length() && !Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return text.substring(0, i);
    }
}
