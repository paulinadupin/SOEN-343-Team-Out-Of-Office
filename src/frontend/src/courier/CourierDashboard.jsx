import { useState } from 'react'
import Map from "../components/Map";
import { useEffect } from "react";
import { useAuth } from '../app/AuthContext';
import { getCourierDashboard, getCourierMap } from "../app/api";
import "./CourierDashboard.css";

function CourierDashboard() {
    const [courierMap, setCourierMap] = useState();
    const [error, setError] = useState();
    const [metrics, setMetrics] = useState();
    const [metricsError, setMetricsError] = useState();
    const {user} = useAuth();

    useEffect(() => {
        getCourierMap()
        .then(setCourierMap)
        .catch((requestError) => setError(requestError.message));
    }, []);

    useEffect(() => {
        let isMounted = true;
        const loadMetrics = () => {
            getCourierDashboard()
                .then((response) => {
                    if (isMounted) {
                        setMetrics(response);
                        setMetricsError(null);
                    }
                })
                .catch((requestError) => {
                    if (isMounted) setMetricsError(requestError.message);
                });
        };

        loadMetrics();
        const interval = setInterval(loadMetrics, 5000);
        return () => {
            isMounted = false;
            clearInterval(interval);
        };
    }, []);

    return (
        <div className="dashboard-content courier-dashboard">
            <h1>Courier Overview</h1>
            <h2 className="courier-section-title">Today</h2>
            {error && <p className="courier-error" role="alert">{error}</p>}
            {metricsError && <p className="courier-error" role="alert">{metricsError}</p>}
            <ul>
                <li>
                    <span>Deliveries completed</span>
                    <strong>{metrics?.deliveriesCompleted ?? "—"}</strong>
                </li>
                <li>
                    <span>Active deliveries</span>
                    <strong>{metrics?.activeDeliveries ?? "—"}</strong>
                </li>
                <li>
                    <span>Earned so far</span>
                    <strong>{metrics ? `$${metrics.earnedSoFar.toFixed(2)}` : "—"}</strong>
                </li>
            </ul>
            {courierMap && (
                <Map
                    restaurants={courierMap.restaurants}
                    onDutyCouriers={courierMap.couriers}
                    customer={courierMap.customer}
                    userLocation={user?.location}
                />
            )}
        </div>
    )
}

export default CourierDashboard
