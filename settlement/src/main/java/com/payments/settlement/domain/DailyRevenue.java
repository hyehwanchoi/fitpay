package com.payments.settlement.domain;

import java.time.LocalDate;

public record DailyRevenue(
        LocalDate closingDate,
        RevenueType type,
        long txCount,
        long amount,
        long supply,
        long vat,
        String status) {}
