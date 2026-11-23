package com.familytree.link;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParentChildRepository extends JpaRepository<ParentChild, Long> {
    List<ParentChild> findByChildId(Long childId);

    List<ParentChild> findByParentId(Long parentId);

    List<ParentChild> findByTreeId(Long treeId);

    Optional<ParentChild> findByParentIdAndChildId(Long parentId, Long childId);

    @Query("select pc from ParentChild pc where pc.treeId = :treeId "
            + "and pc.parentId in (select p.id from Person p where p.treeId = :treeId and p.deletedAt is null) "
            + "and pc.childId in (select p.id from Person p where p.treeId = :treeId and p.deletedAt is null)")
    List<ParentChild> findLive(@Param("treeId") Long treeId);

    @Query("select distinct pc.childId from ParentChild pc where pc.childId in :ids "
            + "and pc.parentId in (select p.id from Person p where p.deletedAt is not null)")
    List<Long> childrenWithDeletedParent(@Param("ids") Collection<Long> ids);

    @Query("select distinct pc.childId from ParentChild pc where pc.childId in :ids "
            + "and pc.parentId in (select p.id from Person p where p.deletedAt is null)")
    List<Long> childrenWithLiveParent(@Param("ids") Collection<Long> ids);
}
