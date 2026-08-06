package com.nextapply.profile.repository;

import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.enums.CvAnalysisStatus;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateCvRepository extends JpaRepository<CandidateCv, UUID> {

    List<CandidateCv> findAllByUserOrderByDefaultCvDescCreatedAtDesc(User user);

    Optional<CandidateCv> findByIdAndUser(UUID id, User user);

    Optional<CandidateCv> findFirstByUserAndDefaultCvTrue(User user);

    Optional<CandidateCv> findFirstByUserOrderByCreatedAtAsc(User user);

    long countByUser(User user);

    long countByAnalysisStatus(CvAnalysisStatus analysisStatus);

    void deleteAllByUser(User user);

    @Modifying
    @Query("update CandidateCv cv set cv.defaultCv = false where cv.user = :user and cv.id <> :cvId")
    void clearDefaultFlagForUserExcept(@Param("user") User user, @Param("cvId") UUID cvId);
}
