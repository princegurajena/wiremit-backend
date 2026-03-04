package com.wiremit.forexaggregator.service;

import com.wiremit.forexaggregator.dto.MessageResponse;
import com.wiremit.forexaggregator.dto.SignupRequest;
import com.wiremit.forexaggregator.entity.User;
import com.wiremit.forexaggregator.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    private SignupRequest signupRequest;

    @BeforeEach
    void setUp() {
        signupRequest = new SignupRequest("testuser", "test@example.com", "password123");
    }

    @Test
    void registerUser_Success() {
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenReturn(new User());

        MessageResponse response = authService.registerUser(signupRequest);

        assertEquals("User registered successfully!", response.getMessage());
    }

    @Test
    void registerUser_UsernameExists() {
        when(userRepository.existsByUsername(anyString())).thenReturn(true);

        MessageResponse response = authService.registerUser(signupRequest);

        assertEquals("Error: Username is already taken!", response.getMessage());
    }

    @Test
    void registerUser_EmailExists() {
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.existsByEmail(anyString())).thenReturn(true);

        MessageResponse response = authService.registerUser(signupRequest);

        assertEquals("Error: Email is already in use!", response.getMessage());
    }
}