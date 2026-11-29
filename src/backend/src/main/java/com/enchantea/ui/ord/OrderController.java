package com.enchantea.ui.ord;

import com.enchantea.application.reg.AccountFacade;
import com.enchantea.application.ord.OrderApplicationService;
import com.enchantea.application.ord.OrderCommands;
import com.enchantea.application.ord.contracts.CurrentUser;
import com.enchantea.application.prc.OrderSummary;
import com.enchantea.application.prc.OrderSummaryService;
import com.enchantea.domain.ord.Order;
import com.enchantea.domain.ord.OrderStatus;
import com.enchantea.domain.prc.Charge;
import com.enchantea.domain.reg.AccountType;
import com.enchantea.domain.reg.Restaurant;
import com.enchantea.domain.reg.User;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private static final Set<OrderStatus> CLOSED_STATUSES = Set.of(
            OrderStatus.DELIVERED, OrderStatus.REFUNDED,
            OrderStatus.REJECTED, OrderStatus.CANCELLED);

    private final OrderApplicationService SERVICE;
    private final AccountFacade ACCOUNT_FACADE;
    private final OrderSummaryService SUMMARIES;

    public OrderController(
            OrderApplicationService SERVICE,
            AccountFacade ACCOUNT_FACADE,
            OrderSummaryService SUMMARIES) {
        this.SERVICE = SERVICE;
        this.ACCOUNT_FACADE = ACCOUNT_FACADE;
        this.SUMMARIES = SUMMARIES;
    }

    @PostMapping
    public OrderView place(@RequestBody PlaceRequest request, HttpServletRequest servletRequest) {
        OrderCommands.PlaceOrder command = new OrderCommands.PlaceOrder(
                request.restaurantId(), request.lines(), request.promoCode());
        return toView(SERVICE.place(currentUser(servletRequest), command));
    }

    @PostMapping("/quote")
    public ChargeView quote(@RequestBody PlaceRequest request, HttpServletRequest servletRequest) {
        OrderCommands.PlaceOrder command = new OrderCommands.PlaceOrder(
                request.restaurantId(), request.lines(), request.promoCode());
        return toChargeView(SERVICE.quote(currentUser(servletRequest), command));
    }

    @PostMapping("/{id}/accept")
    public OrderView accept(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.accept(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/reject")
    public OrderView reject(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.reject(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/cancel/customer")
    public OrderView cancelByCustomer(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.cancelByCustomer(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/cancel/operator")
    public OrderView cancelByOperator(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.cancelByOperator(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/prepare")
    public OrderView prepare(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.prepare(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/ready")
    public OrderView markReady(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.markReady(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/pick-up")
    public OrderView pickUp(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.pickUp(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/deliver")
    public OrderView deliver(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.deliver(currentUser(servletRequest), action(id, request)));
    }

    @PostMapping("/{id}/refund")
    public OrderView refund(
            @PathVariable String id, @RequestBody ActionRequest request, HttpServletRequest servletRequest) {
        return toView(SERVICE.refund(currentUser(servletRequest), action(id, request)));
    }

    @GetMapping("/active")
    public List<OrderView> activeOrders(HttpServletRequest servletRequest) {
        requireOperator(servletRequest);
        return SERVICE.allOrders().stream()
                .filter(order -> order.status() != OrderStatus.REJECTED
                        && order.status() != OrderStatus.CANCELLED
                        && order.status() != OrderStatus.DELIVERED
                        && order.status() != OrderStatus.REFUNDED)
                .map(OrderController::toView)
                .toList();
    }

    @GetMapping("/rejected")
    public List<OrderView> rejectedOrders(HttpServletRequest servletRequest) {
        requireOperator(servletRequest);
        return SERVICE.allOrders().stream()
                .filter(order -> order.status() == OrderStatus.REJECTED)
                .map(OrderController::toView)
                .toList();
    }

    @GetMapping("/cancelled")
    public List<OrderView> cancelledOrders(HttpServletRequest servletRequest) {
        requireOperator(servletRequest);
        return SERVICE.allOrders().stream()
                .filter(order -> order.status() == OrderStatus.CANCELLED)
                .map(OrderController::toView)
                .toList();
    }

    @GetMapping("/delivered")
    public List<OrderView> deliveredOrders(HttpServletRequest servletRequest) {
        requireOperator(servletRequest);
        return SERVICE.allOrders().stream()
                .filter(order -> order.status() == OrderStatus.DELIVERED)
                .map(OrderController::toView)
                .toList();
    }

    @GetMapping("/{id}")
    public OrderView get(@PathVariable String id, HttpServletRequest servletRequest) {
        CurrentUser user = currentUser(servletRequest);
        Order order = SERVICE.get(id);
        requireCanViewOrder(user, order);
        return toView(order);
    }

    @GetMapping
    public List<OrderView> all(HttpServletRequest servletRequest) {
        CurrentUser user = currentUser(servletRequest);
        return SERVICE.allOrders().stream()
                .filter(order -> canViewOrder(user, order))
                .map(OrderController::toView).toList();
    }

    @GetMapping("/customer")
    public List<CustomerOrderView> customerOrders(HttpServletRequest servletRequest) {
        CurrentUser user = currentUser(servletRequest);
        if (user.role() != AccountType.CUSTOMER) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Customer account required");
        }
        return SERVICE.ordersForCustomer(user.id()).stream()
                .filter(order -> !CLOSED_STATUSES.contains(order.status()))
                .map(this::toCustomerOrderView)
                .toList();
    }

    @GetMapping("/restaurant")
    public List<OrderView> restaurantOrders(HttpServletRequest servletRequest) {
        CurrentUser user = currentUser(servletRequest);
        if (user.restaurantId() == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Restaurant account required");
        }
        return SERVICE.ordersForRestaurant(user.restaurantId()).stream()
                .map(OrderController::toView)
                .toList();
    }

    @GetMapping("/restaurant/queue/size")
    public int preparationQueueSize(HttpServletRequest servletRequest) {
        CurrentUser user = currentUser(servletRequest);
        if(user.restaurantId() == null){
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Restaurant account required");
        }
        else{
            return SERVICE.preparationQueueSize(user.restaurantId());
        }

    }

    private void requireOperator(HttpServletRequest servletRequest) {
        User user = ACCOUNT_FACADE.requireLoggedIn(servletRequest.getSession(false));
        if (user.getAccountType() != AccountType.OPERATOR) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Operator account required");
        }
    }

    private void requireCanViewOrder(CurrentUser user, Order order) {
        if (!canViewOrder(user, order)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "This order is not available to this account");
        }
    }

    private boolean canViewOrder(CurrentUser user, Order order) {
        return switch (user.role()) {
            case OPERATOR -> true;
            case RESTAURANT -> user.restaurantId() != null && user.restaurantId().equals(order.restaurantId());
            case CUSTOMER -> user.id().equals(order.customerId());
            case COURIER -> user.id().equals(order.courierId());
        };
    }

    private CurrentUser currentUser(HttpServletRequest servletRequest) {
        User user = ACCOUNT_FACADE.requireLoggedIn(servletRequest.getSession(false));
        AccountType accountType = user.getAccountType();
        Long restaurantId = user instanceof Restaurant ? user.getUserId() : null;
        return new CurrentUser(user.getUserId(), accountType, restaurantId);
    }

    private OrderCommands.OrderAction action(String id, ActionRequest request) {
        return new OrderCommands.OrderAction(id, request.reason());
    }

    private static OrderView toView(Order order) {
        List<LineView> lines = order.lines().stream()
                .map(line -> new LineView(line.itemId(), line.quantity(), line.unitPrice()))
                .toList();
        return new OrderView(
                order.id(), order.customerId(), order.restaurantId(), lines,
                order.total(), order.status(), order.placedAt(), order.closedAt(),
                order.rejectionReason(), toChargeView(order.charge()));
    }

    private CustomerOrderView toCustomerOrderView(Order order) {
        OrderSummary summary = SUMMARIES.build(order);
        return new CustomerOrderView(
                summary.orderId(), summary.restaurantName(), summary.lines(),
                summary.finalStatus(), summary.placedAt(), toChargeView(summary.charge()));
    }

    private static ChargeView toChargeView(Charge charge) {
        if (charge == null) {
            return null;
        }
        return new ChargeView(
                charge.subtotal(), charge.deliveryFee(), charge.serviceFee(),
                charge.smallOrderSurcharge(), charge.discount(), charge.total());
    }

    public record PlaceRequest(
            Long restaurantId,
            List<OrderCommands.RequestedLine> lines,
            String promoCode) { }

    public record ActionRequest(String reason) { }

    public record LineView(String itemId, int quantity, double unitPrice) { }

    public record ChargeView(
            double subtotal,
            double deliveryFee,
            double serviceFee,
            double smallOrderSurcharge,
            double discount,
            double total) { }

    public record OrderView(
            String id,
            Long customerId,
            Long restaurantId,
            List<LineView> lines,
            double total,
            OrderStatus status,
            Instant placedAt,
            Instant closedAt,
            String rejectionReason,
            ChargeView charge) { }

    public record CustomerOrderView(
            String id,
            String restaurantName,
            List<OrderSummary.Line> lines,
            OrderStatus status,
            Instant placedAt,
            ChargeView charge) { }
}
