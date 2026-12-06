import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import apiClient from '../api/client'
import { useAuth } from '../auth/useAuth'
import { formatPrice } from '../utils/formatPrice'
import {
  clearNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  pushNotification,
  readNotifications,
  readOrderSnapshot,
  subscribeNotifications,
  writeOrderSnapshot,
} from './notificationStore'

const ORDER_STATUS_LABELS = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  SHIPPED: 'Đang giao hàng',
  DELIVERED: 'Đã giao hàng',
  COMPLETED: 'Hoàn thành',
  CANCELLED: 'Đã hủy',
}

function NotificationTypeBadge({ type }) {
  if (type === 'payment') return <span className="notif-type-icon notif-type-icon--payment" aria-hidden="true">₫</span>
  if (type === 'message') return <span className="notif-type-icon notif-type-icon--message" aria-hidden="true">💬</span>
  return <span className="notif-type-icon" aria-hidden="true">★</span>
}

export default function NotificationBell() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const userId = user?.id
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState(() => readNotifications(userId))
  const containerRef = useRef(null)

  useEffect(() => {
    return subscribeNotifications(() => {
      setItems(readNotifications(userId))
    })
  }, [userId])

  useEffect(() => {
    if (!open) return undefined
    function handleOutsideClick(event) {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false)
      }
    }
    function handleEscape(event) {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', handleOutsideClick)
    document.addEventListener('keydown', handleEscape)
    return () => {
      document.removeEventListener('mousedown', handleOutsideClick)
      document.removeEventListener('keydown', handleEscape)
    }
  }, [open])

  useEffect(() => {
    if (!user || (user.role !== 'CUSTOMER' && user.role !== 'ADMIN')) return undefined

    let cancelled = false

    async function syncOrderNotifications() {
      try {
        const endpoint = user.role === 'ADMIN' ? '/admin/orders' : '/orders'
        const { data } = await apiClient.get(endpoint)
        if (cancelled || !Array.isArray(data)) return

        const previous = readOrderSnapshot(user.id)
        const nextSnapshot = {}
        for (const order of data) {
          nextSnapshot[order.id] = order.status
        }

        if (previous) {
          if (user.role === 'ADMIN') {
            for (const order of data) {
              if (!previous[order.id]) {
                pushNotification(user.id, {
                  title: 'Đơn hàng mới cần xử lý',
                  message: `Đơn ${order.orderNumber} (${formatPrice(order.totalAmount)}) vừa được tạo.`,
                  type: 'payment',
                  link: '/admin',
                })
              }
            }
          } else {
            for (const order of data) {
              const prevStatus = previous[order.id]
              if (prevStatus && prevStatus !== order.status) {
                const statusLabel = ORDER_STATUS_LABELS[order.status] || order.status
                pushNotification(user.id, {
                  title: 'Cập nhật đơn hàng',
                  message: `Đơn ${order.orderNumber} đã chuyển sang: ${statusLabel}.`,
                  type: 'payment',
                  link: '/orders',
                })
              }
            }
          }
        }

        writeOrderSnapshot(user.id, nextSnapshot)
      } catch {
        // Ignore background polling errors
      }
    }

    syncOrderNotifications()
    const timer = window.setInterval(syncOrderNotifications, 60_000)
    return () => {
      cancelled = true
      window.clearInterval(timer)
    }
  }, [user])

  const unreadCount = items.filter((item) => !item.read).length

  function handleItemClick(item) {
    markNotificationRead(userId, item.id)
    setOpen(false)
    if (item.link) navigate(item.link)
  }

  return (
    <div className="notification-wrapper" ref={containerRef}>
      <button
        type="button"
        className={`header-bell${open ? ' is-open' : ''}`}
        title="Thông báo"
        aria-label={`Thông báo${unreadCount > 0 ? `, ${unreadCount} chưa đọc` : ''}`}
        aria-expanded={open}
        onClick={() => setOpen((current) => !current)}
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
          <path d="M13.73 21a2 2 0 0 1-3.46 0" />
        </svg>
        {unreadCount > 0 && <span className="header-bell-count">{unreadCount > 99 ? '99+' : unreadCount}</span>}
      </button>

      {open && (
        <div className="notification-popover" role="dialog" aria-label="Danh sách thông báo">
          <div className="notification-popover-header">
            <strong>Thông báo</strong>
            {items.length > 0 && (
              <div className="notification-popover-actions">
                {unreadCount > 0 && (
                  <button type="button" onClick={() => markAllNotificationsRead(userId)}>
                    Đã đọc hết
                  </button>
                )}
                <button type="button" onClick={() => clearNotifications(userId)}>
                  Xóa hết
                </button>
              </div>
            )}
          </div>

          {items.length === 0 ? (
            <p className="notification-empty">Chưa có thông báo nào.</p>
          ) : (
            <ul className="notification-list">
              {items.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    className={`notification-item${item.read ? '' : ' is-unread'}`}
                    onClick={() => handleItemClick(item)}
                  >
                    <NotificationTypeBadge type={item.type} />
                    <div className="notification-item-copy">
                      <strong>{item.title}</strong>
                      <p>{item.message}</p>
                      <time dateTime={item.createdAt}>
                        {new Date(item.createdAt).toLocaleString('vi-VN')}
                      </time>
                    </div>
                    {!item.read && <span className="notification-unread-dot" aria-hidden="true" />}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  )
}
