package com.github_searcher.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "git_repositories",
        uniqueConstraints = @UniqueConstraint(columnNames = "github_id"))
public class GitRepository {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "github_id", nullable = false, unique = true)
    @NotNull
    private Long githubId;

    @Column(nullable = false)
    @NotNull
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(name = "owner_name", nullable = false)
    @NotNull
    private String ownerName;

    private String language;

    @Column(name = "stars_count", nullable = false)
    @NotNull
    private Integer starsCount;

    @Column(name = "forks_count", nullable = false)
    @NotNull
    private Integer forksCount;

    @Column(name = "last_updated", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    @NotNull
    private LocalDateTime lastUpdated;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public GitRepository(Long githubId, String name, String description, String ownerName,
                      String language, Integer starsCount, Integer forksCount, LocalDateTime lastUpdated) {
        this.githubId = githubId;
        this.name = name;
        this.description = description;
        this.ownerName = ownerName;
        this.language = language;
        this.starsCount = starsCount;
        this.forksCount = forksCount;
        this.lastUpdated = lastUpdated;
    }
}