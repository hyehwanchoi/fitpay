package com.payments.settlement.application;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.settlement.domain.DailyRevenue;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ClosingService {

    private final ClosingRepository closing;

    public ClosingService(ClosingRepository closing) {
        this.closing = closing;
    }

    /** 0에서 다시 시작한다. 확정한 날짜는 건드리지 않는다. */
    public void reset(LocalDate date) {
        if (closing.isConfirmed(date)) {
            throw new BusinessException(ErrorCode.CLOSING_CONFIRMED);
        }
        closing.reset(date);
    }

    public void confirm(LocalDate date) {
        if (!closing.confirm(date)) {
            throw new BusinessException(
                    closing.isConfirmed(date)
                            ? ErrorCode.CLOSING_CONFIRMED
                            : ErrorCode.CLOSING_NOT_MATCHED);
        }
    }

    @Transactional(readOnly = true)
    public List<DailyRevenue> find(LocalDate date) {
        return closing.find(date);
    }
}
