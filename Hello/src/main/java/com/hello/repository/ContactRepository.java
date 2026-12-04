
package com.hello.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hello.entity.Contact;
import com.hello.entity.User;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    @Query("""
        SELECT c
        FROM Contact c
        JOIN FETCH c.contactUser
        WHERE c.owner = :owner
        ORDER BY c.createdAt DESC
        """)
    List<Contact> findByOwnerWithContactUserOrderByCreatedAtDesc(
            @Param("owner") User owner
    );

    Optional<Contact> findByOwnerAndContactUser(
            User owner, User contactUser
    );

    boolean existsByOwnerAndContactUser(
            User owner, User contactUser
    );
}
