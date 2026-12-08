package com.tripcraft.account;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
@Profile({"mysql", "mysql-test"})
class WorkspaceNavigation {
    @ModelAttribute("workspaceAvailable")
    boolean available() { return true; }

    @ModelAttribute("workspaceSignedIn")
    boolean signedIn(@AuthenticationPrincipal AccountPrincipal actor) { return actor != null; }
}
