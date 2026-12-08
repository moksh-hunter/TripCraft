package com.tripcraft.account;

import java.nio.charset.StandardCharsets;

final class PasswordRules {
    private PasswordRules() {
    }

    static boolean fitsBcrypt(String password) {
        return password != null && password.length() <= 72 && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    static boolean acceptable(String password) {
        return fitsBcrypt(password) && password.codePointCount(0, password.length()) >= 12 && !password.isBlank();
    }
}
