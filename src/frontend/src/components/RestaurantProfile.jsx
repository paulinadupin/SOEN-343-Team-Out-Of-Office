import './RestaurantProfile.css';
import { formatRestaurantStatus } from '../app/formatRestaurantStatus';
import { reverseGeocode } from '../app/api';
import { useEffect, useState } from 'react';

function RestaurantProfile({ name, position, status, onClick }) {
    const [address, setAddress] = useState(null);
    const statusLabel = formatRestaurantStatus(status);

    useEffect(() => {
        let current = true;

        if (!position) {
            setAddress('Location unavailable');
            return () => { current = false; };
        }

        setAddress(null);
        reverseGeocode(position.lat, position.lng)
            .then((value) => {
                if (current) setAddress(value);
            })
            .catch(() => {
                if (current) setAddress(`${position.lat}, ${position.lng}`);
            });

        return () => { current = false; };
    }, [position]);

    return (
        <div
            className="restaurant-profile"
            onClick={onClick}
            onKeyDown={(event) => {
                if (event.key === 'Enter' || event.key === ' ') {
                    event.preventDefault();
                    onClick();
                }
            }}
            role="button"
            tabIndex="0"
        >
            <h2>{name}</h2>
            <p className="restaurant-profile-address">
                {address ?? 'Loading address...'}
            </p>
            <span className={`restaurant-profile-status ${statusLabel}`}>
                {statusLabel}
            </span>
        </div>
    );
}

export default RestaurantProfile;
