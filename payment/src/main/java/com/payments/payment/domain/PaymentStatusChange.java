package com.payments.payment.domain;

public record PaymentStatusChange(String from, String to, String reason) {}
