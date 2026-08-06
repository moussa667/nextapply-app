package com.nextapply.applications.entity;

import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.shared.persistence.StringListJsonConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "application_skill_analyses")
public class ApplicationSkillAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false, unique = true)
    private Application application;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cv_id")
    private CandidateCv cv;

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "required_skills", columnDefinition = "TEXT")
    private List<String> requiredSkills = new ArrayList<>();

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "preferred_skills", columnDefinition = "TEXT")
    private List<String> preferredSkills = new ArrayList<>();

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "matched_skills", columnDefinition = "TEXT")
    private List<String> matchedSkills = new ArrayList<>();

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "preferred_matched_skills", columnDefinition = "TEXT")
    private List<String> preferredMatchedSkills = new ArrayList<>();

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "missing_skills", columnDefinition = "TEXT")
    private List<String> missingSkills = new ArrayList<>();

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "selected_skills", columnDefinition = "TEXT")
    private List<String> selectedSkills = new ArrayList<>();

    @Column(name = "analysis_provider", nullable = false, length = 50)
    private String analysisProvider;

    @Column(name = "analysis_version", nullable = false, length = 50)
    private String analysisVersion;

    @Column(name = "experience_requirement", length = 150)
    private String experienceRequirement;

    @Column(name = "contract_type", length = 100)
    private String contractType;

    @Column(name = "detected_location", length = 150)
    private String detectedLocation;

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "primary_responsibilities", columnDefinition = "TEXT")
    private List<String> primaryResponsibilities = new ArrayList<>();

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
