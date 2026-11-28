import './RestaurantHeader.css';
import { formatRestaurantStatus } from '../app/formatRestaurantStatus';

function RestaurantHeader({name, address, status, onTogglePause, pauseDisabled = false}) {
  const statusLabel = formatRestaurantStatus(status);

  return (
    <div className="restaurant-header">
      <h1 className="title">{name}</h1>
      <p className="address">{address}</p>
      <div className="restaurant-status-controls">
        <div className={`status ${statusLabel}`}>
          <svg width="19" height="19">
            <circle cx="8" cy="8" r="6"/>
          </svg>
          {statusLabel}
        </div>
        {onTogglePause && (
          <button
            type="button"
            className="restaurant-pause-toggle"
            role="switch"
            aria-label="Restaurant accepting orders"
            aria-checked={status === 'OPEN'}
            disabled={pauseDisabled}
            onClick={onTogglePause}
          >
            <span className="restaurant-toggle-track" aria-hidden="true"><span /></span>
            {status === 'OPEN' ? 'Accepting orders' : status === 'PAUSED' ? 'Paused' : 'Closed'}
          </button>
        )}
      </div>
    </div>
  );
}

export default RestaurantHeader;
