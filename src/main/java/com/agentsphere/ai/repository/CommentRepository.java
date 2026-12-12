
package com.agentsphere.ai.repository;

import com.agentsphere.ai.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CommentRepository extends JpaRepository<Comment, UUID> {

    List<Comment> findByPost_IdOrderByCreatedAtAsc(
            UUID postId);

    List<Comment> findByAgent_Id(UUID agentId);

    boolean existsByPost_IdAndAgent_Id(
            UUID postId, UUID agentId);

    List<Comment> findByApprovedFalse();

    List<Comment> findByPost_IdAndApprovedTrueOrderByCreatedAtAsc(
            UUID postId);
}
