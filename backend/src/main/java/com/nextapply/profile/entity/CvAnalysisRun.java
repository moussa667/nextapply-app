package com.nextapply.profile.entity;

import com.nextapply.users.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "cv_analysis_runs")
public class CvAnalysisRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cv_id", nullable = false)
    private CandidateCv cv;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "analysis_provider", length = 80)
    private String analysisProvider;

    @Column(name = "analysis_version", length = 50)
    private String analysisVersion;

    @Column(name = "successful", nullable = false)
    private boolean successful;

    @Column(name = "reanalysis", nullable = false)
    private boolean reanalysis;

    @Column(name = "proposed_skill_count", nullable = false)
    private int proposedSkillCount;

    @Column(name = "confirmed_skill_count", nullable = false)
    private int confirmedSkillCount;

    @Column(name = "rejected_skill_count", nullable = false)
    private int rejectedSkillCount;

    @Column(name = "manual_skill_count", nullable = false)
    private int manualSkillCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void adjustConfirmedSkillCount(int delta) {
        confirmedSkillCount = Math.max(0, confirmedSkillCount + delta);
    }

    public void incrementRejectedSkillCount() {
        rejectedSkillCount += 1;
    }

    public void incrementManualSkillCount() {
        manualSkillCount += 1;
    }
}
