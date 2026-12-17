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
 * GitGraph のコミット。
 *
 * @param index             作成順（0 始まり）
 * @param id                コミット ID
 * @param branchIndex       所属ブランチの宣言順
 * @param parents           親コミットのインデックス（0〜2 個）
 * @param type              図形種別
 * @param tag               タグ（なければ null）
 * @param cherrySourceIndex チェリーピック元コミットのインデックス（対象外は -1）
 * @param line              宣言行
 * @param column            宣言列
 */
public record GitCommit(int index, String id, int branchIndex, List<Integer> parents, GitCommitType type,
                        String tag, int cherrySourceIndex, int line, int column) {

    public GitCommit {
        parents = List.copyOf(parents);
    }
}
