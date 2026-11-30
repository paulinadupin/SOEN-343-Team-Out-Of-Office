package com.enchantea.ui.ord;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.enchantea.foundation.reg.UserRepository;

// Exercises /api/orders over real HTTP, to confirm CurrentUser comes from the real
// login session rather than a client-supplied field, and that logged-out requests
// are rejected instead of silently trusting whatever the caller claims to be.
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:order-controller-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class OrderControllerTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    private Long restaurantId;

    @BeforeEach
    void setUp() {
        // "restaurant" is one of the seeded demo accounts, OPEN with a real menu in city.json.
        restaurantId = users.findByUsername("restaurant").orElseThrow().getUserId();
    }

    @Test
    void placingAnOrderWithoutALoginSessionIsRejected() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(placeOrderJson()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void placingAnOrderWithARealSessionUsesTheLoggedInCustomerAsItsOwner() throws Exception {
        MockHttpSession customerSession = loginAndGetSession("customer", "pass1234");

        mockMvc.perform(post("/api/orders")
                        .session(customerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(placeOrderJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId")
                        .value(((Long) customerSession.getAttribute("userId")).intValue()));
    }

    @Test
    void restaurantOrdersRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/orders/restaurant"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void restaurantOrdersRequiresARestaurantAccount() throws Exception {
        MockHttpSession customerSession = loginAndGetSession("customer", "pass1234");

        mockMvc.perform(get("/api/orders/restaurant").session(customerSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void restaurantOrdersReturnsTheOrdersPlacedAtThatRestaurant() throws Exception {
        MockHttpSession customerSession = loginAndGetSession("customer", "pass1234");
        mockMvc.perform(post("/api/orders")
                .session(customerSession)
                .contentType(MediaType.APPLICATION_JSON)
                .content(placeOrderJson()));

        MockHttpSession restaurantSession = loginAndGetSession("restaurant", "pass1234");

        mockMvc.perform(get("/api/orders/restaurant").session(restaurantSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].restaurantId").value(restaurantId.intValue()))
                .andExpect(jsonPath("$[0].lines[0].name").value("Classic Milk Tea"));
    }

    @Test
    void customerOrdersRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/orders/customer"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerOrdersRequiresACustomerAccount() throws Exception {
        MockHttpSession restaurantSession = loginAndGetSession("restaurant", "pass1234");

        mockMvc.perform(get("/api/orders/customer").session(restaurantSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCanViewAndCancelTheirPlacedOrders() throws Exception {
        MockHttpSession customerSession = loginAndGetSession("customer", "pass1234");
        MvcResult placedOrder = mockMvc.perform(post("/api/orders")
                        .session(customerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(placePromotionalOrderJson()))
                .andExpect(status().isOk())
                .andReturn();
        String orderId = JsonPath.read(placedOrder.getResponse().getContentAsString(), "$.id");
        double discount = JsonPath.read(placedOrder.getResponse().getContentAsString(), "$.charge.discount");
        assertTrue(discount > 0);

        mockMvc.perform(get("/api/orders/customer").session(customerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..id", hasItem(orderId)))
                .andExpect(jsonPath("$..status", hasItem("PLACED")))
                .andExpect(jsonPath("$[0].restaurantName").value("Demo Restaurant"))
                .andExpect(jsonPath("$[0].lines[0].name").value("Classic Milk Tea"))
                .andExpect(jsonPath(
                        "$[?(@.id == '%s')].charge.discount".formatted(orderId), hasItem(discount)));

        mockMvc.perform(post("/api/orders/{id}/cancel/customer", orderId)
                        .session(customerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/orders/customer").session(customerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..id", not(hasItem(orderId))));

        mockMvc.perform(get("/api/orders/history").session(customerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..orderId", hasItem(orderId)))
                .andExpect(jsonPath("$..finalStatus", hasItem("CANCELLED")))
                .andExpect(jsonPath(
                        "$[?(@.summary.orderId == '%s')].summary.charge.discount".formatted(orderId),
                        hasItem(discount)));
    }

    private String placeOrderJson() {
        return "{\"restaurantId\":%s,\"lines\":[{\"itemId\":\"classic-milk-tea\",\"quantity\":1}]}"
                .formatted(restaurantId);
    }

    private String placePromotionalOrderJson() {
        return ("{\"restaurantId\":%s,\"lines\":[{\"itemId\":\"classic-milk-tea\",\"quantity\":4}],"
                + "\"promoCode\":\"SAVE10\"}")
                .formatted(restaurantId);
    }

    private MockHttpSession loginAndGetSession(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
