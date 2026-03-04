package com.wiremit.forexaggregator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wiremit.forexaggregator.dto.LoginRequest;
import com.wiremit.forexaggregator.dto.MessageResponse;
import com.wiremit.forexaggregator.dto.SignupRequest;
import com.wiremit.forexaggregator.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void signup_Success() throws Exception {
        SignupRequest signupRequest = new SignupRequest("testuser", "test@example.com", "password123");
        MessageResponse successResponse = new MessageResponse("User registered successfully!");

        when(authService.registerUser(any(SignupRequest.class))).thenReturn(successResponse);

        mockMvc.perform(post("/api/auth/signup")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(signupRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User registered successfully!"));
    }

    @Test
    void signup_ValidationError() throws Exception {
        SignupRequest invalidRequest = new SignupRequest("", "", "123");

        mockMvc.perform(post("/api/auth/signup")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void signup_UserExists() throws Exception {
        SignupRequest signupRequest = new SignupRequest("existinguser", "existing@example.com", "password123");
        MessageResponse errorResponse = new MessageResponse("Error: Username is already taken!");

        when(authService.registerUser(any(SignupRequest.class))).thenReturn(errorResponse);

        mockMvc.perform(post("/api/auth/signup")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(signupRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Error: Username is already taken!"));
    }
}
