package com.familytree.tree;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TreeMemberRepository extends JpaRepository<TreeMember, Long> {
    Optional<TreeMember> findByTreeIdAndUserId(Long treeId, Long userId);

    List<TreeMember> findByUserId(Long userId);

    List<TreeMember> findByTreeId(Long treeId);

    long countByTreeIdAndRole(Long treeId, Role role);
}
