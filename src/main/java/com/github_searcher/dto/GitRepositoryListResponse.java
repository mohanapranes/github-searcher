package com.github_searcher.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class GitRepositoryListResponse {
    private List<GitRepositoryResponse> repositories;
}
