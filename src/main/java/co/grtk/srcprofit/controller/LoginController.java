package co.grtk.srcprofit.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class LoginController {

    @GetMapping("/login")
    public String login(
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String expired,
            @RequestParam(required = false) String logout,
            Model model,
            HttpServletResponse response
    ) {
        // Prevent browser caching of login page
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        String message = null;
        String messageType = null;

        if (expired != null) {
            message = "Your session has expired. Please login again.";
            messageType = "warning";
        } else if (logout != null) {
            message = "You have been successfully logged out.";
            messageType = "info";
        } else if (error != null) {
            message = "Invalid username or password. Please try again.";
            messageType = "error";
        }

        model.addAttribute("message", message);
        model.addAttribute("messageType", messageType);

        return "login_jte";
    }
}
