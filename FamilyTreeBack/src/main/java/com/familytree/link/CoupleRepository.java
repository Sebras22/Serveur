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

public interface CoupleRepository extends JpaRepository<Couple, Long> {
    List<Couple> findByTreeId(Long treeId);

    @Query("select c from Couple c where c.person1Id = :id or c.person2Id = :id")
    List<Couple> findByPerson(@Param("id") Long id);

    @Query("select c from Couple c where c.treeId = :treeId "
            + "and c.person1Id in (select p.id from Person p where p.treeId = :treeId and p.deletedAt is null) "
            + "and c.person2Id in (select p.id from Person p where p.treeId = :treeId and p.deletedAt is null)")
    List<Couple> findLive(@Param("treeId") Long treeId);
}
