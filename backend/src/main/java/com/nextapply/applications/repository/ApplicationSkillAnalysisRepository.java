package com.nextapply.applications.repository;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationSkillAnalysis;
import com.nextapply.users.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationSkillAnalysisRepository extends JpaRepository<ApplicationSkillAnalysis, UUID> {

    Optional<ApplicationSkillAnalysis> findByApplication(Application application);

    Optional<ApplicationSkillAnalysis> findByApplication_IdAndApplication_User(UUID applicationId, User user);

    void deleteByApplication(Application application);

    void deleteAllByApplication_User(User user);

    void deleteAllByCv_User(User user);

    void deleteAllByCv(com.nextapply.profile.entity.CandidateCv cv);
}
