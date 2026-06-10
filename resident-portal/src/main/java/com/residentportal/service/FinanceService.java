package com.residentportal.service;

import com.residentportal.model.RequestStatus;
import com.residentportal.model.TransactionStatus;
import com.residentportal.model.UnitStatus;
import com.residentportal.repository.MaintenanceRequestRepository;
import com.residentportal.repository.PaymentTransactionRepository;
import com.residentportal.repository.RentalUnitRepository;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class FinanceService {
    private final PaymentTransactionRepository transactionRepository;
    private final RentalUnitRepository unitRepository;
    private final MaintenanceRequestRepository requestRepository;

    public FinanceService(
            PaymentTransactionRepository transactionRepository,
            RentalUnitRepository unitRepository,
            MaintenanceRequestRepository requestRepository) {
        this.transactionRepository = transactionRepository;
        this.unitRepository = unitRepository;
        this.requestRepository = requestRepository;
    }

    public FinanceSummary currentMonthSummary() {
        LocalDate start = LocalDate.now().withDayOfMonth(1);
        LocalDate end = start.plusMonths(1).minusDays(1);
        return new FinanceSummary(
                transactionRepository.sumAmountByStatusAndPaidDateBetween(TransactionStatus.PAID, start, end),
                unitRepository.countByStatus(UnitStatus.OCCUPIED),
                unitRepository.countByStatus(UnitStatus.VACANT),
                unitRepository.countByStatus(UnitStatus.MAINTENANCE),
                requestRepository.countByStatus(RequestStatus.OPEN));
    }
}
