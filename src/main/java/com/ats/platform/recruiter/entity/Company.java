package com.ats.platform.recruiter.entity;

import com.ats.platform.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "companies")
public class Company extends BaseEntity {

    @Column(nullable = false)
    private String name;

    private String website;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String industry;

    private String location;

    @Column(nullable = false)
    private boolean verified = false;
}
