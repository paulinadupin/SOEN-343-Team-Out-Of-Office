package com.enchantea.application.ord;

import com.enchantea.domain.ord.Order;
import com.enchantea.domain.ord.OrderLine;
import com.enchantea.domain.prc.Charge;
import com.enchantea.domain.prc.Fees;
import com.enchantea.foundation.ord.PersistedCharge;
import com.enchantea.foundation.ord.PersistedOrder;
import com.enchantea.foundation.ord.PersistedOrderLine;
import com.enchantea.foundation.ord.PersistedOrderRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOrderRepository implements OrderRepository {
    private final PersistedOrderRepository ORDERS;

    public JpaOrderRepository(PersistedOrderRepository ORDERS) {
        this.ORDERS = ORDERS;
    }

    @Override
    public Order save(Order order) {
        ORDERS.save(toEntity(order));
        return order;
    }

    @Override
    public Optional<Order> findById(String id) {
        return ORDERS.findById(id).map(JpaOrderRepository::toDomain);
    }

    @Override
    public List<Order> findAll() {
        return ORDERS.findAll().stream().map(JpaOrderRepository::toDomain).toList();
    }

    @Override
    public List<Order> findByRestaurantId(Long restaurantId) {
        return ORDERS.findByRestaurantId(restaurantId).stream()
                .map(JpaOrderRepository::toDomain)
                .toList();
    }
    
    @Override
    public List<Order> findByCustomerId(Long customerId) {
        return ORDERS.findByCustomerId(customerId).stream()
                .map(JpaOrderRepository::toDomain)
                .toList();
    }

    @Override
    public List<Order> findByCourierId(Long courierId) {
        return ORDERS.findByCourierId(courierId).stream()
                .map(JpaOrderRepository::toDomain)
                .toList();
    }

    private static PersistedOrder toEntity(Order order) {
        List<PersistedOrderLine> lines = order.lines().stream()
                .map(line -> new PersistedOrderLine(line.itemId(), line.quantity(), line.unitPrice()))
                .toList();
        PersistedCharge charge = order.charge() == null ? null : new PersistedCharge(
                order.charge().subtotal(), order.charge().deliveryFee(),
                order.charge().serviceFee(), order.charge().smallOrderSurcharge(), order.charge().discount());
        return new PersistedOrder(
                order.id(), order.customerId(), order.restaurantId(), order.placedAt(),
                order.closedAt(), order.deliveredAt(), order.courierId(), order.rejectionReason(),
                order.status(), lines, charge);
    }

    private static Order toDomain(PersistedOrder order) {
        List<OrderLine> lines = order.lines().stream()
                .map(line -> new OrderLine(line.itemId(), line.quantity(), line.unitPrice()))
                .toList();
        Charge charge = order.charge() == null ? null : new Charge(
                order.charge().subtotal(),
                new Fees(order.charge().deliveryFee(), order.charge().serviceFee(),
                        order.charge().smallOrderSurcharge()),
                order.charge().discount());
        return Order.rehydrate(
                order.id(), order.customerId(), order.restaurantId(), lines, order.placedAt(),
                order.status(), order.closedAt(), order.deliveredAt(), order.courierId(),
                order.rejectionReason(), charge);
    }
}