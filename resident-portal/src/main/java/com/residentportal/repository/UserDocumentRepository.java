package com.residentportal.repository;

import com.residentportal.model.UserDocument;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserDocumentRepository extends JpaRepository<UserDocument, Long> {
    @EntityGraph(attributePaths = "user")
    List<UserDocument> findByUserIdOrderByDocumentNameAsc(Long userId);

    @EntityGraph(attributePaths = "user")
    List<UserDocument> findAllByOrderByUserBuildingAscUserRoomNumberAscDocumentNameAsc();
}
