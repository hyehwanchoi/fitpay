package com.payments.product;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import java.util.List;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProductService {

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    public Product register(RegisterCommand c) {
        return products.save(
                Product.register(
                        c.isbn(), c.title(), c.author(), c.level(), c.rentalFee(), c.deposit()));
    }

    @Transactional(readOnly = true)
    public List<Product> findOnRental(int level) {
        return products.findByLevelAndStatusOrderById(level, ProductStatus.ON_RENTAL);
    }

    @Transactional(readOnly = true)
    public Product get(long id) {
        return products.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    @CacheEvict(cacheNames = ProductCacheConfig.PRODUCT, key = "#id")
    public Product stockIn(long id, int count) {
        if (count < 1) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "입고 권수는 1권 이상입니다");
        }
        products.increaseAvailable(id, count);
        return get(id);
    }

    public void reserve(long id) {
        if (products.reserveOne(id) == 0) {
            get(id).requireOnRental();
            throw new BusinessException(ErrorCode.PRODUCT_OUT_OF_STOCK);
        }
    }

    public void release(long id) {
        products.increaseAvailable(id, 1);
    }

    /** 선착순을 열고 지금 빌릴 수 있는 권수를 알려 준다. */
    public int openDrop(long id) {
        Product product = get(id);
        product.requireOnRental();
        product.openDrop();
        return product.availableCount();
    }

    @CacheEvict(cacheNames = ProductCacheConfig.PRODUCT, key = "#id")
    public Product stopRental(long id) {
        Product product = get(id);
        product.stopRental();
        return product;
    }

    public record RegisterCommand(
            String isbn, String title, String author, int level, Money rentalFee, Money deposit) {}
}
