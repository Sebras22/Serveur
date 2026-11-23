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

public interface PersonRelationRepository extends JpaRepository<PersonRelation, Long> {
    List<PersonRelation> findByTreeId(Long treeId);

    @Query("select r from PersonRelation r where r.personId = :id or r.relatedId = :id")
    List<PersonRelation> findByPerson(@Param("id") Long id);

    @Query("select r from PersonRelation r where r.treeId = :treeId "
            + "and r.personId in (select p.id from Person p where p.treeId = :treeId and p.deletedAt is null) "
            + "and r.relatedId in (select p.id from Person p where p.treeId = :treeId and p.deletedAt is null)")
    List<PersonRelation> findLive(@Param("treeId") Long treeId);
}
