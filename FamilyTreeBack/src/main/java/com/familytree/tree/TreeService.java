package com.familytree.tree;

import com.familytree.person.PersonRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class TreeService {

    private final FamilyTreeRepository trees;
    private final TreeMemberRepository members;
    private final PersonRepository persons;

    public TreeService(FamilyTreeRepository trees, TreeMemberRepository members, PersonRepository persons) {
        this.trees = trees;
        this.members = members;
        this.persons = persons;
    }

    @Transactional(readOnly = true)
    public List<TreeResponse> listFor(Long userId) {
        return members.findByUserId(userId).stream()
                .map(m -> trees.findById(m.getTreeId()).map(t -> response(t, m)).orElse(null))
                .filter(java.util.Objects::nonNull)
                .sorted(java.util.Comparator.comparing(TreeResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional
    public TreeResponse create(String name, Long userId) {
        FamilyTree tree = trees.save(new FamilyTree(name.trim()));
        TreeMember member = members.save(new TreeMember(tree.getId(), userId, Role.OWNER));
        return response(tree, member);
    }

    @Transactional
    public TreeResponse rename(Long treeId, String name, Long userId) {
        FamilyTree tree = get(treeId);
        tree.setName(name.trim());
        return response(tree, member(treeId, userId));
    }

    @Transactional
    public TreeResponse setSelf(Long treeId, Long userId, Long personId) {
        TreeMember member = member(treeId, userId);
        if (personId != null) {
            persons.findByIdAndDeletedAtIsNull(personId).filter(p -> p.getTreeId().equals(treeId))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Personne introuvable dans cet arbre"));
        }
        member.setSelfPersonId(personId);
        return response(get(treeId), member);
    }

    private TreeMember member(Long treeId, Long userId) {
        return members.findByTreeIdAndUserId(treeId, userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public void delete(Long treeId) {
        trees.delete(get(treeId));
    }

    public FamilyTree get(Long treeId) {
        return trees.findById(treeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private TreeResponse response(FamilyTree tree, TreeMember member) {
        return new TreeResponse(tree.getId(), tree.getName(), member.getRole(), tree.getShareMode(),
                persons.countByTreeIdAndDeletedAtIsNull(tree.getId()), member.getSelfPersonId());
    }
}
