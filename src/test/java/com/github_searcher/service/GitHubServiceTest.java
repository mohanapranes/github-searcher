package com.github_searcher.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github_searcher.dto.GitRepositoryResponse;
import com.github_searcher.dto.SearchRequest;
import com.github_searcher.dto.SearchResponse;
import com.github_searcher.entity.GitRepository;
import com.github_searcher.repository.GitRepositoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GitHubServiceTest {

    @Mock
    private GitRepositoryRepository repositoryRepository;

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private GitHubService gitHubService;

    private SearchRequest searchRequest;
    private GitRepository gitRepository;
    private GitRepositoryResponse gitRepositoryResponse;

    @BeforeEach
    void setUp() {
        searchRequest = new SearchRequest();
        searchRequest.setQuery("spring boot");
        searchRequest.setLanguage("Java");
        searchRequest.setSort("stars");

        LocalDateTime now = LocalDateTime.now();
        gitRepository = new GitRepository(123456L, "spring-boot-example",
                "An example repository", "user123", "Java", 450, 120, now);

        gitRepositoryResponse = new GitRepositoryResponse(123456L, "spring-boot-example",
                "An example repository", "user123", "Java", 450, 120, now);
    }

    @Test
    void testBuildQuery_WithLanguage() {
        String result = gitHubService.buildQuery(searchRequest);
        assertEquals("spring boot+language:Java", result);
    }

    @Test
    void testBuildQuery_WithoutLanguage() {
        searchRequest.setLanguage(null);
        String result = gitHubService.buildQuery(searchRequest);
        assertEquals("spring boot", result);
    }

    @Test
    void testBuildQuery_WithEmptyLanguage() {
        searchRequest.setLanguage("");
        String result = gitHubService.buildQuery(searchRequest);
        assertEquals("spring boot", result);
    }

    @Test
    void testBuildGitHubUrl_WithSort() {
        String result = gitHubService.buildGitHubUrl("spring boot", "stars");
        assertEquals("https://api.github.com/search/repositories?q=spring boot&sort=stars", result);
    }

    @Test
    void testBuildGitHubUrl_WithoutSort() {
        String result = gitHubService.buildGitHubUrl("spring boot", null);
        assertEquals("https://api.github.com/search/repositories?q=spring boot", result);
    }

    @Test
    void testBuildGitHubUrl_WithEmptySort() {
        String result = gitHubService.buildGitHubUrl("spring boot", "");
        assertEquals("https://api.github.com/search/repositories?q=spring boot", result);
    }

    @Test
    void testBuildSort_Stars() {
        Sort result = gitHubService.buildSort("stars");
        assertEquals(Sort.by(Sort.Direction.DESC, "starsCount"), result);
    }

    @Test
    void testBuildSort_Forks() {
        Sort result = gitHubService.buildSort("forks");
        assertEquals(Sort.by(Sort.Direction.DESC, "forksCount"), result);
    }

    @Test
    void testBuildSort_Updated() {
        Sort result = gitHubService.buildSort("updated");
        assertEquals(Sort.by(Sort.Direction.DESC, "lastUpdated"), result);
    }

    @Test
    void testBuildSort_Default() {
        Sort result = gitHubService.buildSort("invalid");
        assertEquals(Sort.by(Sort.Direction.DESC, "starsCount"), result);
    }

    @Test
    void testBuildSort_Null() {
        Sort result = gitHubService.buildSort(null);
        assertEquals(Sort.by(Sort.Direction.DESC, "starsCount"), result);
    }

    @Test
    void testBuildSpecification_WithLanguageAndMinStars() {
        Specification<GitRepository> spec = gitHubService.buildSpecification("Java", 100);
        assertNotNull(spec);
    }

    @Test
    void testBuildSpecification_WithLanguageOnly() {
        Specification<GitRepository> spec = gitHubService.buildSpecification("Java", null);
        assertNotNull(spec);
    }

    @Test
    void testBuildSpecification_WithMinStarsOnly() {
        Specification<GitRepository> spec = gitHubService.buildSpecification(null, 100);
        assertNotNull(spec);
    }

    @Test
    void testBuildSpecification_WithoutFilters() {
        Specification<GitRepository> spec = gitHubService.buildSpecification(null, null);
        assertNotNull(spec);
    }

    @Test
    void testBuildSpecification_WithEmptyLanguage() {
        Specification<GitRepository> spec = gitHubService.buildSpecification("", 100);
        assertNotNull(spec);
    }

    @Test
    void testSaveOrUpdateRepository_NewRepository() {
        when(repositoryRepository.findByGithubId(123456L)).thenReturn(Optional.empty());
        when(repositoryRepository.save(any(GitRepository.class))).thenReturn(gitRepository);

        GitRepository result = gitHubService.saveOrUpdateRepository(gitRepository);

        assertNotNull(result);
        assertEquals(gitRepository, result);

        // Verify that findByGithubId was called to check if repository exists
        verify(repositoryRepository).findByGithubId(123456L);

        // Verify that save was called with the new repository
        verify(repositoryRepository).save(gitRepository);
    }

    @Test
    void testSaveOrUpdateRepository_ExistingRepository() {
        GitRepository existingRepo = new GitRepository();
        existingRepo.setId(1L);

        when(repositoryRepository.findByGithubId(123456L)).thenReturn(Optional.of(existingRepo));
        when(repositoryRepository.save(any(GitRepository.class))).thenReturn(existingRepo);

        GitRepository result = gitHubService.saveOrUpdateRepository(gitRepository);

        assertNotNull(result);
        verify(repositoryRepository).save(existingRepo);
        assertEquals(gitRepository.getName(), existingRepo.getName());
        assertEquals(gitRepository.getDescription(), existingRepo.getDescription());
    }

    @Test
    void testMapToResponse() {
        GitRepositoryResponse result = gitHubService.mapToResponse(gitRepository);

        assertNotNull(result);
        assertEquals(gitRepository.getGithubId(), result.getId());
        assertEquals(gitRepository.getName(), result.getName());
        assertEquals(gitRepository.getDescription(), result.getDescription());
        assertEquals(gitRepository.getOwnerName(), result.getOwner());
        assertEquals(gitRepository.getLanguage(), result.getLanguage());
        assertEquals(gitRepository.getStarsCount(), result.getStars());
        assertEquals(gitRepository.getForksCount(), result.getForks());
        assertEquals(gitRepository.getLastUpdated(), result.getLastUpdated());
    }

    @Test
    void testSearchAndSaveRepositories_EmptyResults() throws Exception {
        String mockResponse = "{\"items\": []}";
        ResponseEntity<String> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(String.class)))
                .thenReturn(responseEntity);

        JsonNode mockJsonNode = mock(JsonNode.class);
        JsonNode itemsNode = mock(JsonNode.class);

        when(objectMapper.readTree(mockResponse)).thenReturn(mockJsonNode);
        when(mockJsonNode.get("items")).thenReturn(itemsNode);
        when(itemsNode.isArray()).thenReturn(true);
        when(itemsNode.iterator()).thenReturn(List.<JsonNode>of().iterator());

        SearchResponse result = gitHubService.searchAndSaveRepositories(searchRequest);

        assertNotNull(result);
        assertEquals("Repositories fetched and saved successfully", result.getMessage());
        assertTrue(result.getRepositories().isEmpty());
    }

    @Test
    void testSearchAndSaveRepositories_InternalServerError() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(String.class)))
                .thenThrow(new RuntimeException("Internal error"));

        ResponseStatusException thrown = assertThrows(ResponseStatusException.class,
                () -> gitHubService.searchAndSaveRepositories(searchRequest));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, thrown.getStatusCode());
        assertTrue(thrown.getReason().contains("Error fetching repositories from GitHub"));
    }

    @Test
    void testGetStoredRepositories_WithFilters() {
        when(repositoryRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(gitRepository));

        List<GitRepositoryResponse> result = gitHubService.getStoredRepositories("Java", 100, "stars");

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertEquals(1, result.size());
    }

    @Test
    void testGetStoredRepositories_WithoutFilters() {
        when(repositoryRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(gitRepository));

        List<GitRepositoryResponse> result = gitHubService.getStoredRepositories(null, null, null);

        assertNotNull(result);
        assertFalse(result.isEmpty());
    }

    @Test
    void testGetStoredRepositories_EmptyResults() {
        when(repositoryRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        List<GitRepositoryResponse> result = gitHubService.getStoredRepositories("Java", 100, "stars");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testGetStoredRepositories_Exception() {
        when(repositoryRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenThrow(new RuntimeException("Database error"));

        ResponseStatusException thrown = assertThrows(ResponseStatusException.class,
                () -> gitHubService.getStoredRepositories("Java", 100, "stars"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, thrown.getStatusCode());
        assertTrue(thrown.getReason().contains("Error retrieving stored repositories"));
    }

}