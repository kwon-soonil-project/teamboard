package com.teamboard.domain.label;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

/** 작업 라벨. 열람 VIEWER, 만들기·고치기·지우기 EDITOR. 지우면 작업에서도 떨어집니다(DB cascade). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LabelService {

    private final LabelRepository labelRepository;
    private final ProjectAccess projectAccess;
    private final ProjectEventPublisher eventPublisher;

    public List<LabelDto.Response> list(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return labelRepository.findAllByProjectIdOrderByNameAsc(projectId).stream()
                .map(LabelDto.Response::from).toList();
    }

    @Transactional
    public LabelDto.Response create(Long projectId, Long userId, LabelDto.CreateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        String name = req.name().strip();
        if (labelRepository.existsByProjectIdAndName(projectId, name)) {
            throw new ApiException(ErrorCode.LABEL_DUPLICATE);
        }
        Label label = labelRepository.save(new Label(projectId, name, req.color().toLowerCase()));
        var res = LabelDto.Response.from(label);
        eventPublisher.publish(projectId, ProjectEventTypes.LABEL_CREATED, label.getId(), null, userId, res);
        return res;
    }

    @Transactional
    public LabelDto.Response update(Long projectId, Long userId, Long labelId, LabelDto.UpdateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Label label = load(projectId, labelId);
        String name = req.name() == null ? null : req.name().strip();
        if (name != null && labelRepository.existsByProjectIdAndNameAndIdNot(projectId, name, labelId)) {
            throw new ApiException(ErrorCode.LABEL_DUPLICATE);
        }
        label.update(name, req.color() == null ? null : req.color().toLowerCase());
        labelRepository.flush();
        var res = LabelDto.Response.from(label);
        eventPublisher.publish(projectId, ProjectEventTypes.LABEL_UPDATED, labelId, null, userId, res);
        return res;
    }

    @Transactional
    public void delete(Long projectId, Long userId, Long labelId) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        labelRepository.delete(load(projectId, labelId));
        labelRepository.flush();
        eventPublisher.publish(projectId, ProjectEventTypes.LABEL_DELETED, labelId, null, userId,
                Map.of("deletedIds", List.of(labelId)));
    }

    private Label load(Long projectId, Long labelId) {
        return labelRepository.findByIdAndProjectId(labelId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.LABEL_NOT_FOUND));
    }
}
