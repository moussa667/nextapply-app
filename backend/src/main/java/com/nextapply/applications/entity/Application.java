package com.nextapply.applications.entity;

import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.shared.persistence.StringListJsonConverter;
import com.nextapply.users.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(name = "job_title", nullable = false, length = 150)
    private String jobTitle;

    @Column(name = "application_date", nullable = false)
    private LocalDate applicationDate;

    @Column(name = "application_time", nullable = false)
    private LocalTime applicationTime;

    @Column(name = "effective_application_date", nullable = false)
    private LocalDate effectiveApplicationDate;

    @Column(length = 100)
    private String channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "application_channel", length = 50)
    private ApplicationChannel applicationChannel;

    @Column(length = 150)
    private String location;

    @Column(name = "company_type", length = 100)
    private String companyType;

    @Column(name = "job_url", length = 2048)
    private String jobUrl;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "job_description", columnDefinition = "TEXT")
    private String jobDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "process_speed", length = 20)
    private ApplicationProcessSpeed processSpeed;

    @Column(name = "application_closing_date")
    private LocalDate applicationClosingDate;

    @Column(name = "employer_expected_response_date")
    private LocalDate employerExpectedResponseDate;

    @Column(name = "response_received_at")
    private Instant responseReceivedAt;

    @Column(name = "next_expected_contact_date")
    private LocalDate nextExpectedContactDate;

    @Column(name = "employer_response_delay_days")
    private Integer employerResponseDelayDays;

    @Column(name = "do_not_contact_before")
    private LocalDate doNotContactBefore;

    @Column(name = "employer_says_no_follow_up", nullable = false)
    private boolean employerSaysNoFollowUp;

    @Column(name = "rolling_recruitment", nullable = false)
    private boolean rollingRecruitment;

    @Column(name = "urgent_recruitment", nullable = false)
    private boolean urgentRecruitment;

    @Column(name = "explicit_contact_invitation", nullable = false)
    private boolean explicitContactInvitation;

    @Column(name = "explicit_instruction_notes", columnDefinition = "TEXT")
    private String explicitInstructionNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "selected_cv_id")
    private CandidateCv selectedCv;

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "required_skills", columnDefinition = "TEXT")
    private List<String> requiredSkills = new ArrayList<>();

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "relevant_skills", columnDefinition = "TEXT")
    private List<String> relevantSkills = new ArrayList<>();

    @Column(name = "fit_statement", columnDefinition = "TEXT")
    private String fitStatement;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_status", nullable = false, length = 50)
    private ApplicationStatus currentStatus;

    @Column(name = "do_not_follow_up", nullable = false)
    private boolean doNotFollowUp;

    @Column(name = "has_direct_contact", nullable = false)
    private boolean hasDirectContact;

    @Column(name = "recruiter_email_known", nullable = false)
    private boolean recruiterEmailKnown;

    @Column(name = "recruiter_linkedin_known", nullable = false)
    private boolean recruiterLinkedinKnown;

    @Column(nullable = false)
    private boolean archived;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "application")
    private List<ApplicationStatusHistory> statusHistory = new ArrayList<>();

    @OneToMany(mappedBy = "application")
    private List<ApplicationContact> contacts = new ArrayList<>();

    @OneToMany(mappedBy = "application")
    private List<ApplicationAction> actions = new ArrayList<>();

    @OneToOne(mappedBy = "application")
    private ApplicationSkillAnalysis skillAnalysis;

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
