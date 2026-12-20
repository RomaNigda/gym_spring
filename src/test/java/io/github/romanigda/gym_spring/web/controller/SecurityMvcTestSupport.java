package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.config.JwtConfig;
import io.github.romanigda.gym_spring.config.SecurityConfig;
import io.github.romanigda.gym_spring.dao.RevokedTokenDao;
import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.security.GymAuthenticationProvider;
import io.github.romanigda.gym_spring.security.GymPrincipal;
import io.github.romanigda.gym_spring.security.JwtTokenService;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.when;

@WebMvcTest
@Import({SecurityConfig.class, JwtConfig.class, GymAuthenticationProvider.class, JwtTokenService.class, ProfileAccess.class})
abstract class SecurityMvcTestSupport {
    @MockitoBean
    protected GymFacade facade;

    @MockitoBean
    protected AuthenticationService authenticationService;

    @MockitoBean
    protected UserDao userDao;

    @MockitoBean
    protected RevokedTokenDao revokedTokenDao;

    @Autowired
    protected JwtTokenService jwtTokenService;

    @Autowired
    protected JwtDecoder jwtDecoder;

    @Autowired
    protected MockMvc mvc;

    private final Map<String, User> accounts = new HashMap<>();

    protected void authenticateAsTrainee(String username, String password) {
        mockAccount(new Trainee(), username, password);
    }

    protected void authenticateAsTrainer(String username, String password) {
        mockAccount(new Trainer(), username, password);
    }

    protected String bearer(String username) {
        return "Bearer " + jwtTokenService.issue(GymPrincipal.fromUser(accounts.get(username))).getTokenValue();
    }

    private void mockAccount(User user, String username, String password) {
        user.setId((long) accounts.size() + 1);
        user.setUsername(username);
        accounts.put(username, user);
        when(authenticationService.authenticate(username, password)).thenReturn(user);
        when(userDao.findByUsername(username)).thenReturn(Optional.of(user));
    }
}
