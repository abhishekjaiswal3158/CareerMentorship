package com.ats.enrollment;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    @EntityGraph(attributePaths = "program")
    List<Enrollment> findByUserIdOrderByIdDesc(Long userId);

    @EntityGraph(attributePaths = {"program", "user", "mentor"})
    List<Enrollment> findByMentorIdOrderByIdDesc(Long mentorId);

    @EntityGraph(attributePaths = {"program", "user", "mentor"})
    List<Enrollment> findTop200ByOrderByIdDesc();

    Optional<Enrollment> findByUserIdAndProgramId(Long userId, Long programId);

    boolean existsByProgramId(Long programId);
}
