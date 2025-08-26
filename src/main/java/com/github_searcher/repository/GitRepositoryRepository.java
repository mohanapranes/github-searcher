package com.github_searcher.repository;

import com.github_searcher.entity.GitRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GitRepositoryRepository extends JpaRepository<GitRepository, Long>,
        JpaSpecificationExecutor<GitRepository> {

    Optional<GitRepository> findByGithubId(Long githubId);

    boolean existsByGithubId(Long githubId);

    @Modifying
    @Query("UPDATE GitRepository r SET " +
            "r.name = :name, " +
            "r.description = :description, " +
            "r.ownerName = :ownerName, " +
            "r.language = :language, " +
            "r.starsCount = :starsCount, " +
            "r.forksCount = :forksCount, " +
            "r.lastUpdated = :lastUpdated " +
            "WHERE r.githubId = :githubId")
    void updateGitRepository(@Param("githubId") Long githubId,
                             @Param("name") String name,
                             @Param("description") String description,
                             @Param("ownerName") String ownerName,
                             @Param("language") String language,
                             @Param("starsCount") Integer starsCount,
                             @Param("forksCount") Integer forksCount,
                             @Param("lastUpdated") java.time.LocalDateTime lastUpdated);

    List<GitRepository> findByLanguageAndStarsCountGreaterThanEqualOrderByStarsCountDesc(
            String language, Integer minStars);

    List<GitRepository> findByLanguageAndStarsCountGreaterThanEqualOrderByForksCountDesc(
            String language, Integer minStars);

    List<GitRepository> findByLanguageAndStarsCountGreaterThanEqualOrderByLastUpdatedDesc(
            String language, Integer minStars);
}