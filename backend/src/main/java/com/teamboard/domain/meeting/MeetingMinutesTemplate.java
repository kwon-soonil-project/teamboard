package com.teamboard.domain.meeting;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.teamboard.domain.document.Document;

/** "회의록 작성"으로 만드는 문서의 제목과 첫 본문(Markdown). */
final class MeetingMinutesTemplate {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd (E) HH:mm", Locale.KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private MeetingMinutesTemplate() {
    }

    static String title(MeetingOccurrence o) {
        String suffix = " 회의록 (" + DATE.format(o.startAt()) + ")";
        String title = o.title();
        int max = Document.MAX_TITLE_LENGTH - suffix.length();
        if (title.length() > max) {
            title = title.substring(0, max);
        }
        return title + suffix;
    }

    static String markdown(MeetingOccurrence o, List<String> attendeeNames) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(o.title()).append(" 회의록\n\n");
        md.append("- 일시: ").append(WHEN.format(o.startAt())).append(" ~ ").append(TIME.format(o.endAt())).append('\n');
        if (notBlank(o.location())) {
            md.append("- 장소: ").append(o.location()).append('\n');
        }
        if (notBlank(o.meetingUrl())) {
            md.append("- 온라인: ").append(o.meetingUrl()).append('\n');
        }
        md.append("- 참석자: ").append(attendeeNames.isEmpty() ? "" : String.join(", ", attendeeNames)).append("\n\n");
        md.append("## 안건\n\n").append(notBlank(o.agenda()) ? o.agenda().strip() + "\n\n" : "- \n\n");
        md.append("## 논의 내용\n\n- \n\n");
        md.append("## 결정 사항\n\n- \n\n");
        md.append("## 할 일\n\n- \n"); // 편집기에 체크박스가 없어 "[ ]" 가 글자로 보여서 일반 목록으로
        return md.toString();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
