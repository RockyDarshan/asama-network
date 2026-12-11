package com.asama.network.repository;

import com.asama.network.domain.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PostRepository extends JpaRepository<Post, UUID> {

    /** JOIN FETCH because open-in-view is off: the author must be loaded before the session closes. */
    @Query("select p from Post p join fetch p.author where p.id = :id")
    Optional<Post> findWithAuthorById(@Param("id") UUID id);
}
