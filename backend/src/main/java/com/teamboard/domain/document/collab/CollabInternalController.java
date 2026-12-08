package com.teamboard.domain.document.collab;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * collab(Hocuspocus) 서버 전용 내부 API. {@link InternalApiSecurityConfig} 가 X-Internal-Secret 헤더를 확인합니다.
 */
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class CollabInternalController {

    private final CollabInternalService collabInternalService;

    /** 접속권 확인. 통과하면 200 + 읽기 전용 여부, 아니면 403. */
    @PostMapping("/collab/auth")
    public ResponseEntity<CollabInternalDto.AuthResponse> auth(@Valid @RequestBody CollabInternalDto.AuthRequest req) {
        return collabInternalService.authenticate(req.token(), req.documentName())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.FORBIDDEN).build());
    }

    @GetMapping("/documents/{docId}/state")
    public ResponseEntity<CollabInternalDto.StateResponse> load(@PathVariable Long docId) {
        return collabInternalService.load(docId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/documents/{docId}/state")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void store(@PathVariable Long docId, @Valid @RequestBody CollabInternalDto.StoreRequest req) {
        collabInternalService.store(docId, req);
    }
}
