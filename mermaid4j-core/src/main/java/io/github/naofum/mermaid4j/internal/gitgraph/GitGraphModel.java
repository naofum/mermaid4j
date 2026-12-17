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

import java.util.List;

/**
 * GitGraph の確定モデル。
 */
public final class GitGraphModel {

    private final GitGraphOrientation orientation;
    private final List<GitBranch> branches;
    private final List<GitCommit> commits;

    GitGraphModel(GitGraphOrientation orientation, List<GitBranch> branches, List<GitCommit> commits) {
        this.orientation = orientation;
        this.branches = List.copyOf(branches);
        this.commits = List.copyOf(commits);
    }

    public GitGraphOrientation orientation() {
        return orientation;
    }

    public List<GitBranch> branches() {
        return branches;
    }

    public List<GitCommit> commits() {
        return commits;
    }
}
