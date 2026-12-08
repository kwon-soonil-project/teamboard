package com.teamboard.domain.document;

/**
 * 모든 팀이 처음부터 가진 기본 문서 카테고리. 팀은 이름을 바꾸거나 카테고리를 더 추가할 수 있습니다
 * ({@link com.teamboard.domain.document.category.DocumentCategoryService}).
 */
public enum DocumentCategory {
    PLAN("기획"),
    DESIGN("설계"),
    DEV("개발"),
    MEETING("회의"),
    ETC("기타");

    private final String defaultName;

    DocumentCategory(String defaultName) {
        this.defaultName = defaultName;
    }

    public String defaultName() {
        return defaultName;
    }

    public static boolean isDefault(String code) {
        for (DocumentCategory c : values()) {
            if (c.name().equals(code)) {
                return true;
            }
        }
        return false;
    }
}
