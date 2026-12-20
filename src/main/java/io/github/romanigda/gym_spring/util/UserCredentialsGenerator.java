package io.github.romanigda.gym_spring.util;

import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashSet;

@Component
public class UserCredentialsGenerator {
    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;

    public UserCredentialsGenerator(UserDao userDao, PasswordEncoder passwordEncoder) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
    }

    /** Sets the unique username and password hash, and returns the generated password. */
    public String generateCredentials(User user) {
        String firstName = user.getFirstName();
        String lastName = user.getLastName();
        String baseUsername = firstName + "." + lastName;
        String username = UsernameGenerator.generateUsername(
                firstName, lastName, new HashSet<>(userDao.findUsernamesStartingWith(baseUsername)));
        user.setUsername(username);
        String password = PasswordGenerator.generatePassword();
        user.setPassword(passwordEncoder.encode(password));
        return password;
    }
}
