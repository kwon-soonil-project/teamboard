package com.teamboard.domain.team;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.team.InvitationDtos.AcceptResponse;
import com.teamboard.domain.team.InvitationDtos.CreateInvitationRequest;
import com.teamboard.domain.team.InvitationDtos.InvitationPreview;
import com.teamboard.domain.team.InvitationDtos.InvitationResponse;
import com.teamboard.domain.team.InvitationDtos.MyInvitation;
import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;

@RestController
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/api/v1/teams/{teamId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse create(@PathVariable Long teamId, @Valid @RequestBody CreateInvitationRequest request) {
        return invitationService.create(teamId, CurrentUser.id(), request);
    }

    @GetMapping("/api/v1/teams/{teamId}/invitations")
    public List<InvitationResponse> pending(@PathVariable Long teamId) {
        return invitationService.pending(teamId, CurrentUser.id());
    }

    @DeleteMapping("/api/v1/teams/{teamId}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable Long teamId, @PathVariable Long invitationId) {
        invitationService.revoke(teamId, CurrentUser.id(), invitationId);
    }

    @GetMapping("/api/v1/invitations/me")
    public List<MyInvitation> myInvitations() {
        return invitationService.myInvitations(CurrentUser.id());
    }

    @GetMapping("/api/v1/invitations/{token}")
    public InvitationPreview preview(@PathVariable String token) {
        return invitationService.preview(token, CurrentUser.id());
    }

    @PostMapping("/api/v1/invitations/{token}/accept")
    public AcceptResponse accept(@PathVariable String token) {
        return invitationService.accept(token, CurrentUser.id());
    }
}
