package com.familytree.tree;

import com.familytree.auth.CurrentUser;
import com.familytree.person.Person;
import com.familytree.person.PersonRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TreeAccessService {

    private final TreeMemberRepository members;
    private final PersonRepository persons;

    public TreeAccessService(TreeMemberRepository members, PersonRepository persons) {
        this.members = members;
        this.persons = persons;
    }

    public Role require(Long treeId, Role minimum) {
        Role role = members.findByTreeIdAndUserId(treeId, CurrentUser.id())
                .map(TreeMember::getRole)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Arbre introuvable"));
        if (!role.atLeast(minimum)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Droits insuffisants");
        }
        return role;
    }

    public Person person(Long personId, Role minimum) {
        Person person = persons.findById(personId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personne introuvable"));
        require(person.getTreeId(), minimum);
        return person;
    }

    public Person livePerson(Long personId, Role minimum) {
        Person person = person(personId, minimum);
        if (person.getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Personne introuvable");
        }
        return person;
    }
}
