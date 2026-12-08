package com.teamboard.domain.comment;

/** 댓글을 달 수 있는 대상. 알림의 targetType 과 같은 이름을 씁니다. */
public enum CommentTargetType {
    DOCUMENT("문서"),
    TASK("작업");

    private final String label;

    CommentTargetType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
