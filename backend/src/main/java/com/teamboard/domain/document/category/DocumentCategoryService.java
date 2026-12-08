package com.teamboard.domain.document.category;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.document.DocumentCategory;
import com.teamboard.domain.project.Project;
import com.teamboard.domain.project.ProjectRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.team.TeamAccess;
import com.teamboard.domain.team.TeamRole;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 팀별 문서 카테고리. 기본 5개(기획·설계·개발·회의·기타)에 팀이 이름을 바꾸거나 새 카테고리를 더할 수 있습니다.
 * 문서에는 코드(PLAN, C1 ...)를 저장하므로 이름을 바꿔도 문서는 그대로입니다. 추가·이름 변경은 팀 OWNER·ADMIN.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentCategoryService {

    /** 팀당 추가할 수 있는 카테고리 수 (기본 제외) */
    public static final int MAX_CUSTOM = 30;

    private final TeamDocumentCategoryRepository repository;
    private final ProjectRepository projectRepository;
    private final ProjectAccess projectAccess;
    private final TeamAccess teamAccess;

    public List<DocumentCategoryDto.Response> listForTeam(Long teamId, Long userId) {
        teamAccess.require(teamId, userId, TeamRole.MEMBER);
        return list(teamId);
    }

    public List<DocumentCategoryDto.Response> listForProject(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return list(teamIdOf(projectId));
    }

    @Transactional
    public DocumentCategoryDto.Response create(Long teamId, Long userId, String name) {
        teamAccess.require(teamId, userId, TeamRole.ADMIN);
        List<TeamDocumentCategory> rows = repository.findByTeamId(teamId);
        String trimmed = name.trim();
        requireUniqueName(teamId, null, trimmed);
        List<TeamDocumentCategory> custom = rows.stream().filter(r -> !DocumentCategory.isDefault(r.getCode())).toList();
        if (custom.size() >= MAX_CUSTOM) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "카테고리는 " + MAX_CUSTOM + "개까지 추가할 수 있습니다.");
        }
        int nextNo = custom.stream().mapToInt(r -> Integer.parseInt(r.getCode().substring(1))).max().orElse(0) + 1;
        int sortOrder = Math.max(DocumentCategory.values().length,
                rows.stream().mapToInt(TeamDocumentCategory::getSortOrder).max().orElse(0) + 1);
        TeamDocumentCategory saved = repository.save(new TeamDocumentCategory(teamId, "C" + nextNo, trimmed, sortOrder));
        return toResponse(saved);
    }

    @Transactional
    public DocumentCategoryDto.Response rename(Long teamId, Long userId, String code, String name) {
        teamAccess.require(teamId, userId, TeamRole.ADMIN);
        String trimmed = name.trim();
        requireUniqueName(teamId, code, trimmed);
        TeamDocumentCategory row = repository.findByTeamIdAndCode(teamId, code).orElse(null);
        if (row == null) {
            if (!DocumentCategory.isDefault(code)) {
                throw new ApiException(ErrorCode.DOCUMENT_CATEGORY_NOT_FOUND);
            }
            row = repository.save(new TeamDocumentCategory(teamId, code, trimmed,
                    DocumentCategory.valueOf(code).ordinal()));
        } else {
            row.rename(trimmed);
        }
        return toResponse(row);
    }

    /** 문서·템플릿을 저장하기 전에 그 프로젝트 팀에 있는 카테고리인지 확인합니다. */
    public void requireValid(Long projectId, String code) {
        if (DocumentCategory.isDefault(code)) {
            return;
        }
        if (code == null || repository.findByTeamIdAndCode(teamIdOf(projectId), code).isEmpty()) {
            throw new ApiException(ErrorCode.DOCUMENT_CATEGORY_NOT_FOUND);
        }
    }

    private List<DocumentCategoryDto.Response> list(Long teamId) {
        Map<String, TeamDocumentCategory> rows = repository.findByTeamId(teamId).stream()
                .collect(Collectors.toMap(TeamDocumentCategory::getCode, Function.identity()));
        List<DocumentCategoryDto.Response> result = new ArrayList<>();
        for (DocumentCategory c : DocumentCategory.values()) {
            TeamDocumentCategory row = rows.remove(c.name());
            result.add(new DocumentCategoryDto.Response(c.name(), row == null ? c.defaultName() : row.getName(), true,
                    c.ordinal()));
        }
        rows.values().forEach(r -> result.add(toResponse(r)));
        result.sort(Comparator.comparingInt(DocumentCategoryDto.Response::sortOrder)
                .thenComparing(DocumentCategoryDto.Response::code));
        return result;
    }

    private void requireUniqueName(Long teamId, String exceptCode, String name) {
        boolean taken = list(teamId).stream()
                .anyMatch(c -> !c.code().equals(exceptCode) && c.name().equalsIgnoreCase(name));
        if (taken) {
            throw new ApiException(ErrorCode.DOCUMENT_CATEGORY_DUPLICATE);
        }
    }

    private Long teamIdOf(Long projectId) {
        return projectRepository.findById(projectId).map(Project::getTeamId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
    }

    private static DocumentCategoryDto.Response toResponse(TeamDocumentCategory r) {
        return new DocumentCategoryDto.Response(r.getCode(), r.getName(), DocumentCategory.isDefault(r.getCode()),
                r.getSortOrder());
    }
}
