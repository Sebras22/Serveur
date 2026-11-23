package com.familytree.comment;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PersonCommentRepository extends JpaRepository<PersonComment, Long> {
    List<PersonComment> findByPersonIdOrderByCreatedAtAsc(Long personId);

    List<PersonComment> findByTreeId(Long treeId);
}
