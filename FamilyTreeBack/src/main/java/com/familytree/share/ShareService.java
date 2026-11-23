package com.familytree.share;

import com.familytree.auth.AttemptLimiter;
import com.familytree.link.LinkService;
import com.familytree.person.Person;
import com.familytree.person.PersonRepository;
import com.familytree.person.PersonService;
import com.familytree.tree.FamilyTree;
import com.familytree.tree.FamilyTreeRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

@Service
public class ShareService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyTreeRepository trees;
    private final PersonRepository persons;
    private final PersonService personService;
    private final LinkService linkService;
    private final PasswordEncoder encoder;
    private final AttemptLimiter limiter;
    private final String publicUrl;
    private final String brand;

    public ShareService(FamilyTreeRepository trees, PersonRepository persons, PersonService personService,
                        LinkService linkService, PasswordEncoder encoder,
                        AttemptLimiter limiter, @Value("${app.public-url}") String publicUrl,
                        @Value("${app.brand-name}") String brand) {
        this.trees = trees;
        this.persons = persons;
        this.personService = personService;
        this.linkService = linkService;
        this.encoder = encoder;
        this.limiter = limiter;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
        this.brand = brand;
    }

    public record Preview(boolean found, String title, String description) {
    }

    @Transactional(readOnly = true)
    public Preview preview(String token) {
        FamilyTree tree = trees.findByShareToken(token).filter(t -> t.getShareMode() != ShareMode.NONE).orElse(null);
        if (tree == null) {
            return new Preview(false, brand, "Arbre généalogique");
        }
        if (tree.getShareMode() == ShareMode.PASSWORD) {
            return new Preview(true, brand + " — arbre protégé", "Un arbre généalogique partagé avec vous. Un mot de passe est nécessaire.");
        }
        long count = persons.countByTreeIdAndDeletedAtIsNull(tree.getId());
        return new Preview(true, tree.getName() + " — " + brand,
                "Découvrez l'arbre généalogique « " + tree.getName() + " » : " + count + " personne(s) à explorer.");
    }

    @Transactional(readOnly = true)
    public ShareResponse get(FamilyTree tree) {
        return response(tree);
    }

    @Transactional
    public ShareResponse configure(FamilyTree tree, ShareRequest req) {
        tree.setShareMode(req.mode());
        if (req.mode() != ShareMode.NONE && tree.getShareToken() == null) {
            tree.setShareToken(newToken());
        }
        if (req.mode() == ShareMode.PASSWORD) {
            if (req.password() != null && !req.password().isBlank()) {
                tree.setSharePasswordHash(encoder.encode(req.password()));
            } else if (tree.getSharePasswordHash() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un mot de passe est requis");
            }
        } else {
            tree.setSharePasswordHash(null);
        }
        return response(trees.save(tree));
    }

    @Transactional
    public ShareResponse regenerate(FamilyTree tree) {
        tree.setShareToken(newToken());
        return response(trees.save(tree));
    }

    @Transactional(readOnly = true)
    public SharedTree view(String token, String password, String ip) {
        FamilyTree tree = authorize(token, password, ip);
        List<Person> live = persons.findByTreeIdAndDeletedAtIsNull(tree.getId());
        return new SharedTree(tree.getName(), false, personService.toResponses(live, true),
                linkService.links(tree.getId()));
    }

    private FamilyTree authorize(String token, String password, String ip) {
        FamilyTree tree = trees.findByShareToken(token)
                .filter(t -> t.getShareMode() != ShareMode.NONE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lien de partage invalide"));
        if (tree.getShareMode() == ShareMode.PASSWORD) {
            if (password == null || password.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "PASSWORD_REQUIRED");
            }
            String key = "share|" + ip + "|" + token;
            limiter.check(key);
            if (!encoder.matches(password, tree.getSharePasswordHash())) {
                limiter.failure(key);
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Mot de passe incorrect");
            }
            limiter.success(key);
        }
        return tree;
    }

    private ShareResponse response(FamilyTree tree) {
        String token = tree.getShareToken();
        return new ShareResponse(tree.getShareMode(), token,
                token == null || tree.getShareMode() == ShareMode.NONE ? null : publicUrl + "/s/" + token);
    }

    private static String newToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
