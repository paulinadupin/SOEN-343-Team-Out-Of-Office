package com.enchantea.application.dlv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.enchantea.application.ord.OrderApplicationService;
import com.enchantea.domain.dlv.Assignment;
import com.enchantea.domain.dlv.AssignmentStatus;
import com.enchantea.domain.ord.Order;
import com.enchantea.domain.ord.OrderLine;
import com.enchantea.domain.ord.OrderStatus;
import com.enchantea.domain.prc.Charge;
import com.enchantea.domain.prc.Fees;
import com.enchantea.domain.reg.Courier;
import com.enchantea.domain.reg.CourierStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class CourierDashboardServiceTests {
    private static final Long COURIER_ID = 42L;

    private final OrderApplicationService orders = mock(OrderApplicationService.class);
    private final CourierDashboardService service = new CourierDashboardService(orders);

    @Test
    void metricsUseTodaysCourierDeliveriesAndAcceptedAssignment() {
        ZoneId zone = ZoneId.systemDefault();
        Instant today = LocalDate.now(zone).atTime(12, 0).atZone(zone).toInstant();
        Instant yesterday = LocalDate.now().minusDays(1)
                .atStartOfDay(zone)
                .toInstant();
        when(orders.ordersForCourier(COURIER_ID)).thenReturn(List.of(
                order("today", today, OrderStatus.DELIVERED, 2.99),
                order("yesterday", yesterday, OrderStatus.DELIVERED, 2.99),
                order("not-delivered", null, OrderStatus.PICKED_UP, 2.99)));

        Courier courier = mock(Courier.class);
        when(courier.getUserId()).thenReturn(COURIER_ID);
        when(courier.getAssignment())
                .thenReturn(new Assignment(AssignmentStatus.ACCEPTED, "active-order", Instant.now()));

        CourierDashboardService.Metrics metrics = service.metricsFor(courier);

        assertEquals(1, metrics.deliveriesCompleted());
        assertEquals(1, metrics.activeDeliveries());
        assertEquals(2.99, metrics.earnedSoFar(), 0.001);
    }

    private static Order order(String id, Instant deliveredAt, OrderStatus status, double deliveryFee) {
        return Order.rehydrate(
                id,
                1L,
                2L,
                List.of(new OrderLine("tea", 1, 5.00)),
                Instant.now(),
                status,
                deliveredAt,
                deliveredAt,
                COURIER_ID,
                null,
                new Charge(5.00, new Fees(deliveryFee, 0, 0)));
    }
}
