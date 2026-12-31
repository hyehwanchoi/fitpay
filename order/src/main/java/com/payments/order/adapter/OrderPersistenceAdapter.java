package com.payments.order.adapter;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import com.payments.common.Money;
import com.payments.order.application.OrderRepository;
import com.payments.order.domain.Order;
import com.payments.order.domain.OrderLine;
import com.payments.order.domain.OrderStatus;
import com.payments.order.domain.RentalStatus;
import com.payments.order.domain.ReturnMethod;
import com.payments.order.domain.StatusChange;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class OrderPersistenceAdapter implements OrderRepository {

    private final JdbcClient jdbc;

    public OrderPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Order insert(Order order) {
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.sql(
                        """
                        INSERT INTO order_db.orders (order_no, member_id, status, expires_at)
                        VALUES (?, ?, ?, ?)
                        """)
                .params(
                        order.orderNo(),
                        order.memberId(),
                        order.status().name(),
                        Timestamp.from(order.expiresAt()))
                .update(key);
        for (OrderLine line : order.lines()) {
            jdbc.sql(
                            """
                            INSERT INTO order_db.order_line (order_id, product_id, title, rental_fee, deposit, status)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """)
                    .params(
                            key.getKey(),
                            line.productId(),
                            line.title(),
                            line.rentalFee().amount(),
                            line.deposit().amount(),
                            line.status().name())
                    .update();
        }
        return find(order.orderNo()).orElseThrow();
    }

    @Override
    public void saveChanges(Order order) {
        for (StatusChange change : order.changes()) {
            if (update(order, change) == 0) {
                throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
            }
            jdbc.sql(
                            """
                            INSERT INTO order_db.order_status_history (order_id, line_id, from_status, to_status,
                                reason, trace_id)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """)
                    .params(
                            Arrays.asList(
                                    order.id(),
                                    change.lineId(),
                                    change.from(),
                                    change.to(),
                                    change.reason(),
                                    MDC.get("traceId")))
                    .update();
        }
    }

    // 내가 읽었던 상태 그대로일 때만 바꾼다. 0행이면 다른 요청이 먼저 바꾼 것이다.
    private int update(Order order, StatusChange change) {
        if (change.lineId() == null) {
            return jdbc.sql("UPDATE order_db.orders SET status = ? WHERE id = ? AND status = ?")
                    .params(change.to(), order.id(), change.from())
                    .update();
        }
        OrderLine line =
                order.lines().stream()
                        .filter(l -> change.lineId().equals(l.id()))
                        .findFirst()
                        .orElseThrow();
        return jdbc.sql(
                        """
                        UPDATE order_db.order_line
                        SET status = ?, due_date = ?, tracking_no = ?
                        WHERE id = ? AND status = ?
                        """)
                .params(
                        Arrays.asList(
                                change.to(),
                                line.dueDate(),
                                line.trackingNo(),
                                line.id(),
                                change.from()))
                .update();
    }

    @Override
    public Optional<Order> find(String orderNo) {
        return jdbc.sql("SELECT * FROM order_db.orders WHERE order_no = ?")
                .param(orderNo)
                .query(this::toOrder)
                .optional();
    }

    @Override
    public Optional<Order> findByLine(long lineId) {
        return jdbc.sql(
                        """
                        SELECT o.*
                        FROM order_db.orders o
                        JOIN order_db.order_line l ON l.order_id = o.id
                        WHERE l.id = ?
                        """)
                .param(lineId)
                .query(this::toOrder)
                .optional();
    }

    @Override
    public void saveReturnMethod(long lineId, ReturnMethod method) {
        jdbc.sql("UPDATE order_db.order_line SET return_method = ? WHERE id = ?")
                .params(method.name(), lineId)
                .update();
    }

    @Override
    public List<String> findOverdue(Instant now, int limit) {
        return jdbc.sql(
                        """
                        SELECT order_no
                        FROM order_db.orders
                        WHERE status IN ('CREATED',
                            'PAYMENT_FAILED') AND expires_at < ? LIMIT ?
                        """)
                .params(Timestamp.from(now), limit)
                .query(String.class)
                .list();
    }

    @Override
    public List<Order> findByMember(long memberId) {
        return jdbc.sql(
                        "SELECT * FROM order_db.orders WHERE member_id = ? ORDER BY id DESC LIMIT"
                                + " 50")
                .param(memberId)
                .query(this::toOrder)
                .list();
    }

    @Override
    public Set<Long> activeProductIds(long memberId) {
        var active =
                Arrays.stream(RentalStatus.values())
                        .filter(RentalStatus::isActive)
                        .map(Enum::name)
                        .toList();
        return jdbc.sql(
                        """
                        SELECT l.product_id FROM order_db.order_line l JOIN order_db.orders o ON o.id = l.order_id
                        WHERE o.member_id = :memberId AND l.status IN (:active)
                        """)
                .param("memberId", memberId)
                .param("active", active)
                .query(Long.class)
                .set();
    }

    private Order toOrder(ResultSet rs, int row) throws SQLException {
        long id = rs.getLong("id");
        var lines =
                jdbc.sql("SELECT * FROM order_db.order_line WHERE order_id = ? ORDER BY id")
                        .param(id)
                        .query(OrderPersistenceAdapter::toLine)
                        .list();
        return new Order(
                id,
                rs.getString("order_no"),
                rs.getLong("member_id"),
                OrderStatus.valueOf(rs.getString("status")),
                lines,
                rs.getTimestamp("expires_at").toInstant());
    }

    private static OrderLine toLine(ResultSet rs, int row) throws SQLException {
        return new OrderLine(
                rs.getLong("id"),
                rs.getLong("product_id"),
                rs.getString("title"),
                Money.of(rs.getLong("rental_fee")),
                Money.of(rs.getLong("deposit")),
                RentalStatus.valueOf(rs.getString("status")),
                rs.getObject("due_date", LocalDate.class),
                rs.getString("tracking_no"));
    }
}
