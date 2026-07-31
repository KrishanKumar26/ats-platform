package com.ats.platform.job.dto;

import com.ats.platform.job.entity.JobSkill;
import java.util.UUID;

public record JobSkillResponse(UUID skillId, String name, boolean required) {

    public static JobSkillResponse from(JobSkill jobSkill) {
        return new JobSkillResponse(jobSkill.getSkill().getId(), jobSkill.getSkill().getName(), jobSkill.isRequired());
    }
}
