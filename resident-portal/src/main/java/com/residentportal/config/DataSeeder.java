package com.residentportal.config;

import com.residentportal.model.AppUser;
import com.residentportal.model.Lease;
import com.residentportal.model.LeaseStatus;
import com.residentportal.model.PaymentMethod;
import com.residentportal.model.PaymentTransaction;
import com.residentportal.model.RegistrationStatus;
import com.residentportal.model.RentalUnit;
import com.residentportal.model.Role;
import com.residentportal.model.TransactionStatus;
import com.residentportal.model.UnitStatus;
import com.residentportal.repository.AppUserRepository;
import com.residentportal.repository.LeaseRepository;
import com.residentportal.repository.PaymentTransactionRepository;
import com.residentportal.repository.RentalUnitRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataSeeder {
    @Bean
    CommandLineRunner seedAdmin(
            AppUserRepository userRepository,
            RentalUnitRepository unitRepository,
            LeaseRepository leaseRepository,
            PaymentTransactionRepository transactionRepository,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            @Value("${spring.profiles.active:}") String activeProfile) {
        return args -> {
            allowNewEnumValues(jdbcTemplate);
            if (!userRepository.existsByUsername("admin")) {
                AppUser admin = new AppUser();
                admin.setUsername("admin");
                admin.setPassword(passwordEncoder.encode("admin123"));
                admin.setRole(Role.ADMIN);
                admin.setStatus(RegistrationStatus.ACTIVE);
                admin.setName("Admin");
                admin.setRoomNumber("Office");
                admin.setBuilding("Management");
                admin.setPhoneNumber("9999999999");
                userRepository.save(admin);
            }
            seedOwner(userRepository, passwordEncoder, "ownerA", "A Block");
            seedOwner(userRepository, passwordEncoder, "ownerB", "B Block");
            seedOwner(userRepository, passwordEncoder, "ownerC", "C Block");
            seedOwner(userRepository, passwordEncoder, "ownerD", "D Block");
            if (!activeProfile.contains("prod")) {
                seedLocalRentalData(userRepository, unitRepository, leaseRepository, transactionRepository, passwordEncoder);
            }
        };
    }

    private void allowNewEnumValues(JdbcTemplate jdbcTemplate) {
        try {
            jdbcTemplate.execute("ALTER TABLE app_user ALTER COLUMN role VARCHAR(20)");
            jdbcTemplate.execute("ALTER TABLE app_user ALTER COLUMN status VARCHAR(40)");
            jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN IF NOT EXISTS two_factor_enabled BOOLEAN DEFAULT FALSE");
            jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN IF NOT EXISTS two_factor_secret VARCHAR(255)");
        } catch (RuntimeException ignored) {
            // Fresh test databases may already match the current schema.
        }
    }

    private void seedOwner(
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            String username,
            String building) {
        if (userRepository.existsByUsername(username)) {
            return;
        }

        AppUser owner = new AppUser();
        owner.setUsername(username);
        owner.setPassword(passwordEncoder.encode("owner123"));
        owner.setRole(Role.OWNER);
        owner.setStatus(RegistrationStatus.ACTIVE);
        owner.setName(building + " Owner");
        owner.setRoomNumber("Owner Office");
        owner.setBuilding(building);
        owner.setPhoneNumber("8888888888");
        userRepository.save(owner);
    }

    private void seedLocalRentalData(
            AppUserRepository userRepository,
            RentalUnitRepository unitRepository,
            LeaseRepository leaseRepository,
            PaymentTransactionRepository transactionRepository,
            PasswordEncoder passwordEncoder) {
        RentalUnit unit = seedUnit(unitRepository, "A Block", "101", 850, "18000", UnitStatus.OCCUPIED);
        seedUnit(unitRepository, "A Block", "102", 850, "18000", UnitStatus.VACANT);
        seedUnit(unitRepository, "B Block", "201", 920, "22000", UnitStatus.OCCUPIED);
        seedUnit(unitRepository, "C Block", "301", 760, "16000", UnitStatus.MAINTENANCE);

        AppUser tenant = userRepository.findByUsername("tenant101").orElseGet(() -> {
            AppUser user = new AppUser();
            user.setUsername("tenant101");
            user.setPassword(passwordEncoder.encode("tenant123"));
            user.setRole(Role.USER);
            user.setStatus(RegistrationStatus.ACTIVE);
            user.setName("Sample Tenant");
            user.setRoomNumber("101");
            user.setBuilding("A Block");
            user.setPhoneNumber("7777777777");
            user.setPersonalEmail("tenant101@example.com");
            return userRepository.save(user);
        });

        if (leaseRepository.findByTenantAndStatus(tenant, LeaseStatus.ACTIVE).isEmpty()) {
            Lease lease = new Lease();
            lease.setTenant(tenant);
            lease.setUnit(unit);
            lease.setStartDate(LocalDate.now().minusMonths(3));
            lease.setNextDueDate(LocalDate.now().withDayOfMonth(5));
            lease.setMonthlyRent(unit.getMonthlyRent());
            lease.setPendingBalance(unit.getMonthlyRent());
            lease.setEmergencyContactName("Emergency Contact");
            lease.setEmergencyContactPhone("6666666666");
            lease.setStatus(LeaseStatus.ACTIVE);
            leaseRepository.save(lease);

            PaymentTransaction paid = new PaymentTransaction();
            paid.setTenant(tenant);
            paid.setLease(lease);
            paid.setAmount(unit.getMonthlyRent());
            paid.setInvoiceDate(LocalDate.now().withDayOfMonth(1).minusMonths(1));
            paid.setPaidDate(LocalDate.now().minusDays(10));
            paid.setPaymentMethod(PaymentMethod.UPI);
            paid.setReferenceNumber("LOCAL-DEMO-PAID");
            paid.setStatus(TransactionStatus.PAID);
            transactionRepository.save(paid);

            PaymentTransaction pending = new PaymentTransaction();
            pending.setTenant(tenant);
            pending.setLease(lease);
            pending.setAmount(unit.getMonthlyRent());
            pending.setInvoiceDate(LocalDate.now().withDayOfMonth(1));
            pending.setPaymentMethod(PaymentMethod.GATEWAY);
            pending.setReferenceNumber("LOCAL-DEMO-PENDING");
            pending.setStatus(TransactionStatus.PENDING);
            transactionRepository.save(pending);
        }
    }

    private RentalUnit seedUnit(
            RentalUnitRepository unitRepository,
            String building,
            String roomNumber,
            int squareFeet,
            String rent,
            UnitStatus status) {
        return unitRepository.findAll().stream()
                .filter(unit -> unit.getBuilding().equals(building) && unit.getRoomNumber().equals(roomNumber))
                .findFirst()
                .orElseGet(() -> {
                    RentalUnit unit = new RentalUnit();
                    unit.setBuilding(building);
                    unit.setRoomNumber(roomNumber);
                    unit.setSquareFeet(squareFeet);
                    unit.setMonthlyRent(new BigDecimal(rent));
                    unit.setStatus(status);
                    return unitRepository.save(unit);
                });
    }
}
