package com.residentportal.repository;

import com.residentportal.model.RentalUnit;
import com.residentportal.model.UnitStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RentalUnitRepository extends JpaRepository<RentalUnit, Long> {
    boolean existsByBuildingAndRoomNumber(String building, String roomNumber);

    long countByStatus(UnitStatus status);

    List<RentalUnit> findAllByOrderByBuildingAscRoomNumberAsc();
}
