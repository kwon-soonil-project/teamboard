package com.teamboard.global.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * S3 호환 스토리지 설정. 개발은 MinIO, 운영은 Cloudflare R2로 값만 바꿔 씁니다.
 *
 * @param endpoint  S3 API 주소 (MinIO: http://localhost:9000, R2: https://&lt;account&gt;.r2.cloudflarestorage.com)
 * @param region    리전 (MinIO는 아무 값, R2는 "auto")
 * @param accessKey 액세스 키
 * @param secretKey 시크릿 키
 * @param bucket    첨부파일 버킷 이름
 */
@ConfigurationProperties(prefix = "teamboard.storage")
public record StorageProperties(
        String endpoint,
        String region,
        String accessKey,
        String secretKey,
        String bucket) {
}
