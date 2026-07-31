package com.ats.platform.skill.service;

import com.ats.platform.skill.entity.Skill;
import com.ats.platform.skill.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SkillService {

    private final SkillRepository skillRepository;

    @Transactional
    public Skill findOrCreate(String rawName) {
        String normalized = rawName.trim();
        return skillRepository.findByNameIgnoreCase(normalized)
                .orElseGet(() -> skillRepository.save(new Skill(normalized)));
    }
}
