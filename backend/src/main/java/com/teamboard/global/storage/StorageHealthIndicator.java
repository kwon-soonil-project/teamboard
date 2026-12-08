package com.teamboard.global.storage;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.services.s3.S3Client;

/** /actuator/health 에 첨부파일 버킷 접근 가능 여부를 "storage" 항목으로 보여 줍니다. */
@Component("storage")
public class StorageHealthIndicator extends AbstractHealthIndicator {

    private final S3Client s3Client;
    private final StorageProperties props;

    public StorageHealthIndicator(S3Client s3Client, StorageProperties props) {
        super("S3 storage health check failed");
        this.s3Client = s3Client;
        this.props = props;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        s3Client.headBucket(b -> b.bucket(props.bucket()));
        builder.up().withDetail("bucket", props.bucket());
    }
}
