package com.ats.programs.controller;

import com.ats.programs.dto.ApiResponse;
import com.ats.programs.dto.ProgramDetailDto;
import com.ats.programs.dto.ProgramSummaryDto;
import com.ats.programs.service.ProgramService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/programs")
@RequiredArgsConstructor
public class PublicProgramController {

    private final ProgramService programService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProgramSummaryDto>>> getAllPublishedPrograms(
            @RequestParam(required = false) String category) {

        List<ProgramSummaryDto> programs;
        if (category != null && !category.isBlank()) {
            programs = programService.getPublishedProgramsByCategory(category);
        } else {
            programs = programService.getAllPublishedPrograms();
        }

        return ResponseEntity.ok(ApiResponse.success(programs));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProgramDetailDto>> getPublishedProgramById(@PathVariable Long id) {
        ProgramDetailDto program = programService.getPublishedProgramById(id);
        return ResponseEntity.ok(ApiResponse.success(program));
    }
}
