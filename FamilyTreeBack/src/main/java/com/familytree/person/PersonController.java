package com.familytree.person;

import com.familytree.auth.CurrentUser;
import com.familytree.comment.CommentDto;
import com.familytree.comment.CommentRequest;
import com.familytree.comment.CommentService;
import com.familytree.tree.Role;
import com.familytree.tree.TreeAccessService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/persons")
public class PersonController {

    private final TreeAccessService access;
    private final PersonService persons;
    private final CommentService comments;

    public PersonController(TreeAccessService access, PersonService persons, CommentService comments) {
        this.access = access;
        this.persons = persons;
        this.comments = comments;
    }

    @GetMapping("/{id}")
    public PersonResponse get(@PathVariable Long id) {
        Person person = access.livePerson(id, Role.VIEWER);
        return persons.toResponses(List.of(person), false).get(0);
    }

    @PutMapping("/{id}")
    public PersonResponse update(@PathVariable Long id, @Valid @RequestBody PersonRequest req) {
        return persons.update(access.livePerson(id, Role.EDITOR), req, CurrentUser.id());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        persons.softDelete(access.livePerson(id, Role.EDITOR), CurrentUser.id());
    }

    @PostMapping("/{id}/restore")
    public PersonResponse restore(@PathVariable Long id) {
        return persons.restore(access.person(id, Role.EDITOR), CurrentUser.id());
    }

    @DeleteMapping("/{id}/purge")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void purge(@PathVariable Long id) {
        persons.purge(access.person(id, Role.OWNER), CurrentUser.id());
    }

    @PostMapping("/{keepId}/merge/{removeId}")
    public PersonResponse merge(@PathVariable Long keepId, @PathVariable Long removeId) {
        Person keep = access.livePerson(keepId, Role.EDITOR);
        Person remove = access.livePerson(removeId, Role.EDITOR);
        return persons.merge(keep, remove, CurrentUser.id());
    }

    @GetMapping("/{id}/comments")
    public List<CommentDto> comments(@PathVariable Long id) {
        access.livePerson(id, Role.VIEWER);
        return comments.list(id, CurrentUser.id());
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto addComment(@PathVariable Long id, @Valid @RequestBody CommentRequest req) {
        Person person = access.livePerson(id, Role.EDITOR);
        return comments.add(person.getTreeId(), id, CurrentUser.id(), req.content());
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@PathVariable Long id, @PathVariable Long commentId) {
        Person person = access.livePerson(id, Role.EDITOR);
        Role role = access.require(person.getTreeId(), Role.EDITOR);
        comments.delete(id, commentId, CurrentUser.id(), role);
    }
}
