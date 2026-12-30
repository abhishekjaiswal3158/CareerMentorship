package com.ats.enrollment;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The five steps of every enrollment, in order. */
@Getter
@RequiredArgsConstructor
public enum MilestoneCode {
    RESUME_PREPARATION("Resume Preparation", "Share your resume, get feedback and agree the final version.", false),
    PROFILE_UPGRADATION("Profile Upgradation", "Improve your LinkedIn and online profiles, then share the link.", false),
    STUDY_MATERIAL("Study Material", "Work through the learning resources and tasks for your program.", false),
    MOCK_INTERVIEW_1("Mock Interview 1", "Practise a full interview with a mentor and get written feedback.", true),
    MOCK_INTERVIEW_2("Mock Interview 2", "A second interview and a final check that you are ready.", true);

    private final String title;
    private final String description;
    private final boolean interview;
}
