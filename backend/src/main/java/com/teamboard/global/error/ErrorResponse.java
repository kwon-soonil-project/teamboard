package com.teamboard.global.error;

public record ErrorResponse(String code, String message, Object details) {
}
