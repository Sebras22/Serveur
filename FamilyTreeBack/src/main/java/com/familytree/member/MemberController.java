package com.familytree.member;

import com.familytree.account.AccountService;
import com.familytree.auth.AppUser;
import com.familytree.auth.CurrentUser;
import com.familytree.share.ShareRequest;
import com.familytree.share.ShareResponse;
import com.familytree.share.ShareService;
import com.familytree.tree.Role;
import com.familytree.tree.TreeAccessService;
import com.familytree.tree.TreeService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MemberController {

    private final TreeAccessService access;
    private final TreeService trees;
    private final ShareService shares;
    private final MemberService members;
    private final AccountService accounts;

    public MemberController(TreeAccessService access, TreeService trees, ShareService shares, MemberService members,
                            AccountService accounts) {
        this.access = access;
        this.trees = trees;
        this.shares = shares;
        this.members = members;
        this.accounts = accounts;
    }

    @GetMapping("/trees/{id}/share")
    public ShareResponse share(@PathVariable Long id) {
        access.require(id, Role.OWNER);
        return shares.get(trees.get(id));
    }

    @PutMapping("/trees/{id}/share")
    public ShareResponse configureShare(@PathVariable Long id, @Valid @RequestBody ShareRequest req) {
        access.require(id, Role.OWNER);
        return shares.configure(trees.get(id), req);
    }

    @PostMapping("/trees/{id}/share/regenerate")
    public ShareResponse regenerateShare(@PathVariable Long id) {
        access.require(id, Role.OWNER);
        return shares.regenerate(trees.get(id));
    }

    @GetMapping("/trees/{id}/members")
    public List<MemberDto> members(@PathVariable Long id) {
        access.require(id, Role.VIEWER);
        return members.list(id);
    }

    @PatchMapping("/trees/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setRole(@PathVariable Long id, @PathVariable Long userId, @Valid @RequestBody RoleRequest req) {
        access.require(id, Role.OWNER);
        members.setRole(id, userId, req.role());
    }

    @DeleteMapping("/trees/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long id, @PathVariable Long userId) {
        access.require(id, userId.equals(CurrentUser.id()) ? Role.VIEWER : Role.OWNER);
        members.remove(id, userId);
    }

    @GetMapping("/trees/{id}/invitations")
    public List<InvitationDto> invitations(@PathVariable Long id) {
        access.require(id, Role.OWNER);
        return members.pending(id);
    }

    @PostMapping("/trees/{id}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationDto invite(@PathVariable Long id, @Valid @RequestBody InvitationRequest req) {
        access.require(id, Role.OWNER);
        AppUser inviter = accounts.get(CurrentUser.id());
        return members.invite(id, req, inviter.getDisplayName());
    }

    @DeleteMapping("/trees/{id}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelInvitation(@PathVariable Long id, @PathVariable Long invitationId) {
        access.require(id, Role.OWNER);
        members.cancel(id, invitationId);
    }

    @GetMapping("/invitations/{token}/preview")
    public InvitationPreview preview(@PathVariable String token) {
        return members.preview(token);
    }

    @PostMapping("/invitations/{token}/accept")
    public Map<String, Long> accept(@PathVariable String token) {
        return Map.of("treeId", members.accept(token, accounts.get(CurrentUser.id())));
    }
}
