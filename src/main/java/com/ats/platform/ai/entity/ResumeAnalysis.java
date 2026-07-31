package com.ats.platform.ai.entity;

import com.ats.platform.ai.converter.StringListConverter;
import com.ats.platform.common.entity.BaseEntity;
import com.ats.platform.resume.entity.Resume;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "resume_analyses")
public class ResumeAnalysis extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id", nullable = false, unique = true)
    private Resume resume;

    @Column(name = "raw_text", columnDefinition = "TEXT", nullable = false)
    private String rawText;

    @Convert(converter = StringListConverter.class)
    @Column(name = "skills", columnDefinition = "TEXT")
    private List<String> skills;

    @Convert(converter = StringListConverter.class)
    @Column(name = "education_lines", columnDefinition = "TEXT")
    private List<String> educationLines;

    @Convert(converter = StringListConverter.class)
    @Column(name = "experience_lines", columnDefinition = "TEXT")
    private List<String> experienceLines;

    @Column(name = "total_experience_years_detected")
    private Integer totalExperienceYearsDetected;
}
