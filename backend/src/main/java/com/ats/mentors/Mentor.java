package com.ats.mentors;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "mentors")
@Getter
@Setter
@NoArgsConstructor
public class Mentor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    @NotBlank(message = "Enter the mentor's name")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String name;

    @NotBlank(message = "Enter the job title")
    @Size(max = 150)
    @Column(name = "job_title", nullable = false, length = 150)
    private String jobTitle;

    @Size(max = 150)
    @Column(length = 150)
    private String company;

    @Size(max = 500)
    @Column(length = 500)
    private String expertise;

    @Min(0) @Max(60)
    @Column(name = "experience_years")
    private Integer experienceYears;

    @Size(max = 2000)
    @Column(columnDefinition = "TEXT")
    private String bio;

    @Size(max = 500)
    @Pattern(regexp = "^(https://.*)?$", message = "The photo link must start with https://")
    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Size(max = 500)
    @Pattern(regexp = "^(https://.*)?$", message = "The LinkedIn link must start with https://")
    @Column(name = "linkedin_url", length = 500)
    private String linkedinUrl;

    @Column(nullable = false)
    private boolean published;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
