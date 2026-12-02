package io.github.romanigda.gym_spring.web;

import io.github.romanigda.gym_spring.exception.AuthenticationException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

record BasicCredentials(String username, String password) {
    static final String CHALLENGE = "Basic realm=\"gym\", charset=\"UTF-8\"";

    static BasicCredentials parse(String header) {
        if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6)) {
            throw new AuthenticationException("Basic credentials required");
        }

        String decoded;
        try {
            byte[] bytes = Base64.getDecoder().decode(header.substring(6).trim());
            decoded = new String(bytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new AuthenticationException("Invalid Basic credentials");
        }

        int separator = decoded.indexOf(':');
        if (separator < 1 || decoded.chars().anyMatch(Character::isISOControl)) {
            throw new AuthenticationException("Invalid Basic credentials");
        }
        return new BasicCredentials(decoded.substring(0, separator), decoded.substring(separator + 1));
    }

    @Override
    public String toString() {
        return "BasicCredentials";
    }
}
