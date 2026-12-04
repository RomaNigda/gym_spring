package io.github.romanigda.gym_spring.web.auth;

import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public record BasicCredentials(String username, String password) {
    public static final String CHALLENGE = "Basic realm=\"gym\", charset=\"UTF-8\"";

    public static final String USERNAME_PATTERN = "[^:\\p{javaISOControl}]*";
    private static final String REQUIRED_ATTRIBUTE = BasicCredentials.class.getName() + ".required";

    public static BasicCredentials fromRequest(HttpServletRequest request) {
        request.setAttribute(REQUIRED_ATTRIBUTE, Boolean.TRUE);
        return parse(request.getHeader(HttpHeaders.AUTHORIZATION));
    }

    public static BasicCredentials forProfile(HttpServletRequest request, String profileUsername, GymFacade facade) {
        BasicCredentials credentials = fromRequest(request);
        if (!credentials.username().trim().equals(profileUsername.trim())) {
            facade.login(credentials.username(), credentials.password());
            throw new AccessDeniedException("Access to another user's profile is forbidden");
        }
        return credentials;
    }

    public static boolean isRequiredFor(HttpServletRequest request) {
        return Boolean.TRUE.equals(request.getAttribute(REQUIRED_ATTRIBUTE));
    }

    public static BasicCredentials parse(String header) {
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
