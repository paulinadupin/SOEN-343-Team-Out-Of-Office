import { useEffect, useState } from "react";
import { useAuth } from '../../app/AuthContext';
import {
    getCurrentRestaurant,
    getRestaurantMenu,
    getRestaurantMap,
    getRestaurantOrders,
    publishRestaurantMenu,
    updateMenuItemStatus,
    updateRestaurantStatus
} from "../../app/api";
import RestaurantHeader from "../../components/RestaurantHeader";
import MenuItem from "../../components/MenuItem";
import './RestaurantDashboard.css';
import Map from "../../components/Map";

function MenuItemEditor({ item, saving, onCancel, onSave }) {
    const [name, setName] = useState(item?.name ?? "");
    const [price, setPrice] = useState(item?.price ?? "");

    function submit(event) {
        event.preventDefault();
        onSave({ name: name.trim(), price: Number(price) });
    }

    return (
        <div className="menu-editor-backdrop" role="presentation" onMouseDown={(event) => {
            if (event.target === event.currentTarget) onCancel();
        }}>
            <form className="menu-editor-dialog" role="dialog" aria-modal="true" aria-labelledby="menu-editor-title" onSubmit={submit}>
                <h2 id="menu-editor-title">{item ? "Modify menu item" : "Add menu item"}</h2>
                <label>
                    Name
                    <input autoFocus value={name} onChange={(event) => setName(event.target.value)} required maxLength={100} />
                </label>
                <label>
                    Price
                    <input type="number" min="0" step="0.01" value={price} onChange={(event) => setPrice(event.target.value)} required />
                </label>
                <div className="menu-editor-dialog-actions">
                    <button type="button" onClick={onCancel}>Cancel</button>
                    <button type="submit" disabled={saving || !name.trim()}>{saving ? "Saving..." : "Save"}</button>
                </div>
            </form>
        </div>
    );
}

function RestaurantDashboard() {
    const [restaurant, setRestaurant] = useState(null);
    const [menu, setMenu] = useState([]);
    const [error, setError] = useState("");
    const [restaurantMap, setRestaurantMap] = useState();
    const [orders, setOrders] = useState([]);
    const [editingMenuItem, setEditingMenuItem] = useState(null);
    const [menuSaving, setMenuSaving] = useState(false);
    const [statusSaving, setStatusSaving] = useState(false);
    const {user} = useAuth();
    

    useEffect(() => {
        getCurrentRestaurant()
            .then((currentRestaurant) => {
                setRestaurant(currentRestaurant);
                return getRestaurantMenu(currentRestaurant.userId);
            })
            .then(setMenu)
            .catch(() => setError("Could not load restaurant information."));
    }, []);

    useEffect(() => {
        getRestaurantMap()
        .then(setRestaurantMap)
        .catch((requestError) => setError(requestError.message));
    }, []);

    useEffect(() => {
        getRestaurantOrders()
            .then(setOrders)
            .catch((requestError) => setError(requestError.message));
    }, []);

    function handleOrderAction(updatedOrder) {
        setOrders((currentOrders) => currentOrders.map((order) => (
            order.id === updatedOrder.id ? updatedOrder : order
        )));
    }

    async function saveMenuItem(values) {
        if (!restaurant) return;
        setMenuSaving(true);
        try {
            const updatedMenu = editingMenuItem
                ? menu.map((item) => item.id === editingMenuItem.id ? { ...item, ...values } : item)
                : [...menu, {
                    id: `menu-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
                    ...values,
                    status: "AVAILABLE",
                }];
            const saved = await publishRestaurantMenu(restaurant.userId, updatedMenu);
            setMenu(saved);
            setEditingMenuItem(null);
        } catch (requestError) {
            setError(requestError.message);
        } finally {
            setMenuSaving(false);
        }
    }

    async function toggleSoldOut(item) {
        try {
            const updated = await updateMenuItemStatus(
                restaurant.userId,
                item.id,
                item.status === "SOLD_OUT" ? "AVAILABLE" : "SOLD_OUT"
            );
            setMenu((items) => items.map((candidate) => candidate.id === updated.id ? updated : candidate));
        } catch (requestError) {
            setError(requestError.message);
        }
    }

    async function toggleRestaurantPause() {
        const status = restaurant.status === "OPEN" ? "PAUSED" : "OPEN";
        setStatusSaving(true);
        try {
            const updated = await updateRestaurantStatus(restaurant.userId, status);
            setRestaurant(updated);
        } catch (requestError) {
            setError(requestError.message);
        } finally {
            setStatusSaving(false);
        }
    }

    return (
        <div className="restaurant-dashboard">
            {error && <p>{error}</p>}
            {restaurant ? (
                <div>
                    <RestaurantHeader
                        name={restaurant.name}
                        address={`${restaurant.position.lat}, ${restaurant.position.lng}`}
                        status={restaurant.status}
                        onTogglePause={toggleRestaurantPause}
                        pauseDisabled={statusSaving}
                    />
                    <h1>Restaurant dashboard</h1>
                    <h2>Menu</h2>
                    <div className="menu-items">
                        {menu.map((item) => (
                            <MenuItem
                                key={item.id}
                                itemId={item.id}
                                restaurantId={restaurant.userId}
                                name={item.name}
                                price={item.price.toFixed(2)}
                                status={item.status}
                                image="/bubble-tea-test.jpg"
                                canManage
                                onModify={() => setEditingMenuItem(item)}
                                onToggleAvailability={() => toggleSoldOut(item)}
                            />
                        ))}
                        <button type="button" className="menu-item-add" aria-label="Add a menu item" onClick={() => setEditingMenuItem(false)}>
                            <span aria-hidden="true">+</span>
                            Add menu item
                        </button>
                    </div>
                </div>
            ) : !error ? (
                <p>Loading restaurant information...</p>
            ) : null}
            {restaurantMap && (
                <div>
                    <h1>Map</h1>
                    <Map
                        restaurants={restaurantMap.restaurants}
                        onDutyCouriers={restaurantMap.couriers}
                        userLocation={user?.location}
                        queueOrders={orders.filter((order) =>
                            ['PLACED', 'ACCEPTED', 'PREPARING'].includes(order.status)
                        )}
                        canManageQueue
                        onOrderAction={handleOrderAction}
                    />
                </div>
            )}
            {editingMenuItem !== null && (
                <MenuItemEditor
                    key={editingMenuItem ? editingMenuItem.id : "new-menu-item"}
                    item={editingMenuItem || null}
                    saving={menuSaving}
                    onCancel={() => setEditingMenuItem(null)}
                    onSave={saveMenuItem}
                />
            )}
        </div>
    )
}

export default RestaurantDashboard;
