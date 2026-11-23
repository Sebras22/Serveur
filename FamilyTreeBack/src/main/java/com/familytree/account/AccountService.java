package com.familytree.account;

import com.familytree.auth.AppUser;
import com.familytree.auth.AppUserRepository;
import com.familytree.auth.AuthService;
import com.familytree.auth.RefreshTokenRepository;
import com.familytree.auth.UserDto;
import com.familytree.comment.PersonCommentRepository;
import com.familytree.history.HistoryEntryRepository;
import com.familytree.link.LinkService;
import com.familytree.person.PersonService;
import com.familytree.tree.FamilyTree;
import com.familytree.tree.FamilyTreeRepository;
import com.familytree.tree.Role;
import com.familytree.tree.TreeMember;
import com.familytree.tree.TreeMemberRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AccountService {

    private final AppUserRepository users;
    private final TreeMemberRepository members;
    private final FamilyTreeRepository trees;
    private final RefreshTokenRepository refreshTokens;
    private final HistoryEntryRepository history;
    private final PersonCommentRepository comments;
    private final PersonService personService;
    private final LinkService linkService;
    private final PasswordEncoder encoder;

    public AccountService(AppUserRepository users, TreeMemberRepository members, FamilyTreeRepository trees,
                          RefreshTokenRepository refreshTokens, HistoryEntryRepository history,
                          PersonCommentRepository comments, PersonService personService, LinkService linkService,
                          PasswordEncoder encoder) {
        this.users = users;
        this.members = members;
        this.trees = trees;
        this.refreshTokens = refreshTokens;
        this.history = history;
        this.comments = comments;
        this.personService = personService;
        this.linkService = linkService;
        this.encoder = encoder;
    }

    public AppUser get(Long userId) {
        return users.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @Transactional
    public UserDto updateProfile(Long userId, ProfileRequest req) {
        AppUser user = get(userId);
        user.setDisplayName(req.displayName().trim());
        user.setLocale(AuthService.normalizeLocale(req.locale()));
        return UserDto.from(user);
    }

    @Transactional
    public void changePassword(Long userId, PasswordRequest req) {
        AppUser user = get(userId);
        if (user.getPasswordHash() != null
                && (req.currentPassword() == null || !encoder.matches(req.currentPassword(), user.getPasswordHash()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Mot de passe actuel incorrect");
        }
        user.setPasswordHash(encoder.encode(req.newPassword()));
        refreshTokens.deleteByUserId(userId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> export(Long userId) {
        AppUser user = get(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("id", user.getId());
        account.put("email", user.getEmail());
        account.put("displayName", user.getDisplayName());
        account.put("locale", user.getLocale());
        account.put("consentAt", user.getConsentAt());
        account.put("createdAt", user.getCreatedAt());
        out.put("account", account);

        List<Object> treeData = new ArrayList<>();
        for (TreeMember m : members.findByUserId(userId)) {
            FamilyTree tree = trees.findById(m.getTreeId()).orElse(null);
            if (tree == null) {
                continue;
            }
            Map<String, Object> t = new LinkedHashMap<>();
            t.put("id", tree.getId());
            t.put("name", tree.getName());
            t.put("role", m.getRole());
            if (m.getRole() == Role.OWNER) {
                t.put("persons", personService.listAll(tree.getId(), false));
                t.put("links", linkService.links(tree.getId()));
                t.put("trash", personService.trash(tree.getId()));
            }
            treeData.add(t);
        }
        out.put("trees", treeData);
        out.put("comments", comments.findAll().stream().filter(c -> userId.equals(c.getAuthorId()))
                .map(c -> Map.of("treeId", c.getTreeId(), "personId", c.getPersonId(),
                        "content", c.getContent(), "createdAt", c.getCreatedAt()))
                .toList());
        return out;
    }

    @Transactional
    public void delete(Long userId) {
        AppUser user = get(userId);
        for (TreeMember m : members.findByUserId(userId)) {
            if (m.getRole() == Role.OWNER && members.countByTreeIdAndRole(m.getTreeId(), Role.OWNER) <= 1) {
                trees.deleteById(m.getTreeId());
            } else {
                members.delete(m);
            }
        }
        history.findByUserId(userId).forEach(h -> h.anonymize());
        refreshTokens.deleteByUserId(userId);
        users.delete(user);
    }
}
