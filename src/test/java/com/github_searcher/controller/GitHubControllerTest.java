package com.github_searcher.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github_searcher.dto.GitRepositoryResponse;
import com.github_searcher.dto.SearchRequest;
import com.github_searcher.dto.SearchResponse;
import com.github_searcher.service.GitHubService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GitHubControllerTest {

    private MockMvc mockMvc;

    @Mock
    private GitHubService gitHubService;

    @InjectMocks
    private GitHubController controller;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void testSearchRepositories_Success() throws Exception {
        // Given
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.setQuery("spring boot");
        searchRequest.setLanguage("Java");
        searchRequest.setSort("stars");

        List<GitRepositoryResponse> savedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "spring-boot-starter", "Java", 5000, 1000),
                createGitRepositoryResponse(2L, "spring-boot-demo", "Java", 3000, 500)
        );

        SearchResponse expectedResponse = new SearchResponse(
                "Search completed successfully",
                savedRepositories
        );

        when(gitHubService.searchAndSaveRepositories(any(SearchRequest.class))).thenReturn(expectedResponse);

        // When & Then
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(searchRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Search completed successfully"))
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(2))
                .andExpect(jsonPath("$.repositories[0].name").value("spring-boot-starter"))
                .andExpect(jsonPath("$.repositories[1].name").value("spring-boot-demo"));
    }

    @Test
    void testSearchRepositories_EmptyBody() throws Exception {
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testSearchRepositories_InvalidJson() throws Exception {
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("invalid json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testGetStoredRepositories_Success() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "spring-boot", "Java", 15000, 3000),
                createGitRepositoryResponse(2L, "react", "JavaScript", 12000, 2500)
        );

        when(gitHubService.getStoredRepositories(null, null, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(2))
                .andExpect(jsonPath("$.repositories[0].name").value("spring-boot"))
                .andExpect(jsonPath("$.repositories[0].language").value("Java"))
                .andExpect(jsonPath("$.repositories[0].stars").value(15000))
                .andExpect(jsonPath("$.repositories[1].name").value("react"))
                .andExpect(jsonPath("$.repositories[1].language").value("JavaScript"))
                .andExpect(jsonPath("$.repositories[1].stars").value(12000));
    }

    @Test
    void testGetStoredRepositories_WithLanguageFilter() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "spring-boot", "Java", 15000, 3000)
        );

        when(gitHubService.getStoredRepositories("Java", null, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("language", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1))
                .andExpect(jsonPath("$.repositories[0].language").value("Java"));
    }

    @Test
    void testGetStoredRepositories_WithMinStarsFilter() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "popular-repo", "Python", 20000, 5000)
        );

        when(gitHubService.getStoredRepositories(null, 10000, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("minStars", "10000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1))
                .andExpect(jsonPath("$.repositories[0].stars").value(20000));
    }

    @ParameterizedTest
    @ValueSource(strings = {"stars", "forks", "updated"})
    void testGetStoredRepositories_WithDifferentSortOptions(String sortOption) throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "repo1", "Java", 1000, 200)
        );

        when(gitHubService.getStoredRepositories(null, null, sortOption))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("sort", sortOption))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1));
    }

    @Test
    void testGetStoredRepositories_WithAllParameters() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "filtered-repo", "TypeScript", 5000, 1000)
        );

        when(gitHubService.getStoredRepositories("TypeScript", 1000, "forks"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("language", "TypeScript")
                        .param("minStars", "1000")
                        .param("sort", "forks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1))
                .andExpect(jsonPath("$.repositories[0].language").value("TypeScript"))
                .andExpect(jsonPath("$.repositories[0].stars").value(5000))
                .andExpect(jsonPath("$.repositories[0].forks").value(1000));
    }


    @Test
    void testSearchRepositories_WithValidationErrors() throws Exception {
        // Given - SearchRequest with invalid data (assuming validation annotations exist)
        String invalidSearchRequest = """
                {
                    "query": "",
                    "language": "",
                    "sort": "invalid_sort"
                }""";

        // When & Then
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidSearchRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testSearchRepositories_GitHubServiceReturnsNull() throws Exception {
        // Given
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.setQuery("test");

        when(gitHubService.searchAndSaveRepositories(any(SearchRequest.class)))
                .thenReturn(null);

        // When & Then
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(searchRequest)))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void testGetStoredRepositories_ServiceReturnsNull() throws Exception {
        // Given
        when(gitHubService.getStoredRepositories(null, null, "stars"))
                .thenReturn(null);

        // When & Then
        mockMvc.perform(get("/api/github/repositories"))
                .andExpect(status().isOk())
                .andExpect(content().string("{\"repositories\":null}"));
    }

    @Test
    void testGetStoredRepositories_InvalidMinStarsParameter() throws Exception {
        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("minStars", "invalid_number"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testGetStoredRepositories_DefaultSortParameter() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "default-sort-repo", "Java", 1000, 100)
        );

        when(gitHubService.getStoredRepositories(null, null, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then - Not providing sort parameter should default to "stars"
        mockMvc.perform(get("/api/github/repositories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1));
    }

    @Test
    void testSearchRepositories_SuccessWithMinimalRequest() throws Exception {
        // Given
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.setQuery("java");

        SearchResponse expectedResponse = new SearchResponse(
                "Search completed",
                Arrays.asList(createGitRepositoryResponse(1L, "java-repo", "Java", 1000, 200))
        );

        when(gitHubService.searchAndSaveRepositories(any(SearchRequest.class))).thenReturn(expectedResponse);

        // When & Then
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(searchRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Search completed"))
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1))
                .andExpect(jsonPath("$.repositories[0].name").value("java-repo"));
    }

    @Test
    void testSearchRepositories_SuccessWithCompleteRequest() throws Exception {
        // Given
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.setQuery("machine learning");
        searchRequest.setLanguage("Python");
        searchRequest.setSort("updated");

        SearchResponse expectedResponse = new SearchResponse(
                "Search and save operation completed",
                Arrays.asList(
                        createGitRepositoryResponse(1L, "ml-library", "Python", 8000, 2000),
                        createGitRepositoryResponse(2L, "neural-network", "Python", 6000, 1500)
                )
        );

        when(gitHubService.searchAndSaveRepositories(any(SearchRequest.class))).thenReturn(expectedResponse);

        // When & Then
        mockMvc.perform(post("/api/github/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(searchRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Search and save operation completed"))
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(2))
                .andExpect(jsonPath("$.repositories[0].name").value("ml-library"))
                .andExpect(jsonPath("$.repositories[1].name").value("neural-network"));
    }

    @Test
    void testGetStoredRepositories_SuccessWithLargeDataset() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "kubernetes", "Go", 50000, 15000),
                createGitRepositoryResponse(2L, "docker", "Go", 45000, 12000),
                createGitRepositoryResponse(3L, "prometheus", "Go", 30000, 8000)
        );

        when(gitHubService.getStoredRepositories("Go", 25000, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("language", "Go")
                        .param("minStars", "25000")
                        .param("sort", "stars"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(3))
                .andExpect(jsonPath("$.repositories[0].name").value("kubernetes"))
                .andExpect(jsonPath("$.repositories[0].language").value("Go"))
                .andExpect(jsonPath("$.repositories[0].stars").value(50000))
                .andExpect(jsonPath("$.repositories[1].name").value("docker"))
                .andExpect(jsonPath("$.repositories[2].name").value("prometheus"));
    }

    @Test
    void testGetStoredRepositories_WithZeroMinStars() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "new-repo", "JavaScript", 0, 0)
        );

        when(gitHubService.getStoredRepositories(null, 0, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("minStars", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1))
                .andExpect(jsonPath("$.repositories[0].stars").value(0));
    }


    @ParameterizedTest
    @ValueSource(strings = {"JavaScript", "Python", "Java", "Go", "TypeScript", "C++", "C#", "Ruby"})
    void testGetStoredRepositories_WithDifferentLanguages(String language) throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "test-repo", language, 1000, 200)
        );

        when(gitHubService.getStoredRepositories(eq(language), eq(null), eq("stars")))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("language", language))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1))
                .andExpect(jsonPath("$.repositories[0].language").value(language));
    }

    @Test
    void testSearchRepositories_MissingContentType() throws Exception {
        // Given
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.setQuery("test");

        // When & Then
        mockMvc.perform(post("/api/github/search")
                        .content(mapper.writeValueAsString(searchRequest)))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void testGetStoredRepositories_CaseInsensitiveLanguage() throws Exception {
        // Given
        List<GitRepositoryResponse> expectedRepositories = Arrays.asList(
                createGitRepositoryResponse(1L, "java-repo", "Java", 1000, 200)
        );

        when(gitHubService.getStoredRepositories("java", null, "stars"))
                .thenReturn(expectedRepositories);

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("language", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(1));
    }


    @Test
    void testGetStoredRepositories_HighMinStarsValue() throws Exception {
        // Given
        when(gitHubService.getStoredRepositories(null, 1000000, "stars"))
                .thenReturn(Collections.emptyList());

        // When & Then
        mockMvc.perform(get("/api/github/repositories")
                        .param("minStars", "1000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repositories").isArray())
                .andExpect(jsonPath("$.repositories.length()").value(0));
    }

    /**
     * Helper method to create GitRepositoryResponse objects for testing
     */
    private GitRepositoryResponse createGitRepositoryResponse(Long id, String name, String language, int stars, int forks) {
        GitRepositoryResponse response = new GitRepositoryResponse();
        response.setId(id);
        response.setName(name);
        response.setLanguage(language);
        response.setStars(stars);
        response.setForks(forks);
        response.setDescription("Test repository description");
        response.setOwner("test-owner");
        return response;
    }
}