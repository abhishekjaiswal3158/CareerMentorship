package com.ats.resumes.repository;

import com.ats.resumes.entity.ResumeFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ResumeFileRepository extends JpaRepository<ResumeFile, Long> {
}

