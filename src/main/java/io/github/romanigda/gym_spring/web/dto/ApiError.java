package io.github.romanigda.gym_spring.web.dto;

import java.util.List;

public record ApiError(String message, String transactionId, List<String> fields) {
}
