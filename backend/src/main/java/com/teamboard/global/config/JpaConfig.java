package com.teamboard.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** BaseTimeEntity 의 created_at·updated_at 자동 기록. (@WebMvcTest 에 끌려가지 않게 별도 클래스로 둡니다) */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing
public class JpaConfig {
}
