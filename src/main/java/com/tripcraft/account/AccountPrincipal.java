package com.tripcraft.account;

import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

public final class AccountPrincipal extends User {
    private final long accountId;

    AccountPrincipal(UserAccount account) {
        super(account.getNormalizedEmail(), account.passwordHash(), AuthorityUtils.createAuthorityList("ROLE_USER"));
        this.accountId = account.getId();
    }

    public long accountId() {
        return accountId;
    }
}
