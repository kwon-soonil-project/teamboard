package com.teamboard.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/** &#64;PreAuthorize("&#64;perm.canEdit(#projectId)") 같은 메서드 보안을 켭니다. */
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfig {
}
