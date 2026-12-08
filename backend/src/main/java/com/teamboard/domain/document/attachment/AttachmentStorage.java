package com.teamboard.domain.document.attachment;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.stereotype.Component;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.storage.StorageProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/** S3 호환 스토리지 입출력 (MinIO / Cloudflare R2) */
@Slf4j
@Component
@RequiredArgsConstructor
public class AttachmentStorage {

    private final S3Client s3Client;
    private final StorageProperties props;

    public void put(String key, InputStream in, long size, String contentType) {
        try (in) {
            s3Client.putObject(PutObjectRequest.builder().bucket(props.bucket()).key(key).contentType(contentType)
                    .contentLength(size).build(), RequestBody.fromInputStream(in, size));
        } catch (SdkException | IOException e) {
            log.error("첨부파일 업로드 실패 key={}", key, e);
            throw new ApiException(ErrorCode.STORAGE_ERROR, "파일을 저장하지 못했습니다. 잠시 뒤 다시 시도해 주세요.");
        }
    }

    public ResponseInputStream<GetObjectResponse> get(String key) {
        try {
            return s3Client.getObject(GetObjectRequest.builder().bucket(props.bucket()).key(key).build());
        } catch (SdkException e) {
            log.error("첨부파일 읽기 실패 key={}", key, e);
            throw new ApiException(ErrorCode.STORAGE_ERROR, "파일을 불러오지 못했습니다.");
        }
    }

    public void delete(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(props.bucket()).key(key).build());
        } catch (SdkException e) {
            // DB 행은 지웠으니 파일은 나중에 정리해도 됩니다.
            log.warn("첨부파일 삭제 실패 key={}", key, e);
        }
    }
}
