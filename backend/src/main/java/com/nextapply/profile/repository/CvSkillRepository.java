package com.nextapply.profile.repository;

import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.entity.CvSkill;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CvSkillRepository extends JpaRepository<CvSkill, UUID> {

    List<CvSkill> findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(CandidateCv cv);

    Optional<CvSkill> findByIdAndCv_IdAndCv_User(UUID id, UUID cvId, User user);

    void deleteAllByCv(CandidateCv cv);

    void deleteAllByCv_User(User user);
}
