package com.github_searcher.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github_searcher.dto.GitRepositoryResponse;
import com.github_searcher.dto.SearchRequest;
import com.github_searcher.dto.SearchResponse;
import com.github_searcher.entity.GitRepository;
import com.github_searcher.repository.GitRepositoryRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class GitHubService {

    private static final Logger logger = LoggerFactory.getLogger("GitHubService");
    private static final String GITHUB_API_URL = "https://api.github.com/search/repositories";
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ISO_DATE_TIME;

    private final GitRepositoryRepository repositoryRepository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${github.api.timeout:5000}")
    private int timeout;

    public GitHubService(GitRepositoryRepository repositoryRepository,
                         RestTemplate restTemplate,
                         ObjectMapper objectMapper) {
        this.repositoryRepository = repositoryRepository;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    public SearchResponse searchAndSaveRepositories(SearchRequest searchRequest) {
        try {
            String query = buildQuery(searchRequest);
            String url = buildGitHubUrl(query, searchRequest.getSort());

            logger.info("Fetching repositories from GitHub with query: {}", query);

            HttpHeaders headers = new HttpHeaders();
            headers.set("Accept", "application/vnd.github.v3+json");
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, entity, String.class);

            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode items = root.get("items");

                List<GitRepositoryResponse> savedRepositories = new ArrayList<>();

                if (items != null && items.isArray()) {
                    for (JsonNode item : items) {
                        GitRepository repository = parseRepository(item);
                        GitRepository savedRepo = saveOrUpdateRepository(repository);
                        savedRepositories.add(mapToResponse(savedRepo));
                    }
                }

                return new SearchResponse(
                        "Repositories fetched and saved successfully",
                        savedRepositories
                );
            } else {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "GitHub API returned unexpected status: " + response.getStatusCode()
                );
            }

        } catch (HttpClientErrorException.TooManyRequests e) {
            logger.warn("GitHub API rate limit exceeded");
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "GitHub API rate limit exceeded. Please try again later."
            );
        } catch (HttpClientErrorException.NotFound e) {
            logger.warn("GitHub API endpoint not found");
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "GitHub API endpoint not found"
            );
        } catch (Exception e) {
            logger.error("Error fetching repositories from GitHub", e);
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error fetching repositories from GitHub: " + e.getMessage()
            );
        }
    }

    public List<GitRepositoryResponse> getStoredRepositories(String language,
                                                             Integer minStars,
                                                             String sort) {
        try {
            Specification<GitRepository> spec = buildSpecification(language, minStars);
            Sort sortOrder = buildSort(sort);

            List<GitRepository> repositories = repositoryRepository.findAll(spec, sortOrder);

            return repositories.stream()
                    .map(this::mapToResponse)
                    .toList();

        } catch (Exception e) {
            logger.error("Error retrieving stored repositories", e);
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error retrieving stored repositories: " + e.getMessage()
            );
        }
    }

    public Specification<GitRepository> buildSpecification(String language,
                                                           Integer minStars) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (language != null && !language.isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("language"), language));
            }

            if (minStars != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.get("starsCount"), minStars));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public Sort buildSort(String sortBy) {
        if (sortBy == null) {
            return Sort.by(Sort.Direction.DESC, "starsCount");
        }

        return switch (sortBy.toLowerCase()) {
            case "forks" -> Sort.by(Sort.Direction.DESC, "forksCount");
            case "updated" -> Sort.by(Sort.Direction.DESC, "lastUpdated");
            default -> Sort.by(Sort.Direction.DESC, "starsCount");
        };
    }

    public String buildQuery(SearchRequest searchRequest) {
        StringBuilder queryBuilder = new StringBuilder(searchRequest.getQuery());

        if (searchRequest.getLanguage() != null && !searchRequest.getLanguage().isEmpty()) {
            queryBuilder.append("+language:").append(searchRequest.getLanguage());
        }

        return queryBuilder.toString();
    }

    String buildGitHubUrl(String query, String sort) {
        StringBuilder urlBuilder = new StringBuilder(GITHUB_API_URL)
                .append("?q=").append(query);

        if (sort != null && !sort.isEmpty()) {
            urlBuilder.append("&sort=").append(sort);
        }

        return urlBuilder.toString();
    }

    GitRepository parseRepository(JsonNode item) {
        Long githubId = item.get("id").asLong();
        String name = item.get("name").asText();
        String description = item.has("description") && !item.get("description").isNull()
                ? item.get("description").asText() : null;
        String ownerName = item.get("owner").get("login").asText();
        String language = item.has("language") && !item.get("language").isNull()
                ? item.get("language").asText() : null;
        Integer stars = item.get("stargazers_count").asInt();
        Integer forks = item.get("forks_count").asInt();
        LocalDateTime lastUpdated = LocalDateTime.parse(
                item.get("updated_at").asText(), DATE_FORMATTER);

        return new GitRepository(githubId, name, description, ownerName,
                language, stars, forks, lastUpdated);
    }

    GitRepository saveOrUpdateRepository(GitRepository repository) {
        Optional<GitRepository> existingRepo = repositoryRepository.findByGithubId(
                repository.getGithubId());

        if (existingRepo.isPresent()) {
            GitRepository existing = existingRepo.get();
            existing.setName(repository.getName());
            existing.setDescription(repository.getDescription());
            existing.setOwnerName(repository.getOwnerName());
            existing.setLanguage(repository.getLanguage());
            existing.setStarsCount(repository.getStarsCount());
            existing.setForksCount(repository.getForksCount());
            existing.setLastUpdated(repository.getLastUpdated());

            return repositoryRepository.save(existing);
        } else {
            return repositoryRepository.save(repository);
        }
    }

    GitRepositoryResponse mapToResponse(GitRepository repository) {
        return new GitRepositoryResponse(
                repository.getGithubId(),
                repository.getName(),
                repository.getDescription(),
                repository.getOwnerName(),
                repository.getLanguage(),
                repository.getStarsCount(),
                repository.getForksCount(),
                repository.getLastUpdated()
        );
    }
}