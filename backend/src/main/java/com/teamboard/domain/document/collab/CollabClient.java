package com.teamboard.domain.document.collab;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import lombok.extern.slf4j.Slf4j;

/**
 * Spring → collab 서버 호출. 메모리에 열려 있는 문서를 즉시 저장(flush)하거나 내용을 통째로 바꿀(replace) 때 씁니다.
 * collab 쪽 엔드포인트는 collab/src/server.ts 의 onRequest 에 있습니다.
 */
@Slf4j
@Component
public class CollabClient {

    public static final String SECRET_HEADER = "X-Internal-Secret";

    private final RestClient restClient;

    public CollabClient(CollabProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2_000);
        factory.setReadTimeout(10_000);
        this.restClient = RestClient.builder()
                .baseUrl(props.url())
                .requestFactory(factory)
                .defaultHeader(SECRET_HEADER, props.internalSecret())
                .build();
    }

    /** 편집 중인 문서를 지금 바로 Spring 에 저장하게 합니다. 실패해도 마지막 자동 저장 값으로 계속 진행합니다. */
    public boolean flush(Long documentId) {
        try {
            restClient.post().uri("/internal/documents/{name}/flush", CollabProperties.documentName(documentId))
                    .retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            log.warn("collab flush 실패 (documentId={}): {}", documentId, e.getMessage());
            return false;
        }
    }

    /**
     * 문서 내용을 주어진 버전으로 바꿉니다. 접속 중인 사람 화면에도 바로 반영됩니다.
     * state 가 없으면 markdown 으로 만듭니다. collab 서버에 닿지 않으면 false.
     */
    public boolean replace(Long documentId, byte[] state, String markdown, Long editorId) {
        Map<String, Object> body = new HashMap<>();
        body.put("state", state == null ? null : Base64.getEncoder().encodeToString(state));
        body.put("markdown", markdown);
        body.put("editorId", editorId);
        try {
            restClient.post().uri("/internal/documents/{name}/replace", CollabProperties.documentName(documentId))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            log.warn("collab replace 실패 (documentId={}): {}", documentId, e.getMessage());
            return false;
        }
    }
}
