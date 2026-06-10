package com.residentportal.repository;

import com.residentportal.model.AppUser;
import com.residentportal.model.PaymentTransaction;
import com.residentportal.model.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    @EntityGraph(attributePaths = {"tenant", "lease", "lease.unit"})
    List<PaymentTransaction> findByTenantOrderByInvoiceDateDesc(AppUser tenant);

    @EntityGraph(attributePaths = {"tenant", "lease", "lease.unit"})
    List<PaymentTransaction> findAllByOrderByInvoiceDateDesc();

    @Query("""
            select coalesce(sum(t.amount), 0)
            from PaymentTransaction t
            where t.status = :status
              and t.paidDate between :startDate and :endDate
            """)
    BigDecimal sumAmountByStatusAndPaidDateBetween(
            @Param("status") TransactionStatus status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
