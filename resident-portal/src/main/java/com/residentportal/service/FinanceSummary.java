package com.residentportal.service;

import java.math.BigDecimal;

public record FinanceSummary(
        BigDecimal monthlyRevenue,
        long occupiedUnits,
        long vacantUnits,
        long maintenanceUnits,
        long openTickets) {
}
