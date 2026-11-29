import { useMemo, useState } from "react";
import { CartContext } from "./CartContextValue";

export function CartProvider({ children }) {
    const [items, setItems] = useState([]);

    function addItem(item) {
        setItems((currentItems) => {
            const existingItem = currentItems.find(
                (currentItem) =>
                    currentItem.restaurantId === item.restaurantId
                    && currentItem.itemId === item.itemId
            );

            if (existingItem) {
                return currentItems.map((currentItem) =>
                    currentItem.name === item.name
                        ? { ...currentItem, quantity: currentItem.quantity + 1 }
                        : currentItem
                );
            }

            return [...currentItems, { ...item, quantity: 1 }];
        });
    }

    function clearCart() {
        setItems([]);
    }

    function removeItem(itemToRemove) {
        setItems((currentItems) => currentItems.filter((item) => item !== itemToRemove));
    }

    const itemCount = useMemo(
        () => items.reduce((total, item) => total + item.quantity, 0),
        [items]
    );

    return (
        <CartContext.Provider value={{ items, itemCount, addItem, removeItem, clearCart }}>
            {children}
        </CartContext.Provider>
    );
}
