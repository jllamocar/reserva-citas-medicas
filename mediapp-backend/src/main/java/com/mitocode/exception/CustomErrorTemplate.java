package com.mitocode.exception;

import java.time.LocalDateTime;

public record CustomErrorTemplate(
        LocalDateTime dateTime,
        String message,
        String details
) {
}
