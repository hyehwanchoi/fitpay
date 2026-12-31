package com.payments.wallet.application;

import com.payments.common.Money;
import com.payments.wallet.domain.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WalletExpireService {

    private static final Logger log = LoggerFactory.getLogger(WalletExpireService.class);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int YEARS = 5;

    private final WalletRepository wallets;
    private final WalletExpireRepository expire;
    private final Clock clock;

    public WalletExpireService(
            WalletRepository wallets, WalletExpireRepository expire, Clock clock) {
        this.wallets = wallets;
        this.expire = expire;
        this.clock = clock;
    }

    /** 마지막 이용일이 이 시각보다 앞이면 소멸 대상이다. */
    public static Instant cutoff(LocalDate today) {
        return today.minusYears(YEARS).atStartOfDay(SEOUL).toInstant();
    }

    public int expireGiftCards() {
        return expire.expireGiftCards(clock.instant());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireWallet(long memberId, LocalDate today) {
        Wallet wallet = wallets.findForUpdate(memberId);
        // 지갑을 잠근 다음 다시 확인한다. 그사이 결제했을 수 있다.
        if (!expire.isUnusedSince(memberId, cutoff(today))) {
            return;
        }
        Money amount = wallet.available();
        wallet.expire("EXPIRE-" + memberId + "-" + today);
        wallets.save(wallet);
        log.atInfo()
                .addKeyValue("event.action", "wallet.expired")
                .addKeyValue("memberId", memberId)
                .addKeyValue("accent.amount", amount.amount())
                .log("wallet.expired");
    }
}
