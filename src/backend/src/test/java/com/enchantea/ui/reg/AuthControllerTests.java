package com.enchantea.ui.reg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.enchantea.domain.reg.Restaurant;
import com.enchantea.domain.reg.RestaurantStatus;
import com.enchantea.foundation.reg.UserRepository;

// Exercises /api/auth/* over real HTTP, unlike AccountFacadeTests which calls the
// service directly. Covers status codes and session cookie behavior.
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth-controller-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AuthControllerTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void registeringReturns201AndTheNewAccount() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"http-casey","password":"password123","accountType":"OPERATOR",
                                 "operatorRegistrationPassword":"smoothoperator!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountType").value("OPERATOR"));
    }

    @Test
    void operatorRegistrationRequiresTheCorrectRegistrationPassword() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"http-no-code","password":"password123","accountType":"OPERATOR"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"http-wrong-code","password":"password123","accountType":"OPERATOR",
                                 "operatorRegistrationPassword":"wrong-password"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void loggingInWithTheWrongPasswordReturns401() throws Exception {
        register("http-wrongpass");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"http-wrongpass","password":"not-the-right-password"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loggingInWithTheRightPasswordReturns200AndStartsASession() throws Exception {
        register("http-goodlogin");

        MockHttpSession session = loginAndGetSession("http-goodlogin");

        assertNotNull(session);
        assertNotNull(session.getAttribute("userId"));
        assertEquals("OPERATOR", session.getAttribute("accountType"));
    }

    @Test
    void loggingOutWithoutBeingLoggedInReturns401() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loggingOutWithARealSessionSucceedsAndEndsIt() throws Exception {
        register("http-logout");
        MockHttpSession session = loginAndGetSession("http-logout");

        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isNoContent());

        // the session is invalidated, so logging out again with it fails
        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registeringTwiceWithTheSameUsernameReturns409() throws Exception {
        register("http-dupe");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"http-dupe","password":"password123","accountType":"OPERATOR",
                                 "operatorRegistrationPassword":"smoothoperator!"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void gettingCurrentUserRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void gettingCurrentUserReturnsTheLoggedInAccount() throws Exception {
        register("http-me");
        MockHttpSession session = loginAndGetSession("http-me");

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("http-me"));
    }

    @Test
    void gettingCurrentRestaurantRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/auth/restaurant/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void gettingCurrentRestaurantFailsForNonRestaurantAccounts() throws Exception {
        register("http-not-a-restaurant");
        MockHttpSession session = loginAndGetSession("http-not-a-restaurant");

        mockMvc.perform(get("/api/auth/restaurant/me").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void gettingCurrentRestaurantReturnsItsOwnProfile() throws Exception {
        registerRestaurant("http-resto-me");
        MockHttpSession session = loginAndGetSession("http-resto-me");

        mockMvc.perform(get("/api/auth/restaurant/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("http-resto-me"));
    }

    @Test
    void operatorCanUpdateRestaurantStatusAndItIsPersisted() throws Exception {
        registerRestaurant("http-status-target");
        register("http-status-operator");
        Restaurant restaurant = (Restaurant) userRepository.findByUsername("http-status-target").orElseThrow();
        MockHttpSession session = loginAndGetSession("http-status-operator");

        mockMvc.perform(patch("/api/auth/restaurants/{restaurantId}/status", restaurant.getUserId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        Restaurant updated = (Restaurant) userRepository.findById(restaurant.getUserId()).orElseThrow();
        assertEquals(RestaurantStatus.PAUSED, updated.getStatus());
    }

    @Test
    void restaurantCannotUpdateItsStatusThroughOperatorEndpoint() throws Exception {
        registerRestaurant("http-status-owner");
        registerRestaurant("http-status-target-denied");
        Restaurant target = (Restaurant) userRepository.findByUsername("http-status-target-denied").orElseThrow();
        MockHttpSession session = loginAndGetSession("http-status-owner");

        mockMvc.perform(patch("/api/auth/restaurants/{restaurantId}/status", target.getUserId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OPEN\"}"))
                .andExpect(status().isForbidden());

        Restaurant unchanged = (Restaurant) userRepository.findById(target.getUserId()).orElseThrow();
        assertEquals(RestaurantStatus.CLOSED, unchanged.getStatus());
    }

    private void register(String username) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(("{\"username\":\"%s\",\"password\":\"password123\",\"accountType\":\"OPERATOR\","
                        + "\"operatorRegistrationPassword\":\"smoothoperator!\"}")
                        .formatted(username)));
    }

    private void registerRestaurant(String username) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"%s","password":"password123","accountType":"RESTAURANT",
                         "name":"Test Tea House","position":{"lat":45.5,"lng":-73.6}}
                        """.formatted(username)));
    }

    private MockHttpSession loginAndGetSession(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"password123\"}".formatted(username)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
