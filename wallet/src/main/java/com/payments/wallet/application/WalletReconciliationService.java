package com.payments.wallet.application;

import com.payments.wallet.application.WalletReconciliationRepository.BrokenWallet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class WalletReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(WalletReconciliationService.class);

    private final WalletReconciliationRepository repository;

    public WalletReconciliationService(WalletReconciliationRepository repository) {
        this.repository = repository;
    }

    public List<BrokenWallet> findBroken() {
        return report(repository.findBroken());
    }

    public List<BrokenWallet> findBrokenHolds() {
        return report(repository.findBrokenHolds());
    }

    private static List<BrokenWallet> report(List<BrokenWallet> broken) {
        if (!broken.isEmpty()) {
            log.atError()
                    .addKeyValue("event.action", "wallet.mismatch")
                    .addKeyValue("accent.count", broken.size())
                    .log("wallet.mismatch");
        }
        return broken;
    }
}
