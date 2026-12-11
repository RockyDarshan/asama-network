package com.asama.network.repository;

import com.asama.network.domain.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    @Query("select c from Comment c join fetch c.author where c.post.id = :postId order by c.createdAt")
    List<Comment> findByPostIdWithAuthor(@Param("postId") UUID postId);

    boolean existsByPost_IdAndAuthor_Id(UUID postId, UUID authorId);
}
