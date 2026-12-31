package com.payments.order.domain;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.time.LocalDate;

/** 신청한 책 한 권. 대여료와 보증금은 신청한 순간의 값을 복사해 둔다. */
public class OrderLine {

    private static final int RENTAL_DAYS = 14;

    private Long id;
    private final long productId;
    private final String title;
    private final Money rentalFee;
    private final Money deposit;
    private RentalStatus status;
    private LocalDate dueDate;
    private String trackingNo;

    /** 저장소가 읽어 올 때 쓴다. 새로 만들 때는 request를 쓴다. */
    public OrderLine(
            Long id,
            long productId,
            String title,
            Money rentalFee,
            Money deposit,
            RentalStatus status,
            LocalDate dueDate,
            String trackingNo) {
        this.id = id;
        this.productId = productId;
        this.title = title;
        this.rentalFee = rentalFee;
        this.deposit = deposit;
        this.status = status;
        this.dueDate = dueDate;
        this.trackingNo = trackingNo;
    }

    public static OrderLine request(long productId, String title, Money rentalFee, Money deposit) {
        return new OrderLine(
                null, productId, title, rentalFee, deposit, RentalStatus.REQUESTED, null, null);
    }

    StatusChange changeTo(RentalStatus to, String reason) {
        if (!status.canGoTo(to)) {
            throw new BusinessException(
                    ErrorCode.ILLEGAL_STATE_TRANSITION,
                    "책 상태를 " + status + "에서 " + to + "(으)로 바꿀 수 없습니다");
        }
        StatusChange change = new StatusChange(id, status.name(), to.name(), reason);
        status = to;
        return change;
    }

    void shipped(String trackingNo) {
        this.trackingNo = trackingNo;
    }

    void deliveredOn(LocalDate today) {
        this.dueDate = today.plusDays(RENTAL_DAYS);
    }

    public Long id() {
        return id;
    }

    public long productId() {
        return productId;
    }

    public String title() {
        return title;
    }

    public Money rentalFee() {
        return rentalFee;
    }

    public Money deposit() {
        return deposit;
    }

    public RentalStatus status() {
        return status;
    }

    public LocalDate dueDate() {
        return dueDate;
    }

    public String trackingNo() {
        return trackingNo;
    }
}
