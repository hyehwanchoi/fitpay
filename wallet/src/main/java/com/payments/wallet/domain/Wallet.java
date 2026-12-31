package com.payments.wallet.domain;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.util.ArrayList;
import java.util.List;

/** 회원의 핏머니 지갑. 바뀔 때마다 원장에 한 줄을 남긴다. */
public class Wallet {

    private final long memberId;
    private Money balance;
    private Money held; // 보증금으로 묶인 금액. balance 안에 들어 있다.
    private final List<LedgerEntry> entries = new ArrayList<>();

    /** 저장소가 읽어 올 때 쓴다. */
    public Wallet(long memberId, Money balance, Money held) {
        this.memberId = memberId;
        this.balance = balance;
        this.held = held;
    }

    public static Wallet open(long memberId) {
        return new Wallet(memberId, Money.zero(), Money.zero());
    }

    public void charge(String txId, Money amount, WalletPolicy policy) {
        policy.check(amount, balance.plus(amount));
        balance = balance.plus(amount);
        write(txId, LedgerType.CHARGE, amount, null);
    }

    public void addGiftCard(String txId, Money amount) {
        balance = balance.plus(amount);
        write(txId, LedgerType.GIFT_CARD, amount, null);
    }

    public void use(String txId, Money amount) {
        requireAvailable(amount);
        balance = balance.minus(amount);
        write(txId, LedgerType.USE, amount, null);
    }

    public void refund(String txId, Money amount, String originalTxId) {
        balance = balance.plus(amount);
        write(txId, LedgerType.REFUND, amount, originalTxId);
    }

    /** 아직 오지 않은 거래를 미리 막는다. */
    public void block(String txId) {
        write(txId, LedgerType.BLOCKED, Money.zero(), null);
    }

    public void hold(String txId, Money amount) {
        requireAvailable(amount);
        held = held.plus(amount);
        write(txId, LedgerType.HOLD, amount, null);
    }

    /** 묶은 돈을 정리한다. forfeit만큼 빼고 나머지는 푼다. */
    public void settleHold(String holdTxId, Money amount, Money forfeit) {
        held = held.minus(amount);
        if (!forfeit.equals(Money.zero())) {
            balance = balance.minus(forfeit);
            write("FORFEIT-" + holdTxId, LedgerType.FORFEIT, forfeit, holdTxId);
        }
        Money rest = amount.minus(forfeit);
        if (!rest.equals(Money.zero())) {
            write("RELEASE-" + holdTxId, LedgerType.RELEASE, rest, holdTxId);
        }
    }

    /** 묶인 보증금만 남기고 모두 없앤다. */
    public void expire(String txId) {
        Money amount = available();
        if (!amount.equals(Money.zero())) {
            balance = held;
            write(txId, LedgerType.EXPIRE, amount, null);
        }
    }

    /** 관리자가 잘못된 잔액을 바로잡는다. 음수면 뺀다. */
    public void adjust(String txId, long difference) {
        Money amount = Money.of(Math.abs(difference));
        if (difference < 0) {
            requireAvailable(amount);
            balance = balance.minus(amount);
            write(txId, LedgerType.ADJUST_DOWN, amount, null);
        } else {
            balance = balance.plus(amount);
            write(txId, LedgerType.ADJUST_UP, amount, null);
        }
    }

    /** 지금 쓸 수 있는 금액. 묶인 보증금은 뺀다. */
    public Money available() {
        return balance.minus(held);
    }

    private void requireAvailable(Money amount) {
        if (!available().isGreaterThanOrEqual(amount)) {
            throw new BusinessException(ErrorCode.WALLET_INSUFFICIENT_BALANCE);
        }
    }

    private void write(String txId, LedgerType type, Money amount, String originalTxId) {
        entries.add(new LedgerEntry(txId, type, amount, balance, originalTxId));
    }

    public long memberId() {
        return memberId;
    }

    public Money balance() {
        return balance;
    }

    public Money held() {
        return held;
    }

    public List<LedgerEntry> entries() {
        return List.copyOf(entries);
    }
}
