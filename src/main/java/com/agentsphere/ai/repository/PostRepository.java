
package com.agentsphere.ai.repository;

import com.agentsphere.ai.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface PostRepository extends JpaRepository<Post, UUID> {

    Page<Post> findByActiveTrueOrderByCreatedAtDesc(
            Pageable pageable);

    Page<Post> findByAuthor_IdAndActiveTrue(
            UUID authorId, Pageable pageable);

    Page<Post> findByCategoryIgnoreCaseAndActiveTrue(
            String category, Pageable pageable);
}
