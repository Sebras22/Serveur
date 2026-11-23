package com.familytree.comment;

import com.familytree.auth.AppUser;
import com.familytree.auth.AppUserRepository;
import com.familytree.tree.Role;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CommentService {

    private final PersonCommentRepository comments;
    private final AppUserRepository users;

    public CommentService(PersonCommentRepository comments, AppUserRepository users) {
        this.comments = comments;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<CommentDto> list(Long personId, Long currentUserId) {
        Map<Long, String> names = new HashMap<>();
        return comments.findByPersonIdOrderByCreatedAtAsc(personId).stream()
                .map(c -> dto(c, currentUserId, names)).toList();
    }

    @Transactional
    public CommentDto add(Long treeId, Long personId, Long userId, String content) {
        PersonComment comment = comments.save(new PersonComment(treeId, personId, userId, content.trim()));
        return dto(comment, userId, new HashMap<>());
    }

    @Transactional
    public void delete(Long personId, Long commentId, Long userId, Role role) {
        PersonComment comment = comments.findById(commentId).filter(c -> c.getPersonId().equals(personId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!userId.equals(comment.getAuthorId()) && role != Role.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seul l'auteur ou le propriétaire peut supprimer");
        }
        comments.delete(comment);
    }

    private CommentDto dto(PersonComment c, Long currentUserId, Map<Long, String> names) {
        String author = c.getAuthorId() == null ? null
                : names.computeIfAbsent(c.getAuthorId(), id -> users.findById(id).map(AppUser::getDisplayName).orElse(null));
        return new CommentDto(c.getId(), c.getPersonId(), author, c.getAuthorId() != null && c.getAuthorId().equals(currentUserId),
                c.getContent(), c.getCreatedAt());
    }
}
