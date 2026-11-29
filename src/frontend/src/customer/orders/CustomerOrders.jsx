import { useCallback, useEffect, useState } from 'react'
import { getCustomerOrders, getOrderHistory, updateOrder } from '../../app/api'
import './CustomerOrders.css'

const POLL_INTERVAL_MS = 15000

function displayStatus(status) {
    return status.replace(/_/g, ' ').toLowerCase().replace(/^\w/, (letter) => letter.toUpperCase())
}

function formatTime(value) {
    if (!value) return '-'
    const date = new Date(value)
    return Number.isNaN(date.getTime()) ? '-' : date.toLocaleString()
}

function formatCurrency(value) {
    return `$${Number(value ?? 0).toFixed(2)}`
}

function CustomerOrders() {
    const [orders, setOrders] = useState([])
    const [history, setHistory] = useState([])
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState(null)
    const [notice, setNotice] = useState(null)
    const [busyOrderId, setBusyOrderId] = useState(null)

    const loadOrders = useCallback(async () => {
        const [ordersResult, historyResult] = await Promise.allSettled([
            getCustomerOrders(),
            getOrderHistory(),
        ])

        if (ordersResult.status === 'fulfilled') setOrders(ordersResult.value)
        if (historyResult.status === 'fulfilled') setHistory(historyResult.value)

        const failed = [ordersResult, historyResult].find((result) => result.status === 'rejected')
        setError(failed ? failed.reason.message : null)
        setLoading(false)
    }, [])

    useEffect(() => {
        let current = true
        const refresh = () => {
            if (current) void loadOrders()
        }
        Promise.resolve().then(refresh)
        const interval = setInterval(refresh, POLL_INTERVAL_MS)
        return () => {
            current = false
            clearInterval(interval)
        }
    }, [loadOrders])

    async function handleCancel(orderId) {
        setBusyOrderId(orderId)
        setError(null)
        setNotice(null)
        try {
            await updateOrder(orderId, 'cancel/customer')
            await loadOrders()
            setNotice('Order cancelled.')
        } catch (requestError) {
            setError(requestError.message)
        } finally {
            setBusyOrderId(null)
        }
    }

    return (
        <main className="customer-orders">
            <h1>My Orders</h1>
            {loading && <p role="status">Loading orders...</p>}
            {error && <p role="alert">{error}</p>}
            {notice && <p role="status">{notice}</p>}

            <section aria-labelledby="active-orders-heading">
                <h2 id="active-orders-heading">Current orders</h2>
                {orders.length === 0 ? (
                    !loading && <p>No current orders.</p>
                ) : (
                    <div className="customer-order-list">
                        {orders.map((order) => (
                            <article className="customer-order-card" key={order.id}>
                                <div className="customer-order-heading">
                                    <div>
                                        <p className="customer-order-eyebrow">Order</p>
                                        <h3>#{order.id.slice(0, 8)}</h3>
                                    </div>
                                    <span className={`customer-order-status customer-order-status--${order.status.toLowerCase()}`}>
                                        {displayStatus(order.status)}
                                    </span>
                                </div>
                                <div className="customer-order-meta">
                                    <p><span>Restaurant</span>{order.restaurantName}</p>
                                    <p><span>Placed</span>{formatTime(order.placedAt)}</p>
                                </div>
                                <ul className="customer-order-lines">
                                    {order.lines.map((line, index) => (
                                        <li key={`${line.itemId}-${index}`}>
                                            <span>{line.name ?? line.itemId} × {line.quantity}</span>
                                            <span>{formatCurrency(line.lineTotal)}</span>
                                        </li>
                                    ))}
                                </ul>
                                {order.charge && (
                                    <div className="customer-order-breakdown">
                                        <h4>Order price breakdown</h4>
                                        <p><span>Subtotal</span>{formatCurrency(order.charge.subtotal)}</p>
                                        <p><span>Delivery fee</span>{formatCurrency(order.charge.deliveryFee)}</p>
                                        <p><span>Service fee</span>{formatCurrency(order.charge.serviceFee)}</p>
                                        {order.charge.discount > 0 && (
                                            <p>
                                                <span>Discount</span>
                                                -{formatCurrency(order.charge.discount)}
                                            </p>
                                        )}
                                        {order.charge.smallOrderSurcharge > 0 && (
                                            <p>
                                                <span>Small-order surcharge</span>
                                                {formatCurrency(order.charge.smallOrderSurcharge)}
                                            </p>
                                        )}
                                        <p className="customer-order-total">
                                            <span>Order total</span>
                                            <strong>{formatCurrency(order.charge.total)}</strong>
                                        </p>
                                    </div>
                                )}
                                {order.status === 'PLACED' && (
                                    <button
                                        className="customer-order-cancel"
                                        type="button"
                                        disabled={busyOrderId === order.id}
                                        onClick={() => handleCancel(order.id)}
                                    >
                                        {busyOrderId === order.id ? 'Cancelling...' : 'Cancel order'}
                                    </button>
                                )}
                            </article>
                        ))}
                    </div>
                )}
            </section>

            <section aria-labelledby="order-history-heading">
                <h2 id="order-history-heading">Order history</h2>
                {history.length === 0 ? (
                    !loading && <p>No past orders.</p>
                ) : (
                    <div className="customer-order-list">
                        {history.map((entry) => {
                            const { summary } = entry
                            return (
                                <article className="customer-order-card" key={summary.orderId}>
                                    <div className="customer-order-heading">
                                        <div>
                                            <p className="customer-order-eyebrow">Order</p>
                                            <h3>#{summary.orderId.slice(0, 8)}</h3>
                                        </div>
                                        <span className={`customer-order-status customer-order-status--${summary.finalStatus.toLowerCase()}`}>
                                            {displayStatus(summary.finalStatus)}
                                        </span>
                                    </div>
                                    <div className="customer-order-meta">
                                        <p><span>Restaurant</span>{summary.restaurantName}</p>
                                        <p><span>Placed</span>{formatTime(summary.placedAt)}</p>
                                    </div>
                                    <ul className="customer-order-lines">
                                        {summary.lines.map((line, index) => (
                                            <li key={`${line.itemId}-${index}`}>
                                                <span>{line.name} × {line.quantity}</span>
                                                <span>{formatCurrency(line.lineTotal)}</span>
                                            </li>
                                        ))}
                                    </ul>
                                    {summary.charge && (
                                        <div className="customer-order-breakdown">
                                            <h4>Order price breakdown</h4>
                                            <p><span>Subtotal</span>{formatCurrency(summary.charge.subtotal)}</p>
                                            <p><span>Delivery fee</span>{formatCurrency(summary.charge.deliveryFee)}</p>
                                            <p><span>Service fee</span>{formatCurrency(summary.charge.serviceFee)}</p>
                                            {summary.charge.discount > 0 && (
                                                <p>
                                                    <span>Discount</span>
                                                    -{formatCurrency(summary.charge.discount)}
                                                </p>
                                            )}
                                            {summary.charge.smallOrderSurcharge > 0 && (
                                                <p>
                                                    <span>Small-order surcharge</span>
                                                    {formatCurrency(summary.charge.smallOrderSurcharge)}
                                                </p>
                                            )}
                                            <p className="customer-order-total">
                                                <span>Order total</span>
                                                <strong>{formatCurrency(summary.charge.total)}</strong>
                                            </p>
                                        </div>
                                    )}
                                    {summary.finalStatus === 'REFUNDED' && entry.refundedTotal > 0 && (
                                        <div className="customer-order-payment">
                                            <p><span>Refunded</span>{formatCurrency(entry.refundedTotal)}</p>
                                        </div>
                                    )}
                                </article>
                            )
                        })}
                    </div>
                )}
            </section>
        </main>
    )
}

export default CustomerOrders
