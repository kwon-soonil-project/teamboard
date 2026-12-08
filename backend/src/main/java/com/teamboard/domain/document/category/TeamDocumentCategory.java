package com.teamboard.domain.document.category;

import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 팀의 문서 카테고리 설정. 기본 카테고리는 이름을 바꿨을 때만 행이 생기고, 팀이 추가한 카테고리(C1, C2 ...)는 항상 행이 있습니다.
 */
@Entity
@Table(name = "document_categories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TeamDocumentCategory extends BaseTimeEntity {

    public static final int MAX_NAME_LENGTH = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long teamId;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = MAX_NAME_LENGTH)
    private String name;

    @Column(nullable = false)
    private int sortOrder;

    public TeamDocumentCategory(Long teamId, String code, String name, int sortOrder) {
        this.teamId = teamId;
        this.code = code;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    public void rename(String name) {
        this.name = name;
    }
}
