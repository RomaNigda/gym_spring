package io.github.romanigda.gym_spring.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@Order(SecurityProperties.DEFAULT_FILTER_ORDER - 1)
public class RestRequestLoggingFilter extends OncePerRequestFilter {
    public static final String TRANSACTION_HEADER = "X-Transaction-Id";
    public static final String TRANSACTION_ID = "transactionId";
    public static final String RESPONSE_MESSAGE = RestRequestLoggingFilter.class.getName() + ".responseMessage";
    private static final Logger log = LoggerFactory.getLogger(RestRequestLoggingFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String transactionId = UUID.randomUUID().toString();
        response.setHeader(TRANSACTION_HEADER, transactionId);
        long startedAt = System.nanoTime();

        try (MDC.MDCCloseable ignored = MDC.putCloseable(TRANSACTION_ID, transactionId)) {
            log.debug("REST transaction started");
            try {
                chain.doFilter(request, response);
                logResponse(request, response.getStatus(), startedAt);
            } catch (ServletException | IOException | RuntimeException e) {
                logResponse(request, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, startedAt);
                throw e;
            }
        }
    }

    private void logResponse(HttpServletRequest request, int status, long startedAt) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        Object message = request.getAttribute(RESPONSE_MESSAGE);
        Level level = Level.INFO;
        if (status >= 500) {
            level = Level.ERROR;
        } else if (status >= 400) {
            level = Level.WARN;
        }

        log.atLevel(level).log("REST method={} route={} status={} durationMs={} message={}",
                request.getMethod(), pattern == null ? "unmapped" : pattern, status,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt),
                message == null ? (status < 400 ? "Completed" : "Request failed") : message);
    }
}
