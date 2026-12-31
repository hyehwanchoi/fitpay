package com.payments.order.domain;

/** 상태가 한 번 바뀐 기록. lineId가 없으면 신청 전체의 상태다. */
public record StatusChange(Long lineId, String from, String to, String reason) {}
