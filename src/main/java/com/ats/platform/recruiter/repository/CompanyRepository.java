package com.ats.platform.recruiter.repository;

import com.ats.platform.recruiter.entity.Company;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, UUID> {
}
