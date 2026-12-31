package com.payments.product;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 화면에 보여 줄 때만 쓴다. 신청과 결제는 늘 DB를 직접 읽는다. */
@Service
@Transactional(readOnly = true)
public class ProductQueryService {

    private final ProductRepository products;

    public ProductQueryService(ProductRepository products) {
        this.products = products;
    }

    @Cacheable(cacheNames = ProductCacheConfig.PRODUCT, key = "#id", sync = true)
    public ProductView get(long id) {
        return products.findById(id)
                .map(ProductView::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    }
}
