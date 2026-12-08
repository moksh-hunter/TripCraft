package com.tripcraft.account;

import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
public class AccountService {
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwords;

    AccountService(UserAccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    @Transactional
    void register(String name, String email, String password) {
        if (!PasswordRules.acceptable(password)) {
            throw new IllegalArgumentException("Password violates the account policy");
        }
        accounts.save(new UserAccount(email, passwords.encode(password), name));
    }

    @Transactional(readOnly = true)
    public ProfileView profile(long actor) {
        UserAccount account = account(actor);
        return new ProfileView(account.getDisplayName(), account.getNormalizedEmail(), account.getCreatedAt());
    }

    @Transactional
    void rename(long actor, String name) {
        account(actor).rename(name);
    }

    @Transactional
    boolean changePassword(long actor, String current, String replacement) {
        UserAccount account = account(actor);
        if (!PasswordRules.fitsBcrypt(current) || !PasswordRules.acceptable(replacement)
                || !passwords.matches(current, account.passwordHash())) {
            return false;
        }
        account.changePasswordHash(passwords.encode(replacement));
        return true;
    }

    private UserAccount account(long actor) {
        return accounts.findById(actor).orElseThrow(() -> new IllegalStateException("Account is unavailable"));
    }

    public record ProfileView(String name, String email, Instant createdAt) {
    }
}
