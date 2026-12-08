package com.teamboard.domain.document.collab;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.document.Document;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.document.DocumentService;
import com.teamboard.domain.document.revision.DocumentRevisionService;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollabInternalService {

    private final CollabTicketService ticketService;
    private final DocumentRepository documentRepository;
    private final DocumentRevisionService revisionService;
    private final ProjectAccess projectAccess;
    private final ProjectEventPublisher eventPublisher;
    private final ActivityLogService activityLog;

    /** 접속권 서명·만료, 문서 이름, 현재 프로젝트 역할을 확인합니다. VIEWER 는 읽기 전용. */
    public Optional<CollabInternalDto.AuthResponse> authenticate(String token, String documentName) {
        CollabTicketService.Claims claims = ticketService.verify(token);
        Long docId = CollabProperties.parseDocumentName(documentName);
        if (claims == null || docId == null || !docId.equals(claims.documentId())) {
            return Optional.empty();
        }
        return documentRepository.findByIdAndDeletedAtIsNull(docId)
                .flatMap(doc -> projectAccess.findRole(doc.getProjectId(), claims.userId())
                        .map(role -> new CollabInternalDto.AuthResponse(claims.userId(), doc.getId(),
                                doc.getProjectId(), !role.atLeast(ProjectRole.EDITOR))));
    }

    public Optional<CollabInternalDto.StateResponse> load(Long docId) {
        return documentRepository.findByIdAndDeletedAtIsNull(docId)
                .map(doc -> new CollabInternalDto.StateResponse(doc.getId(), doc.getTitle(),
                        doc.getYjsState() == null ? null : Base64.getEncoder().encodeToString(doc.getYjsState()),
                        doc.getContent()));
    }

    /** 본문 저장 + (10분이 지났으면) 자동 버전 + 목록 갱신 이벤트. 삭제된 문서면 무시합니다. */
    @Transactional
    public void store(Long docId, CollabInternalDto.StoreRequest req) {
        Optional<Document> found = documentRepository.findByIdAndDeletedAtIsNull(docId);
        if (found.isEmpty()) {
            return;
        }
        Document doc = found.get();
        List<Long> editors = req.editorIds() == null ? List.of() : req.editorIds().stream().filter(Objects::nonNull).toList();
        Long lastEditor = editors.isEmpty() ? null : editors.getLast();
        byte[] state = Base64.getDecoder().decode(req.state());

        documentRepository.updateContent(docId, state, req.markdown(), lastEditor, LocalDateTime.now());
        revisionService.recordAutoRevisionIfDue(docId, lastEditor);

        Document updated = documentRepository.findById(docId).orElseThrow();
        eventPublisher.publish(doc.getProjectId(), ProjectEventTypes.DOCUMENT_UPDATED, docId, updated.getVersion(),
                lastEditor, DocumentService.summaryPayload(updated));
        if (lastEditor != null) {
            activityLog.record(doc.getProjectId(), lastEditor, ActivityAction.DOCUMENT_EDITED, docId,
                    updated.getTitle(), null);
        }
    }
}
