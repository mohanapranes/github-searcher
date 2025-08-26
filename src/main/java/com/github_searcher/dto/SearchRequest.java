package com.github_searcher.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SearchRequest {

    @NotBlank(message = "Query parameter is required")
    private String query;

    private String language;

    @Pattern(regexp = "stars|forks|updated", message = "Sort must be one of: stars, forks, updated")
    private String sort;

}