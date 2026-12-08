package com.teamboard.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** @Scheduled 작업(회의 30분 전 알림 등)을 켭니다. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
