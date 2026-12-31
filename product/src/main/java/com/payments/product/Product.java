package com.payments.product;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "product", catalog = "product_db")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String isbn;
    private String title;
    private String author;
    private int level;

    @Convert(converter = MoneyConverter.class)
    private Money rentalFee;

    @Convert(converter = MoneyConverter.class)
    private Money deposit;

    private int availableCount;

    @Column(columnDefinition = "TINYINT(1)")
    private boolean dropOpen;

    @Enumerated(EnumType.STRING)
    private ProductStatus status;

    protected Product() {}

    public static Product register(
            String isbn, String title, String author, int level, Money rentalFee, Money deposit) {
        if (level < 1 || level > 6) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "레벨은 1~6입니다");
        }
        Product product = new Product();
        product.isbn = isbn;
        product.title = title;
        product.author = author;
        product.level = level;
        product.rentalFee = rentalFee;
        product.deposit = deposit;
        product.status = ProductStatus.ON_RENTAL;
        return product;
    }

    public void stockIn(int count) {
        if (count < 1) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "입고 권수는 1권 이상입니다");
        }
        availableCount = Math.addExact(availableCount, count);
    }

    public void stopRental() {
        status = ProductStatus.STOPPED;
    }

    public void openDrop() {
        dropOpen = true;
    }

    public void requireOnRental() {
        if (status != ProductStatus.ON_RENTAL) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_ON_RENTAL);
        }
    }

    public Long id() {
        return id;
    }

    public String isbn() {
        return isbn;
    }

    public String title() {
        return title;
    }

    public String author() {
        return author;
    }

    public int level() {
        return level;
    }

    public Money rentalFee() {
        return rentalFee;
    }

    public Money deposit() {
        return deposit;
    }

    public boolean dropOpen() {
        return dropOpen;
    }

    public int availableCount() {
        return availableCount;
    }

    public ProductStatus status() {
        return status;
    }
}
