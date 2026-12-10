package com.teamboard.domain.label;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class LabelDto {

    private LabelDto() {
    }

    static final String COLOR = "^#[0-9a-fA-F]{6}$";

    public record Response(Long id, String name, String color) {
        public static Response from(Label l) {
            return new Response(l.getId(), l.getName(), l.getColor());
        }
    }

    public record CreateRequest(
            @NotBlank @Size(max = 30) String name,
            @NotBlank @Pattern(regexp = COLOR, message = "색은 #RRGGBB 형식이어야 합니다.") String color) {
    }

    public record UpdateRequest(
            @Size(max = 30) @Pattern(regexp = "(?s).*\\S.*", message = "이름을 입력해 주세요.") String name,
            @Pattern(regexp = COLOR, message = "색은 #RRGGBB 형식이어야 합니다.") String color) {
    }
}
