import './MenuItem.css'
import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { useAuth } from '../app/AuthContext'
import { useCart } from '../app/useCart'

function MenuItem({ itemId, restaurantId, name, price, description, status, image, canManage = false, onModify, onToggleAvailability }) {
    const {user} = useAuth();
    const { addItem } = useCart();
    const [added, setAdded] = useState(false);
    const itemStatus = status || description;
    const isSoldOut = itemStatus?.trim().replace(/_/g, ' ').toUpperCase() === 'SOLD OUT';

    useEffect(() => {
        if (!added) {
            return undefined;
        }

        const timeout = setTimeout(() => setAdded(false), 1500);
        return () => clearTimeout(timeout);
    }, [added]);

    function handleAddToCart() {
        if (isSoldOut) return;
        addItem({ itemId, restaurantId: Number(restaurantId), name, price, description: itemStatus, image });
        setAdded(true);
    }

    return (
        <div className={`menu-item${isSoldOut ? ' sold-out' : ''}`}>
            <img src={image} alt={name} className="img"></img>
            <div className="content">
                <h2 className="title">{name}</h2>
                <p className="description">{isSoldOut ? 'Sold out' : 'Available'}</p>
                <p className="price">${price}</p>
            </div>
            {user && user.accountType === 'CUSTOMER' && (
               <button
                   className="add-cart"
                   onClick={handleAddToCart}
                   aria-label={`Add ${name} to cart`}
                   disabled={isSoldOut}
                   type="button"
               >
                   +
               </button>
            )}
            {canManage && (
                <div className="menu-item-management">
                    <button type="button" className="menu-item-modify" onClick={onModify}>
                        Modify
                    </button>
                    <button
                        type="button"
                        className="menu-item-availability"
                        role="switch"
                        aria-checked={!isSoldOut}
                        onClick={onToggleAvailability}
                    >
                        <span className="availability-switch" aria-hidden="true"><span /></span>
                        {isSoldOut ? 'Sold out' : 'Available'}
                    </button>
                </div>
            )}
            {added && createPortal(
                <span className="cart-feedback" role="status">Added to cart</span>,
                document.body
            )}

        </div>
    )
}

export default MenuItem
