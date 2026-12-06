import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import apiClient from '../api/client'
import { useAuth } from '../auth/useAuth'
import { openSupportChat, subscribeNotifications } from './notificationStore'

function NotificationTypeBadge({ type }) {
  if (type === 'payment') return <span className="notif-type-icon notif-type-icon--payment" aria-hidden="true">₫</span>
  if (type === 'message') return <span className="notif-type-icon notif-type-icon--message" aria-hidden="true">💬</span>
  return <span className="notif-type-icon" aria-hidden="true">★</span>
}

export default function NotificationBell() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState([])
  const containerRef = useRef(null)

  useEffect(() => {
    if (!user) return undefined

    let cancelled = false

    async function fetchNotifications() {
      try {
        const { data } = await apiClient.get('/notifications')
        if (!cancelled && Array.isArray(data)) {
          setItems(data)
        }
      } catch {
        // Ignore transient polling errors
      }
    }

    fetchNotifications()
    const unsubscribe = subscribeNotifications(fetchNotifications)
    const timer = window.setInterval(fetchNotifications, 30_000)

    return () => {
      cancelled = true
      unsubscribe()
      window.clearInterval(timer)
    }
  }, [user])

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

  const unreadCount = items.filter((item) => !item.read).length

  async function handleItemClick(item) {
    if (!item.read) {
      setItems((current) => current.map((entry) =>
        entry.id === item.id ? { ...entry, read: true } : entry))
      apiClient.patch(`/notifications/${item.id}/read`).catch(() => {})
    }
    setOpen(false)
    const isSupportNotif = item.link?.startsWith('#support')
      || (item.type === 'message' && item.title?.toLowerCase().includes('hỗ trợ'))
    if (isSupportNotif) {
      let customerId = null
      if (item.link?.includes('customerId=')) {
        const parsed = Number(new URLSearchParams(item.link.split('?')[1] || '').get('customerId'))
        if (Number.isFinite(parsed) && parsed > 0) customerId = parsed
      }
      openSupportChat(customerId)
      return
    }
    if (item.link) navigate(item.link)
  }

  async function handleMarkAllRead() {
    setItems((current) => current.map((entry) => ({ ...entry, read: true })))
    apiClient.patch('/notifications/read-all').catch(() => {})
  }

  async function handleClearAll() {
    setItems([])
    apiClient.delete('/notifications').catch(() => {})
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
            {user && items.length > 0 && (
              <div className="notification-popover-actions">
                {unreadCount > 0 && (
                  <button type="button" onClick={handleMarkAllRead}>
                    Đã đọc hết
                  </button>
                )}
                <button type="button" onClick={handleClearAll}>
                  Xóa hết
                </button>
              </div>
            )}
          </div>

          {!user ? (
            <p className="notification-empty">Đăng nhập để nhận thông báo đơn hàng và bình luận.</p>
          ) : items.length === 0 ? (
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
