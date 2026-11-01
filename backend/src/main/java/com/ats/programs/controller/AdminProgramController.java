package com.ats.programs.controller;

import com.ats.programs.dto.*;
import com.ats.programs.service.ProgramService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/programs")
@RequiredArgsConstructor
public class AdminProgramController {

    private final ProgramService programService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProgramSummaryDto>>> getAllPrograms() {
        List<ProgramSummaryDto> programs = programService.getAllPrograms();
        return ResponseEntity.ok(ApiResponse.success(programs));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProgramDetailDto>> getProgramById(@PathVariable Long id) {
        ProgramDetailDto program = programService.getProgramById(id);
        return ResponseEntity.ok(ApiResponse.success(program));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProgramDetailDto>> createProgram(
            @Valid @RequestBody CreateProgramRequest request) {
        ProgramDetailDto created = programService.createProgram(request);
        return new ResponseEntity<>(ApiResponse.success("Program created successfully", created),
                HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ProgramDetailDto>> updateProgram(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProgramRequest request) {
        ProgramDetailDto updated = programService.updateProgram(id, request);
        return ResponseEntity.ok(ApiResponse.success("Program updated successfully", updated));
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<Void>> togglePublishStatus(@PathVariable Long id) {
        programService.togglePublishStatus(id);
        return ResponseEntity.ok(ApiResponse.success("Program publish status toggled successfully", null));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProgram(@PathVariable Long id) {
        programService.deleteProgram(id);
        return ResponseEntity.ok(ApiResponse.success("Program deleted successfully", null));
    }
}
