package com.payments.connect;

import com.payments.common.Money;
import com.payments.messaging.EventInbox;
import com.payments.wallet.application.WalletService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
class RefundListener {

    private final EventInbox inbox;
    private final ObjectMapper json;
    private final WalletService wallets;

    RefundListener(EventInbox inbox, ObjectMapper json, WalletService wallets) {
        this.inbox = inbox;
        this.json = json;
        this.wallets = wallets;
    }

    @KafkaListener(topics = "wallet.refund.v1")
    void on(String message) {
        inbox.handle(
                "refund",
                message,
                event -> {
                    Refund r = json.readValue(event.payload(), Refund.class);
                    wallets.undoUse(r.memberId(), r.paymentKey(), r.amount());
                });
    }

    record Refund(long memberId, String paymentKey, Money amount) {}
}
