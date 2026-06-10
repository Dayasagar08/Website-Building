package com.residentportal.repository;

import com.residentportal.model.AppUser;
import com.residentportal.model.Lease;
import com.residentportal.model.LeaseStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaseRepository extends JpaRepository<Lease, Long> {
    @EntityGraph(attributePaths = {"tenant", "unit"})
    Optional<Lease> findByTenantAndStatus(AppUser tenant, LeaseStatus status);

    @EntityGraph(attributePaths = {"tenant", "unit"})
    List<Lease> findByStatusOrderByUnitBuildingAscUnitRoomNumberAsc(LeaseStatus status);
}
