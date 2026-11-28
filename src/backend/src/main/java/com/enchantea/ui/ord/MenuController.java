package com.enchantea.ui.ord;

import com.enchantea.application.ord.MenuCatalog;
import com.enchantea.application.ord.contracts.CurrentUser;
import com.enchantea.application.reg.AccountFacade;
import com.enchantea.domain.ord.MenuItemStatus;
import com.enchantea.domain.reg.AccountType;
import com.enchantea.domain.reg.Restaurant;
import com.enchantea.domain.reg.User;
import jakarta.servlet.http.HttpServletRequest;

import java.util.HashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/restaurants")
public class MenuController {
    private final MenuCatalog MENU_CATALOG;
    private final AccountFacade ACCOUNT_FACADE;

    public MenuController(MenuCatalog MENU_CATALOG, AccountFacade ACCOUNT_FACADE) {
        this.MENU_CATALOG = MENU_CATALOG;
        this.ACCOUNT_FACADE = ACCOUNT_FACADE;
    }

    @GetMapping("/{restaurantId}/menu")
    public List<MenuItemView> menu(@PathVariable Long restaurantId, HttpServletRequest servletRequest) {
        CurrentUser user = currentUser(servletRequest);
        if (user.role() == AccountType.RESTAURANT && !restaurantId.equals(user.restaurantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Restaurants can only view their own menu");
        }
        return MENU_CATALOG.menu(restaurantId).stream()
                .map(item -> new MenuItemView(item.id(), item.name(), item.price(), item.status()))
                .toList();
    }

    @PutMapping("/{restaurantId}/menu")
    public List<MenuItemView> publishMenu(
            @PathVariable Long restaurantId, @RequestBody MenuRequest request, HttpServletRequest servletRequest) {
        requireOwner(restaurantId, servletRequest);
        if (request == null || request.items() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Menu items are required");
        }
        try {
            var itemIds = new HashSet<String>();
            for (MenuItemRequest item : request.items()) {
                if (item == null || item.id() == null || item.id().isBlank()
                        || item.name() == null || item.name().isBlank()
                        || !itemIds.add(item.id())) {
                    throw new IllegalArgumentException("Menu items need unique IDs and names");
                }
            }
            return MENU_CATALOG.publish(restaurantId, request.items().stream()
                    .map(item -> new com.enchantea.domain.ord.MenuItem(
                            item.id(), item.name().trim(), item.price(), item.status()))
                    .toList()).stream()
                    .map(item -> new MenuItemView(item.id(), item.name(), item.price(), item.status()))
                    .toList();
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid menu item", exception);
        }
    }

    @PatchMapping("/{restaurantId}/menu/{itemId}/status")
    public MenuItemView updateItemStatus(
            @PathVariable Long restaurantId, @PathVariable String itemId,
            @RequestBody MenuStatusRequest request, HttpServletRequest servletRequest) {
        requireOwner(restaurantId, servletRequest);
        if (request == null || request.status() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Menu item status is required");
        }
        try {
            var item = MENU_CATALOG.updateStatus(restaurantId, itemId, request.status());
            return new MenuItemView(item.id(), item.name(), item.price(), item.status());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, exception.getMessage(), exception);
        }
    }

    private void requireOwner(Long restaurantId, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        if (user.role() != AccountType.RESTAURANT || !restaurantId.equals(user.restaurantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Restaurant owner account required");
        }
    }

    private CurrentUser currentUser(HttpServletRequest servletRequest) {
        User user = ACCOUNT_FACADE.requireLoggedIn(servletRequest.getSession(false));
        AccountType accountType = user.getAccountType();
        Long restaurantId = user instanceof Restaurant ? user.getUserId() : null;
        return new CurrentUser(user.getUserId(), accountType, restaurantId);
    }

    public record MenuItemView(String id, String name, double price, MenuItemStatus status) { }
    public record MenuItemRequest(String id, String name, double price, MenuItemStatus status) { }
    public record MenuRequest(List<MenuItemRequest> items) { }
    public record MenuStatusRequest(MenuItemStatus status) { }
}
