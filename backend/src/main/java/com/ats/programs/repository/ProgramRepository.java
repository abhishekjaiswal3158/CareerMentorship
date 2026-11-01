package com.ats.programs.repository;

import com.ats.programs.entity.Program;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProgramRepository extends JpaRepository<Program, Long> {

    List<Program> findByPublishedTrue();

    List<Program> findByPublishedTrueAndCategory(String category);

    Optional<Program> findByIdAndPublishedTrue(Long id);
}
