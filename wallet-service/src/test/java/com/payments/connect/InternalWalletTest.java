package com.payments.connect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.payments.common.Money;
import com.payments.support.AbstractServiceTest;
import com.payments.wallet.application.WalletService;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class InternalWalletTest extends AbstractServiceTest {

    @Autowired MockMvc mvc;
    @Autowired WalletService wallets;

    @Test
    void 같은_결제로_두_번_불러도_한_번만_빠진다() throws Exception {
        long member = ThreadLocalRandom.current().nextLong(1_000_000_000L);
        wallets.charge(member, Money.of(10_000));
        String use =
                "/internal/wallets/" + member + "/use?paymentKey=pk-" + member + "&amount=3000";

        mvc.perform(post(use)).andExpect(status().isOk());
        mvc.perform(post(use)).andExpect(status().isConflict());

        assertThat(wallets.get(member).balance()).isEqualTo(Money.of(7_000));
    }
}
