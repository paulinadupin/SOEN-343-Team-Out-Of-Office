package com.enchantea.application.dlv;

import com.enchantea.application.ord.OrderApplicationService;
import com.enchantea.domain.dlv.Assignment;
import com.enchantea.domain.dlv.AssignmentStatus;
import com.enchantea.domain.ord.Order;
import com.enchantea.domain.reg.Courier;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourierDashboardService {
    private final OrderApplicationService ORDER_APPLICATION_SERVICE;

    public CourierDashboardService(OrderApplicationService orderApplicationService) {
        this.ORDER_APPLICATION_SERVICE = orderApplicationService;
    }

    @Transactional(readOnly = true)
    public Metrics metricsFor(Courier courier) {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        ZoneId zone = ZoneId.systemDefault();
        List<Order> orders = ORDER_APPLICATION_SERVICE.ordersForCourier(courier.getUserId());

        List<Order> completedToday = orders.stream()
                .filter(order -> order.deliveredAt() != null)
                .filter(order -> LocalDate.ofInstant(order.deliveredAt(), zone).equals(today))
                .toList();

        double earnedSoFar = completedToday.stream()
                .filter(order -> order.charge() != null)
                .mapToDouble(order -> order.charge().deliveryFee())
                .sum();

        Assignment assignment = courier.getAssignment();
        int activeDeliveries = assignment != null
                        && assignment.getStatus() == AssignmentStatus.ACCEPTED
                ? 1
                : 0;

        return new Metrics(completedToday.size(), activeDeliveries, earnedSoFar);
    }

    public record Metrics(int deliveriesCompleted, int activeDeliveries, double earnedSoFar) {}
}
