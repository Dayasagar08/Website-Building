package com.residentportal.repository;

import com.residentportal.model.MaintenancePhoto;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenancePhotoRepository extends JpaRepository<MaintenancePhoto, Long> {
    @EntityGraph(attributePaths = {"request", "request.createdBy"})
    Optional<MaintenancePhoto> findWithRequestById(Long id);
}
