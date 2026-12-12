package com.tripcraft.account;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.sql.SQLException;
import java.util.Objects;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile({"mysql", "mysql-test"})
class AccountController {
    private final AccountService accounts;
    private final SessionRegistry sessions;

    AccountController(AccountService accounts, SessionRegistry sessions) {
        this.accounts = accounts;
        this.sessions = sessions;
    }

    @GetMapping("/login")
    String login(@AuthenticationPrincipal AccountPrincipal actor) {
        return actor == null ? "account/login" : "redirect:/trips";
    }

    @GetMapping("/register")
    String registration(@AuthenticationPrincipal AccountPrincipal actor, Model model) {
        model.addAttribute("registration", new Registration("", "", "", ""));
        return actor == null ? "account/register" : "redirect:/trips";
    }

    @PostMapping("/register")
    String register(@AuthenticationPrincipal AccountPrincipal actor, @Valid @ModelAttribute Registration registration,
                    BindingResult issues) {
        if (actor != null) {
            return "redirect:/trips";
        }
        validatePassword(registration.password(), registration.confirmPassword(), issues);
        if (issues.hasErrors()) {
            return "account/register";
        }
        try {
            accounts.register(registration.name(), registration.email(), registration.password());
        } catch (DataIntegrityViolationException error) {
            if (!(error.getMostSpecificCause() instanceof SQLException sql) || sql.getErrorCode() != 1062) {
                throw error;
            }
            issues.reject("registration.unavailable", "We couldn't create an account with those details. Check your information or sign in.");
            return "account/register";
        }
        return "redirect:/login?registered";
    }

    @GetMapping("/account")
    String profile(@AuthenticationPrincipal AccountPrincipal actor, Model model) {
        var profile = accounts.profile(actor.accountId());
        model.addAttribute("profile", profile);
        model.addAttribute("profileForm", new ProfileForm(profile.name()));
        return "account/profile";
    }

    @PostMapping("/account")
    String rename(@AuthenticationPrincipal AccountPrincipal actor, @Valid @ModelAttribute ProfileForm profileForm,
                  BindingResult issues, Model model, RedirectAttributes feedback) {
        if (issues.hasErrors()) {
            model.addAttribute("profile", accounts.profile(actor.accountId()));
            return "account/profile";
        }
        accounts.rename(actor.accountId(), profileForm.name());
        feedback.addFlashAttribute("notice", "Your profile was updated.");
        return "redirect:/account";
    }

    @GetMapping("/account/password")
    String password(Model model) {
        model.addAttribute("passwordForm", new PasswordForm("", "", ""));
        return "account/password";
    }

    @PostMapping("/account/password")
    String changePassword(@AuthenticationPrincipal AccountPrincipal actor, @Valid @ModelAttribute PasswordForm passwordForm,
                          BindingResult issues, HttpServletRequest request, HttpServletResponse response) {
        validatePassword(passwordForm.password(), passwordForm.confirmPassword(), issues);
        if (issues.hasErrors()) {
            return "account/password";
        }
        if (!accounts.changePassword(actor.accountId(), passwordForm.currentPassword(), passwordForm.password())) {
            issues.rejectValue("currentPassword", "password.incorrect", "The current password did not match.");
            return "account/password";
        }
        sessions.getAllSessions(actor, false).forEach(SessionInformation::expireNow);
        new SecurityContextLogoutHandler().logout(request, response, null);
        response.setHeader("Clear-Site-Data", "\"storage\"");
        return "redirect:/login?passwordChanged";
    }

    private static void validatePassword(String password, String confirmation, BindingResult issues) {
        if (!PasswordRules.acceptable(password)) {
            issues.rejectValue("password", "password.length", "Use at least 12 characters and no more than 72 UTF-8 bytes.");
        }
        if (!Objects.equals(password, confirmation)) {
            issues.rejectValue("confirmPassword", "password.mismatch", "The passwords must match.");
        }
    }

    record Registration(@NotBlank @Size(max = 100) String name, @NotBlank @Email @Size(max = 254) String email,
                        String password, String confirmPassword) {
    }

    record ProfileForm(@NotBlank @Size(max = 100) String name) {
    }

    record PasswordForm(@NotBlank @Size(max = 72) String currentPassword, String password, String confirmPassword) {
    }
}
