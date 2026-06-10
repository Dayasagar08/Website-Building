package com.residentportal.repository;

import com.residentportal.model.AppUser;
import com.residentportal.model.MaintenanceRequest;
import com.residentportal.model.RequestStatus;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {
    @EntityGraph(attributePaths = {"photos", "createdBy"})
    List<MaintenanceRequest> findByCreatedByOrderByCreatedAtDesc(AppUser createdBy);

    @EntityGraph(attributePaths = {"photos", "createdBy"})
    List<MaintenanceRequest> findByBuildingOrderByCreatedAtDesc(String building);

    @EntityGraph(attributePaths = {"photos", "createdBy"})
    List<MaintenanceRequest> findAllByOrderByBuildingAscCreatedAtDesc();

    long countByStatus(RequestStatus status);
}
