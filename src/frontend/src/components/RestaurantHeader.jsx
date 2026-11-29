import './RestaurantHeader.css';
import { formatRestaurantStatus } from '../app/formatRestaurantStatus';
import { reverseGeocode } from '../app/api';
import { useEffect, useState } from 'react';

function RestaurantHeader({ name, position, status }) {
  const [geocodedAddress, setGeocodedAddress] = useState(null);
  const positionKey = position ? `${position.lat}:${position.lng}` : null;
  const address = geocodedAddress?.key === positionKey
    ? geocodedAddress.value
    : null;
  const statusLabel = formatRestaurantStatus(status);

  useEffect(() => {
    let current = true;

    if (!position) {
      return () => {
        current = false;
      };
    }

    const requestKey = `${position.lat}:${position.lng}`;
    reverseGeocode(position.lat, position.lng)
      .then((value) => {
        if (current) setGeocodedAddress({ key: requestKey, value });
      })
      .catch(() => {
        if (current) setGeocodedAddress({ key: requestKey, value: null });
      });

    return () => {
      current = false;
    };
  }, [position]);

  return (
    <div className="restaurant-header">
      <h1 className="title">{name}</h1>
      <p className="address">
        {position
          ? address ?? `${position.lat}, ${position.lng}`
          : 'Location unavailable'}
      </p>
      <div className={`status ${statusLabel}`}>
        <svg width="19" height="19">
          <circle cx="8" cy="8" r="6"/>
        </svg>
        {statusLabel}
        </div>
    </div>
  );
}

export default RestaurantHeader;