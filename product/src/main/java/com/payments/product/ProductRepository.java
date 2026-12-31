package com.payments.product;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByLevelAndStatusOrderById(int level, ProductStatus status);

    // 읽고 더해서 쓰면 동시 입고 때 한쪽이 사라진다. DB가 직접 더하게 한다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Product p set p.availableCount = p.availableCount + :count where p.id = :id")
    int increaseAvailable(@Param("id") long id, @Param("count") int count);

    // 확인과 차감을 한 문장으로 한다. 바뀐 행이 0이면 빌릴 수 없는 책이다.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            """
            update Product p set p.availableCount = p.availableCount - 1
            where p.id = :id and p.availableCount >= 1 and p.status = com.payments.product.ProductStatus.ON_RENTAL
            """)
    int reserveOne(@Param("id") long id);
}
