package com.familytree.person;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PersonRepository extends JpaRepository<Person, Long> {
    Optional<Person> findByIdAndDeletedAtIsNull(Long id);

    Page<Person> findByTreeIdAndDeletedAtIsNull(Long treeId, Pageable pageable);

    List<Person> findByTreeIdAndDeletedAtIsNull(Long treeId);

    List<Person> findByTreeIdAndDeletedAtIsNotNull(Long treeId);

    List<Person> findByTreeIdAndIdInAndDeletedAtIsNull(Long treeId, Collection<Long> ids);

    long countByTreeIdAndDeletedAtIsNull(Long treeId);

    @Query("select p from Person p where p.treeId = :treeId and p.deletedAt is null and ("
            + "lower(concat(p.firstName, ' ', p.lastName)) like :q "
            + "or lower(concat(p.lastName, ' ', p.firstName)) like :q "
            + "or lower(p.birthPlace) like :q or lower(p.deathPlace) like :q "
            + "or cast(p.birth.year as string) like :q) "
            + "order by p.lastName, p.firstName")
    List<Person> search(@Param("treeId") Long treeId, @Param("q") String q, Pageable pageable);
}
