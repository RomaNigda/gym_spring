package io.github.romanigda.gym_spring.exception;

public class AccessDeniedException extends ServiceException {
    public AccessDeniedException(String message) {
        super(message);
    }
}
