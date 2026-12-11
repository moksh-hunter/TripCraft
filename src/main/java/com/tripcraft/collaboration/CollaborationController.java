package com.tripcraft.collaboration;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.trip.TripPersistence;
import com.tripcraft.trip.TripScope;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile({"mysql", "mysql-test"})
class CollaborationController {
    private final CollaborationService groups;
    private final TripPersistence trips;

    CollaborationController(CollaborationService groups, TripPersistence trips) {
        this.groups = groups;
        this.trips = trips;
    }

    @GetMapping("/trips/shared")
    String shared(@AuthenticationPrincipal AccountPrincipal actor, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("trips", groups.shared(actor.accountId(), page));
        model.addAttribute("page", Math.clamp(page, 0, 1000));
        return "collaboration/shared";
    }

    @GetMapping("/trips/{trip}/group")
    String group(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, Model model) {
        var view = trips.detail(actor.accountId(), trip);
        model.addAttribute("trip", view);
        model.addAttribute("members", groups.members(actor.accountId(), trip));
        model.addAttribute("actorId", actor.accountId());
        if (view.isOwner()) model.addAttribute("invitations", groups.outgoing(actor.accountId(), trip));
        return "collaboration/group";
    }

    @GetMapping("/group-invitations")
    String inbox(@AuthenticationPrincipal AccountPrincipal actor, Model model) {
        model.addAttribute("invitations", groups.incoming(actor.accountId()));
        return "collaboration/invitations";
    }

    @PostMapping("/trips/{trip}/group/invitations")
    String invite(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
                  @RequestParam String email, @RequestParam TripScope.Role role, RedirectAttributes feedback) {
        try {
            feedback.addFlashAttribute("inviteToken", groups.invite(actor.accountId(), trip, email, role));
            feedback.addFlashAttribute("notice", "Invitation created. Share the link with your intended recipient.");
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
        }
        return groupRedirect(trip);
    }

    @PostMapping("/trips/{trip}/group/invitations/{id}/revoke")
    String revoke(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, @PathVariable long id,
                  RedirectAttributes feedback) {
        groups.revoke(actor.accountId(), trip, id);
        feedback.addFlashAttribute("notice", "Invitation revoked.");
        return groupRedirect(trip);
    }

    @PostMapping("/group-invitations/{id}/respond")
    String respond(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam boolean accept,
                   RedirectAttributes feedback) {
        return respondTo(() -> groups.respond(actor.accountId(), id, accept), accept, feedback);
    }

    @PostMapping("/group-invitations/link")
    String link(@AuthenticationPrincipal AccountPrincipal actor, @RequestParam String token, @RequestParam boolean accept,
                RedirectAttributes feedback) {
        return respondTo(() -> groups.respondLink(actor.accountId(), token, accept), accept, feedback);
    }

    private static String respondTo(java.util.function.LongSupplier response, boolean accept, RedirectAttributes feedback) {
        try {
            long trip = response.getAsLong();
            feedback.addFlashAttribute("notice", accept ? "Invitation accepted." : "Invitation declined.");
            return accept ? groupRedirect(trip) : "redirect:/group-invitations";
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
            return "redirect:/group-invitations";
        }
    }

    @PostMapping("/trips/{trip}/group/members/{member}")
    String change(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, @PathVariable long member,
                  @RequestParam long version, @RequestParam(required = false) TripScope.Role role,
                  @RequestParam(defaultValue = "false") boolean remove, RedirectAttributes feedback) {
        try {
            groups.change(actor.accountId(), trip, member, version, role, remove);
            feedback.addFlashAttribute("notice", remove ? "Member removed." : "Member role updated.");
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
        }
        return groupRedirect(trip);
    }

    @PostMapping("/trips/{trip}/group/leave")
    String leave(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
                 @RequestParam long version, RedirectAttributes feedback) {
        groups.leave(actor.accountId(), trip, version);
        feedback.addFlashAttribute("notice", "You left the shared trip.");
        return "redirect:/trips/shared";
    }

    private static String groupRedirect(long id) {
        return "redirect:/trips/" + id + "/group";
    }
}
