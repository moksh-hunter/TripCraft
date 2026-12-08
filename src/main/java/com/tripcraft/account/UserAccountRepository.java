package com.tripcraft.account;

import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface UserAccountRepository extends Repository<UserAccount, Long> {
    UserAccount save(UserAccount account);

    Optional<UserAccount> findById(long id);

    Optional<UserAccount> findByNormalizedEmail(String normalizedEmail);
}
