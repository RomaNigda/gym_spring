package io.github.romanigda.gym_spring.util;

import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserCredentialsGeneratorTest {
    @Mock
    private UserDao userDao;

    @Spy
    private PasswordEncoder passwordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    @InjectMocks
    private UserCredentialsGenerator generator;

    @Test
    void generateCredentialsUsesBaseUsernameWhenItIsFree() {
        // Arrange
        when(userDao.findUsernamesStartingWith("John.Smith")).thenReturn(List.of());
        User user = new User("John", "Smith", true);

        // Act
        String generatedPassword = generator.generateCredentials(user);

        // Assert
        assertEquals("John.Smith", user.getUsername());
        assertEquals("John", user.getFirstName());
        assertEquals("Smith", user.getLastName());
        assertTrue(user.getActive());
        assertTrue(generatedPassword.matches("[A-Za-z0-9]{10}"));
        assertNotEquals(generatedPassword, user.getPassword());
        assertTrue(passwordEncoder.matches(generatedPassword, user.getPassword()));
        String anotherHash = passwordEncoder.encode(generatedPassword);
        assertNotEquals(user.getPassword(), anotherHash);
        assertTrue(passwordEncoder.matches(generatedPassword, anotherHash));
    }

    @Test
    void generateCredentialsAddsSerialNumberWhenUsernameAlreadyExists() {
        // Arrange
        when(userDao.findUsernamesStartingWith("John.Smith"))
                .thenReturn(List.of("John.Smith", "John.Smith1", "John.Smithson"));
        User user = new User("John", "Smith", true);

        // Act
        generator.generateCredentials(user);

        // Assert
        assertEquals("John.Smith2", user.getUsername());
    }

    @Test
    void usernameGeneratorSkipsTakenSerialNumbers() {
        // Arrange
        Set<String> existing = Set.of("Anna.Lee", "Anna.Lee1", "Anna.Lee3");

        // Act
        String username = UsernameGenerator.generateUsername("Anna", "Lee", existing);

        // Assert
        assertEquals("Anna.Lee2", username);
    }
}
