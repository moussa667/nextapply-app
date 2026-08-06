package com.nextapply.profile.entity;

import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "cv_skills")
public class CvSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cv_id", nullable = false)
    private CandidateCv cv;

    @Column(name = "canonical_name", nullable = false, length = 100)
    private String canonicalName;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "raw_name", length = 150)
    private String rawName;

    @Column(name = "evidence_excerpt", length = 500)
    private String evidenceExcerpt;

    @Column(name = "confidence")
    private Double confidence;

    @Enumerated(EnumType.STRING)
    @Column(name = "skill_category", length = 30)
    private CvSkillCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_section", length = 30)
    private CvSkillSourceSection sourceSection;

    @Column(name = "source_section_label", length = 120)
    private String sourceSectionLabel;

    @Column(name = "extraction_provider", length = 80)
    private String extractionProvider;

    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "manually_added", nullable = false)
    private boolean manuallyAdded;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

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
}
