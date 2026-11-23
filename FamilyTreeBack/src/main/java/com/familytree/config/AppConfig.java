package com.familytree.config;

import com.familytree.FamilyTreeApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EnableJpaRepositories(basePackageClasses = FamilyTreeApplication.class, considerNestedRepositories = true)
public class AppConfig {
}
