package com.payments.connect;

import com.payments.common.Money;
import com.payments.order.application.DepositPort;
import com.payments.wallet.application.DepositService;
import org.springframework.stereotype.Component;

@Component
class DepositModuleAdapter implements DepositPort {

    private final DepositService deposits;

    DepositModuleAdapter(DepositService deposits) {
        this.deposits = deposits;
    }

    @Override
    public void hold(long memberId, long orderLineId, Money amount) {
        deposits.hold(memberId, orderLineId, amount);
    }

    @Override
    public void settle(long orderLineId, Money forfeit) {
        deposits.settle(orderLineId, forfeit);
    }
}
