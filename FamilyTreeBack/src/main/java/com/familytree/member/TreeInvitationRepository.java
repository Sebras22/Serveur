package com.familytree.member;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TreeInvitationRepository extends JpaRepository<TreeInvitation, Long> {
    Optional<TreeInvitation> findByToken(String token);

    List<TreeInvitation> findByTreeId(Long treeId);
}
