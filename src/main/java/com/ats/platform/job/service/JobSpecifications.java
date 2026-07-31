package com.ats.platform.job.service;

import com.ats.platform.job.entity.EmploymentType;
import com.ats.platform.job.entity.Job;
import com.ats.platform.job.entity.JobSkill;
import com.ats.platform.job.entity.JobStatus;
import com.ats.platform.job.entity.LocationType;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class JobSpecifications {

    private JobSpecifications() {
    }

    public static Specification<Job> matching(
            JobStatus status,
            String keyword,
            String location,
            EmploymentType employmentType,
            LocationType locationType,
            Integer experienceYears,
            List<String> skillNames
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (StringUtils.hasText(keyword)) {
                String like = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like)
                ));
            }
            if (StringUtils.hasText(location)) {
                predicates.add(cb.like(cb.lower(root.get("location")), "%" + location.toLowerCase() + "%"));
            }
            if (employmentType != null) {
                predicates.add(cb.equal(root.get("employmentType"), employmentType));
            }
            if (locationType != null) {
                predicates.add(cb.equal(root.get("locationType"), locationType));
            }
            if (experienceYears != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("minExperienceYears")),
                        cb.lessThanOrEqualTo(root.get("minExperienceYears"), experienceYears)
                ));
                predicates.add(cb.or(
                        cb.isNull(root.get("maxExperienceYears")),
                        cb.greaterThanOrEqualTo(root.get("maxExperienceYears"), experienceYears)
                ));
            }
            if (skillNames != null && !skillNames.isEmpty() && query != null) {
                jakarta.persistence.criteria.Subquery<Long> subquery = query.subquery(Long.class);
                var jobSkillRoot = subquery.from(JobSkill.class);
                List<String> lowerNames = skillNames.stream().map(String::toLowerCase).toList();
                subquery.select(cb.literal(1L))
                        .where(cb.and(
                                cb.equal(jobSkillRoot.get("job"), root),
                                cb.lower(jobSkillRoot.get("skill").get("name")).in(lowerNames)
                        ));
                predicates.add(cb.exists(subquery));
            }

            if (query != null) {
                query.distinct(true);
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
