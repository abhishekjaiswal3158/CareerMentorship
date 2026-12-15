package com.ats.chatbot.service;

import com.ats.programs.entity.Program;
import com.ats.programs.repository.ProgramRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProgramLookupToolService {

    private final ProgramRepository programRepository;

    public String getProgramDetails(String category) {
        List<Program> programs;
        String normalized = category == null ? "" : category.trim();

        if (normalized.isBlank() || "ALL".equalsIgnoreCase(normalized)) {
            programs = programRepository.findByPublishedTrue();
        } else {
            programs = programRepository.findByPublishedTrueAndCategory(normalized.toUpperCase(Locale.ROOT));
        }

        if (programs.isEmpty()) {
            return "No published programs are available right now.";
        }

        return programs.stream()
                .map(this::formatProgram)
                .collect(Collectors.joining("\n\n"));
    }

    private String formatProgram(Program program) {
        return String.format(
                "%s | Category: %s | Price: %s %s | Duration: %d weeks | Direct Enrollment: %s | Published: %s",
                program.getTitle(),
                program.getCategory(),
                program.getPrice(),
                program.getCurrency(),
                program.getDurationInWeeks(),
                program.isDirectEnrollmentEnabled() ? "Yes" : "Counselling first",
                program.isPublished() ? "Yes" : "No"
        );
    }
}
