package com.teamboard.domain.document.attachment;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByTargetTypeAndTargetIdOrderByIdAsc(Attachment.TargetType targetType, Long targetId);

    Optional<Attachment> findByIdAndProjectId(Long id, Long projectId);
}
