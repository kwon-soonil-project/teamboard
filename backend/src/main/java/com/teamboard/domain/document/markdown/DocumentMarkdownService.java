package com.teamboard.domain.document.markdown;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.teamboard.domain.document.Document;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.document.collab.CollabClient;
import com.teamboard.domain.document.markdown.DocumentMarkdownDto.Response;
import com.teamboard.domain.document.revision.DocumentRevisionService;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * Yjs 편집기를 쓸 수 없는 AI 에이전트·외부 도구가 문서를 Markdown 으로 읽고 고치는 경로.
 * <ul>
 *   <li>읽기 전에 collab 서버에 flush 를 요청해, 지금 편집 중인 내용까지 포함합니다.</li>
 *   <li>고치기는 collab 서버의 replace 로 보내 편집 중인 사람 화면에도 바로 반영되고, 버전 기록이 하나 남습니다.</li>
 *   <li>전체 교체는 baseRevision(읽을 때 받은 지문)이 지금과 다르면 409 로 막습니다.</li>
 * </ul>
 * collab 서버를 HTTP 로 부르므로 클래스 단위 트랜잭션을 두지 않고, DB 작업만 짧은 트랜잭션으로 묶습니다.
 */
@Service
public class DocumentMarkdownService {

    private final DocumentRepository documentRepository;
    private final ProjectAccess projectAccess;
    private final CollabClient collabClient;
    private final DocumentRevisionService revisionService;
    private final TransactionTemplate tx;

    public DocumentMarkdownService(DocumentRepository documentRepository, ProjectAccess projectAccess,
            CollabClient collabClient, DocumentRevisionService revisionService,
            PlatformTransactionManager transactionManager) {
        this.documentRepository = documentRepository;
        this.projectAccess = projectAccess;
        this.collabClient = collabClient;
        this.revisionService = revisionService;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public Response read(Long projectId, Long docId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        requireDocument(projectId, docId);
        collabClient.flush(docId);
        return load(projectId, docId);
    }

    public Response replace(Long projectId, Long docId, Long userId, DocumentMarkdownDto.ReplaceRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        requireDocument(projectId, docId);
        collabClient.flush(docId);
        Response current = load(projectId, docId);
        if (!current.revision().equals(req.baseRevision())) {
            throw new ApiException(ErrorCode.DOCUMENT_CONFLICT,
                    "읽은 뒤 다른 사람이 문서를 고쳤습니다. 최신 내용을 다시 읽고 반영해 주세요.",
                    Map.of("revision", current.revision(), "markdown", nullToEmpty(current.markdown())));
        }
        return write(projectId, docId, userId, req.markdown(), "Markdown 으로 수정");
    }

    public Response append(Long projectId, Long docId, Long userId, DocumentMarkdownDto.AppendRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        requireDocument(projectId, docId);
        collabClient.flush(docId);
        String current = nullToEmpty(load(projectId, docId).markdown()).stripTrailing();
        String next = current.isEmpty() ? req.markdown() : current + "\n\n" + req.markdown();
        if (next.length() > DocumentMarkdownDto.MAX_MARKDOWN) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "문서가 너무 길어집니다.");
        }
        return write(projectId, docId, userId, next, "Markdown 덧붙이기");
    }

    /** 지문: 본문 SHA-256 앞 16자 (빈 문서도 같은 규칙) */
    public static String revisionOf(String markdown) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(nullToEmpty(markdown).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Response write(Long projectId, Long docId, Long userId, String markdown, String note) {
        // 접속 중인 사람이 있으면 collab 서버가 메모리의 문서를 바꾸고 바로 저장합니다.
        boolean applied = collabClient.replace(docId, null, markdown, userId);
        if (!applied) {
            // collab 서버가 꺼져 있으면 DB 를 직접 바꿉니다. Yjs 상태를 비워 두면 다음에 열 때 Markdown 으로 만듭니다.
            tx.executeWithoutResult(status -> documentRepository.updateContent(docId, null, markdown, userId,
                    LocalDateTime.now()));
        }
        revisionService.create(projectId, docId, userId, note);
        return load(projectId, docId);
    }

    private Response load(Long projectId, Long docId) {
        return Objects.requireNonNull(tx.execute(status -> {
            Document doc = requireDocument(projectId, docId);
            return new Response(doc.getId(), doc.getTitle(), doc.getContent(), revisionOf(doc.getContent()),
                    doc.getLastEditorId(), doc.getContentUpdatedAt());
        }));
    }

    private Document requireDocument(Long projectId, Long docId) {
        return documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(docId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND, "문서를 찾을 수 없습니다."));
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
