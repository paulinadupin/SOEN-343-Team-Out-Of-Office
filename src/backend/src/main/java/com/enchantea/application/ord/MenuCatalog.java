package com.enchantea.application.ord;

import com.enchantea.domain.ord.MenuItem;
import com.enchantea.domain.ord.MenuItemStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import org.springframework.stereotype.Component;

@Component
public class MenuCatalog {
    private final Map<Long, List<MenuItem>> MENUS = new HashMap<>();

    public synchronized void setMenu(Long restaurantId, List<MenuItem> items) {
        MENUS.put(restaurantId, List.copyOf(items));
    }

    public synchronized List<MenuItem> menu(Long restaurantId) {
        return MENUS.getOrDefault(restaurantId, List.of());
    }

    public synchronized Optional<MenuItem> find(Long restaurantId, String itemId) {
        return menu(restaurantId).stream()
                .filter(item -> item.id().equals(itemId))
                .findFirst();
    }

    public synchronized List<MenuItem> publish(Long restaurantId, List<MenuItem> items) {
        List<MenuItem> published = List.copyOf(items);
        MENUS.put(restaurantId, published);
        return published;
    }

    public synchronized MenuItem updateStatus(Long restaurantId, String itemId, MenuItemStatus status) {
        List<MenuItem> updated = new ArrayList<>(menu(restaurantId));
        int index = -1;
        for (int i = 0; i < updated.size(); i++) {
            if (updated.get(i).id().equals(itemId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            throw new IllegalArgumentException("Menu item not found");
        }
        MenuItem existing = updated.get(index);
        MenuItem changed = new MenuItem(existing.id(), existing.name(), existing.price(), status);
        updated.set(index, changed);
        MENUS.put(restaurantId, List.copyOf(updated));
        return changed;
    }
}
