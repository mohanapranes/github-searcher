package com.github_searcher.controller;

import com.github_searcher.dto.GitRepositoryListResponse;
import com.github_searcher.dto.GitRepositoryResponse;
import com.github_searcher.dto.SearchRequest;
import com.github_searcher.dto.SearchResponse;
import com.github_searcher.service.GitHubService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/github")
@Tag(name = "GitHub Repository API", description = "APIs for searching and retrieving GitHub repositories")
public class GitHubController {

    private static final Logger logger = LoggerFactory.getLogger(GitHubController.class);
    private final GitHubService gitHubService;

    public GitHubController(GitHubService gitHubService) {
        this.gitHubService = gitHubService;
    }

    @Operation(
            summary = "Search GitHub repositories",
            description = "Searches GitHub repositories based on criteria and stores results in database"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully searched and stored repositories",
                    content = @Content(schema = @Schema(implementation = SearchResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request parameters",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "GitHub API rate limit exceeded",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content
            )
    })
    @PostMapping("/search")
    public ResponseEntity<SearchResponse> searchRepositories(
            @Parameter(
                    description = "Search request with query, language filter, and sort option",
                    required = true
            )
            @Valid @RequestBody SearchRequest searchRequest) {

        logger.info("Received search request: {}", searchRequest);
        SearchResponse response = gitHubService.searchAndSaveRepositories(searchRequest);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Retrieve stored repositories",
            description = "Retrieves repositories from database with optional filtering and sorting"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully retrieved repositories",
                    content = @Content(schema = @Schema(implementation = GitRepositoryResponse[].class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content
            )
    })

    @GetMapping("/repositories")
    public ResponseEntity<GitRepositoryListResponse> getStoredRepositories(
            @Parameter(
                    description = "Filter by programming language",
                    example = "Java"
            )
            @RequestParam(required = false) String language,

            @Parameter(
                    description = "Minimum number of stars",
                    example = "100"
            )
            @RequestParam(required = false) Integer minStars,

            @Parameter(
                    description = "Sort criteria",
                    example = "stars",
                    schema = @Schema(
                            allowableValues = {"stars", "forks", "updated"},
                            defaultValue = "stars"
                    )
            )
            @RequestParam(required = false, defaultValue = "stars") String sort) {

        logger.info("Received get repositories request - language: {}, minStars: {}, sort: {}",
                language, minStars, sort);

        List<GitRepositoryResponse> repositoriesList = gitHubService.getStoredRepositories(language, minStars, sort);
        GitRepositoryListResponse repositories = new GitRepositoryListResponse(repositoriesList);
        return ResponseEntity.ok(repositories);
    }
}