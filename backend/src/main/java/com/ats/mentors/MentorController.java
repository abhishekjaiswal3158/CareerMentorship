package com.ats.mentors;

import com.ats.common.exception.ApiException;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class MentorController {

    private final MentorRepository repository;

    @GetMapping("/mentors")
    public ApiResponse<List<Mentor>> published() {
        return ApiResponse.success(repository.findByPublishedTrueOrderById());
    }

    @GetMapping("/admin/mentors")
    public ApiResponse<List<Mentor>> all() {
        return ApiResponse.success(repository.findAll(Sort.by("id")));
    }

    @PostMapping("/admin/mentors")
    public ApiResponse<Mentor> create(@Valid @RequestBody Mentor mentor) {
        return ApiResponse.success(repository.save(mentor));
    }

    @PutMapping("/admin/mentors/{id}")
    public ApiResponse<Mentor> update(@PathVariable Long id, @Valid @RequestBody Mentor changes) {
        Mentor mentor = repository.findById(id).orElseThrow(() -> ApiException.notFound("This mentor was not found."));
        BeanUtils.copyProperties(changes, mentor, "id", "createdAt");
        return ApiResponse.success(repository.save(mentor));
    }

    @DeleteMapping("/admin/mentors/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        repository.deleteById(id);
        return ApiResponse.success(null);
    }
}
