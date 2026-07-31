package com.ats.platform.recruiter.repository;

import com.ats.platform.recruiter.entity.Company;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Page<Company> findByVerified(boolean verified, Pageable pageable);

    long countByVerified(boolean verified);
}
