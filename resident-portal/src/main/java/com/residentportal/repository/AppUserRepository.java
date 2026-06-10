package com.residentportal.repository;

import com.residentportal.model.AppUser;
import com.residentportal.model.RegistrationStatus;
import com.residentportal.model.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);

    Optional<AppUser> findByPersonalEmail(String personalEmail);

    boolean existsByUsername(String username);

    List<AppUser> findByStatus(RegistrationStatus status);

    List<AppUser> findAllByOrderByBuildingAscRoomNumberAsc();

    List<AppUser> findByRoleAndStatusOrderByBuildingAscRoomNumberAsc(Role role, RegistrationStatus status);

    List<AppUser> findByBuildingAndRoleAndStatusOrderByBuildingAscRoomNumberAsc(
            String building,
            Role role,
            RegistrationStatus status);
}
