package com.payments.product;

import com.payments.common.Money;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Money를 BIGINT 컬럼으로 저장한다. common은 JPA를 모르므로 변환은 쓰는 쪽에 둔다. */
@Converter
class MoneyConverter implements AttributeConverter<Money, Long> {

    @Override
    public Long convertToDatabaseColumn(Money money) {
        return money == null ? null : money.amount();
    }

    @Override
    public Money convertToEntityAttribute(Long amount) {
        return amount == null ? null : Money.of(amount);
    }
}
