package com.familytree.member;

import com.familytree.auth.AppUser;
import com.familytree.auth.AppUserRepository;
import com.familytree.mail.MailService;
import com.familytree.tree.FamilyTreeRepository;
import com.familytree.tree.Role;
import com.familytree.tree.TreeMember;
import com.familytree.tree.TreeMemberRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Service
public class MemberService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration INVITATION_TTL = Duration.ofDays(7);

    private final TreeMemberRepository members;
    private final TreeInvitationRepository invitations;
    private final AppUserRepository users;
    private final FamilyTreeRepository trees;
    private final MailService mail;
    private final String publicUrl;

    public MemberService(TreeMemberRepository members, TreeInvitationRepository invitations, AppUserRepository users,
                         FamilyTreeRepository trees, MailService mail, @Value("${app.public-url}") String publicUrl) {
        this.members = members;
        this.invitations = invitations;
        this.users = users;
        this.trees = trees;
        this.mail = mail;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public List<MemberDto> list(Long treeId) {
        return members.findByTreeId(treeId).stream()
                .map(m -> users.findById(m.getUserId())
                        .map(u -> new MemberDto(u.getId(), u.getEmail(), u.getDisplayName(), m.getRole()))
                        .orElse(null))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Transactional
    public void setRole(Long treeId, Long userId, Role role) {
        TreeMember member = members.findByTreeIdAndUserId(treeId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (member.getRole() == Role.OWNER && role != Role.OWNER) {
            ensureAnotherOwner(treeId);
        }
        member.setRole(role);
    }

    @Transactional
    public void remove(Long treeId, Long userId) {
        TreeMember member = members.findByTreeIdAndUserId(treeId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (member.getRole() == Role.OWNER) {
            ensureAnotherOwner(treeId);
        }
        members.delete(member);
    }

    private void ensureAnotherOwner(Long treeId) {
        if (members.countByTreeIdAndRole(treeId, Role.OWNER) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "L'arbre doit conserver au moins un propriétaire");
        }
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> pending(Long treeId) {
        return invitations.findByTreeId(treeId).stream()
                .filter(i -> i.getExpiresAt().isAfter(Instant.now()))
                .map(this::dto).toList();
    }

    @Transactional
    public InvitationDto invite(Long treeId, InvitationRequest req, String inviterName) {
        if (req.role() == Role.OWNER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Une invitation ne peut pas donner le rôle propriétaire");
        }
        String email = req.email().trim().toLowerCase();
        users.findByEmailIgnoreCase(email).flatMap(u -> members.findByTreeIdAndUserId(treeId, u.getId()))
                .ifPresent(m -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette personne est déjà membre de l'arbre");
                });
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TreeInvitation invitation = invitations.save(
                new TreeInvitation(treeId, email, req.role(), token, Instant.now().plus(INVITATION_TTL)));
        String treeName = trees.findById(treeId).map(t -> t.getName()).orElse("");
        mail.send(email, "Invitation à l'arbre « " + treeName + " »",
                inviterName + " vous invite à rejoindre l'arbre généalogique « " + treeName + " ».\n\n"
                        + "Ouvrez ce lien (valable 7 jours) avec le compte associé à cette adresse e-mail :\n"
                        + link(token));
        return dto(invitation);
    }

    @Transactional
    public void cancel(Long treeId, Long invitationId) {
        invitations.findById(invitationId).filter(i -> i.getTreeId().equals(treeId)).ifPresent(invitations::delete);
    }

    @Transactional(readOnly = true)
    public InvitationPreview preview(String token) {
        TreeInvitation invitation = valid(token);
        String treeName = trees.findById(invitation.getTreeId()).map(t -> t.getName()).orElse("");
        return new InvitationPreview(treeName, mask(invitation.getEmail()), invitation.getRole());
    }

    @Transactional
    public Long accept(String token, AppUser user) {
        TreeInvitation invitation = valid(token);
        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette invitation est destinée à une autre adresse e-mail");
        }
        TreeMember existing = members.findByTreeIdAndUserId(invitation.getTreeId(), user.getId()).orElse(null);
        if (existing == null) {
            members.save(new TreeMember(invitation.getTreeId(), user.getId(), invitation.getRole()));
        } else if (existing.getRole() != Role.OWNER && invitation.getRole().atLeast(existing.getRole())) {
            existing.setRole(invitation.getRole());
        }
        invitations.delete(invitation);
        return invitation.getTreeId();
    }

    private TreeInvitation valid(String token) {
        return invitations.findByToken(token)
                .filter(i -> i.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation invalide ou expirée"));
    }

    private InvitationDto dto(TreeInvitation i) {
        return new InvitationDto(i.getId(), i.getEmail(), i.getRole(), i.getExpiresAt(), link(i.getToken()));
    }

    private String link(String token) {
        return publicUrl + "/invite/" + token;
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1 ? email : email.charAt(0) + "***" + email.substring(at);
    }
}
