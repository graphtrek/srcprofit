package co.grtk.srcprofit.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class LoginControllerTest {

    private MockMvc mockMvc;

    @InjectMocks
    private LoginController loginController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(loginController).build();
    }

    @Test
    void testLoginPage_NoParameters_NoMessageDisplayed() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login_jte"))
                .andExpect(model().attribute("message", (String) null))
                .andExpect(model().attribute("messageType", (String) null));
    }

    @Test
    void testLoginPage_WithErrorParameter_ShowsErrorMessage() throws Exception {
        mockMvc.perform(get("/login").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("login_jte"))
                .andExpect(model().attribute("message", "Invalid username or password. Please try again."))
                .andExpect(model().attribute("messageType", "error"));
    }

    @Test
    void testLoginPage_WithExpiredParameter_ShowsSessionExpiredMessage() throws Exception {
        mockMvc.perform(get("/login").param("expired", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("login_jte"))
                .andExpect(model().attribute("message", "Your session has expired. Please login again."))
                .andExpect(model().attribute("messageType", "warning"));
    }

    @Test
    void testLoginPage_WithLogoutParameter_ShowsLogoutMessage() throws Exception {
        mockMvc.perform(get("/login").param("logout", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("login_jte"))
                .andExpect(model().attribute("message", "You have been successfully logged out."))
                .andExpect(model().attribute("messageType", "info"));
    }

    @Test
    void testLoginPage_WithMultipleParameters_ShowsExpiredMessage() throws Exception {
        // Priority: expired > logout > error
        mockMvc.perform(get("/login")
                .param("error", "")
                .param("expired", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("login_jte"))
                .andExpect(model().attribute("message", "Your session has expired. Please login again."))
                .andExpect(model().attribute("messageType", "warning"));
    }

    @Test
    void testLoginPage_WithLogoutAndError_ShowsLogoutMessage() throws Exception {
        // Priority: logout > error
        mockMvc.perform(get("/login")
                .param("error", "")
                .param("logout", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("login_jte"))
                .andExpect(model().attribute("message", "You have been successfully logged out."))
                .andExpect(model().attribute("messageType", "info"));
    }
}
