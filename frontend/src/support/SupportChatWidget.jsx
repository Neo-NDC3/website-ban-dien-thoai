import { useEffect, useRef, useState } from 'react'
import { NavLink } from 'react-router-dom'
import apiClient from '../api/client'
import { useAuth } from '../auth/useAuth'
import { notifyNotificationsChanged, subscribeOpenSupportChat } from '../notifications/notificationStore'

export default function SupportChatWidget() {
  const { user } = useAuth()
  const [open, setOpen] = useState(false)
  const [threads, setThreads] = useState([])
  const [selectedCustomer, setSelectedCustomer] = useState(null)
  const [messages, setMessages] = useState([])
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')
  const messagesEndRef = useRef(null)

  const isStaffOrAdmin = Boolean(user && (user.role === 'ADMIN' || user.role === 'EMPLOYEE'))

  useEffect(() => {
    return subscribeOpenSupportChat(async (event) => {
      setOpen(true)
      const targetCustomerId = event?.detail?.customerId
      if (!isStaffOrAdmin || !targetCustomerId) return
      try {
        const { data } = await apiClient.get('/support/threads')
        if (Array.isArray(data)) {
          setThreads(data)
          const match = data.find((thread) => thread.customerId === targetCustomerId)
          if (match) {
            setSelectedCustomer(match)
          }
        }
      } catch {
        // Ignore transient errors
      }
    })
  }, [isStaffOrAdmin])

  useEffect(() => {
    if (!user || !isStaffOrAdmin) return undefined

    let cancelled = false

    async function loadThreads() {
      try {
        const { data } = await apiClient.get('/support/threads')
        if (!cancelled && Array.isArray(data)) {
          setThreads(data)
        }
      } catch {
        // Ignore transient polling errors
      }
    }

    loadThreads()
    const timer = window.setInterval(loadThreads, open ? 6000 : 25000)
    return () => {
      cancelled = true
      window.clearInterval(timer)
    }
  }, [user, isStaffOrAdmin, open])

  useEffect(() => {
    if (!open || !user) return undefined
    if (isStaffOrAdmin && !selectedCustomer) return undefined

    let cancelled = false

    async function loadMessages() {
      try {
        const url = isStaffOrAdmin
          ? `/support/threads/${selectedCustomer.customerId}/messages`
          : '/support/messages'
        const { data } = await apiClient.get(url)
        if (!cancelled && Array.isArray(data)) {
          setMessages(data)
          setError('')
        }
      } catch {
        if (!cancelled) {
          setError('Không tải được tin nhắn hỗ trợ.')
        }
      }
    }

    loadMessages()
    const timer = window.setInterval(loadMessages, 6000)
    return () => {
      cancelled = true
      window.clearInterval(timer)
    }
  }, [open, user, isStaffOrAdmin, selectedCustomer])

  useEffect(() => {
    if (open && messagesEndRef.current) {
      messagesEndRef.current.scrollIntoView({ behavior: 'smooth' })
    }
  }, [messages, open])

  async function handleSend(event) {
    event.preventDefault()
    const trimmed = draft.trim()
    if (!trimmed || !user) return

    setSending(true)
    setError('')
    try {
      const url = isStaffOrAdmin
        ? `/support/threads/${selectedCustomer.customerId}/messages`
        : '/support/messages'
      const { data } = await apiClient.post(url, { content: trimmed })
      setMessages((current) => [...current, data])
      setDraft('')
      notifyNotificationsChanged()
    } catch (err) {
      setError(err?.response?.data?.message || 'Không gửi được tin nhắn.')
    } finally {
      setSending(false)
    }
  }

  async function handleUploadChatImage(event) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file || !user) return

    setSending(true)
    setError('')
    try {
      const formData = new FormData()
      formData.append('image', file)
      const { data: uploadData } = await apiClient.post('/support/images', formData)
      const url = isStaffOrAdmin
        ? `/support/threads/${selectedCustomer.customerId}/messages`
        : '/support/messages'
      const { data } = await apiClient.post(url, {
        content: draft.trim() || '[Ảnh chụp bill / chuyển khoản]',
        imageUrl: uploadData?.imageUrl,
      })
      setMessages((current) => [...current, data])
      setDraft('')
      notifyNotificationsChanged()
    } catch (err) {
      setError(err?.response?.data?.message || 'Không gửi được ảnh bill.')
    } finally {
      setSending(false)
    }
  }

  const totalUnread = isStaffOrAdmin
    ? threads.reduce((sum, thread) => sum + Number(thread.unreadCount || 0), 0)
    : 0

  return (
    <div className="support-widget">
      {open && (
        <section className="support-chat-box" aria-label="Hỗ trợ trực tuyến">
          <header className="support-chat-header">
            <div className="support-chat-title">
              {isStaffOrAdmin && selectedCustomer && (
                <button
                  type="button"
                  className="support-back-btn"
                  aria-label="Quay lại danh sách hỗ trợ"
                  onClick={() => {
                    setSelectedCustomer(null)
                    setMessages([])
                  }}
                >
                  ←
                </button>
              )}
              <div>
                <strong>
                  {isStaffOrAdmin
                    ? (selectedCustomer ? selectedCustomer.customerName : 'Hỗ trợ khách hàng')
                    : 'Hỗ trợ PhoneStore'}
                </strong>
                <span>
                  {isStaffOrAdmin
                    ? (selectedCustomer ? selectedCustomer.customerEmail : `${threads.length} cuộc trò chuyện`)
                    : 'Chat trực tiếp với Admin'}
                </span>
              </div>
            </div>
            <button
              type="button"
              className="support-close-btn"
              aria-label="Đóng khung hỗ trợ"
              onClick={() => setOpen(false)}
            >
              ×
            </button>
          </header>

          {!user ? (
            <div className="support-login-box">
              <p>Đăng nhập để nhắn tin trực tiếp với Admin và nhận tư vấn sản phẩm.</p>
              <NavLink className="primary-button" to="/login" onClick={() => setOpen(false)}>
                Đăng nhập để chat
              </NavLink>
            </div>
          ) : isStaffOrAdmin && !selectedCustomer ? (
            <div className="support-thread-list-wrap">
              {threads.length === 0 ? (
                <p className="support-empty">Chưa có tin nhắn hỗ trợ nào từ khách hàng.</p>
              ) : (
                <ul className="support-thread-list">
                  {threads.map((thread) => (
                    <li key={thread.customerId}>
                      <button
                        type="button"
                        className="support-thread-item"
                        onClick={() => {
                          setSelectedCustomer(thread)
                          setThreads((current) => current.map((item) =>
                            item.customerId === thread.customerId ? { ...item, unreadCount: 0 } : item))
                        }}
                      >
                        <span className="support-thread-avatar" aria-hidden="true">
                          {(thread.customerName || 'K').trim().charAt(0).toUpperCase()}
                        </span>
                        <div className="support-thread-copy">
                          <strong>{thread.customerName}</strong>
                          <p>{thread.lastMessage}</p>
                        </div>
                        {thread.unreadCount > 0 && (
                          <span className="support-thread-unread">{thread.unreadCount}</span>
                        )}
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          ) : (
            <>
              <div className="support-messages-wrap">
                {messages.length === 0 ? (
                  <p className="support-empty">
                    {isStaffOrAdmin
                      ? 'Chưa có tin nhắn nào.'
                      : 'Xin chào! Bạn cần tư vấn điện thoại hay hỗ trợ đơn hàng? Hãy nhắn cho Admin nhé.'}
                  </p>
                ) : (
                  <ul className="support-messages-list">
                    {messages.map((msg) => {
                      const isMine = msg.senderId === user.id
                      return (
                        <li key={msg.id} className={`support-msg${isMine ? ' is-mine' : ''}`}>
                          {!isMine && (
                            <span className="support-msg-sender">
                              {msg.senderName}
                              {(msg.senderRole === 'ADMIN' || msg.senderRole === 'EMPLOYEE') ? ' · Hỗ trợ' : ''}
                            </span>
                          )}
                          <div className="support-msg-bubble">
                            {msg.imageUrl && (
                              <a className="support-msg-image-link" href={msg.imageUrl} target="_blank" rel="noreferrer">
                                <img className="support-msg-image" src={msg.imageUrl} alt="Ảnh đính kèm" />
                              </a>
                            )}
                            {msg.content && <span>{msg.content}</span>}
                          </div>
                          <time dateTime={msg.createdAt}>
                            {msg.createdAt ? new Date(msg.createdAt).toLocaleTimeString('vi-VN', {
                              hour: '2-digit',
                              minute: '2-digit',
                            }) : ''}
                          </time>
                        </li>
                      )
                    })}
                  </ul>
                )}
                <div ref={messagesEndRef} />
              </div>

              {error && <p className="support-error" role="alert">{error}</p>}

              <form className="support-chat-form" onSubmit={handleSend}>
                <label className="support-attach-btn" title="Gửi ảnh bill chuyển khoản">
                  📷
                  <input
                    type="file"
                    accept="image/png,image/jpeg"
                    disabled={sending}
                    onChange={handleUploadChatImage}
                  />
                </label>
                <input
                  type="text"
                  maxLength={1000}
                  value={draft}
                  onChange={(event) => setDraft(event.target.value)}
                  placeholder="Nhập tin nhắn..."
                  aria-label="Nội dung tin nhắn hỗ trợ"
                />
                <button type="submit" disabled={sending || !draft.trim()}>
                  {sending ? '...' : 'Gửi'}
                </button>
              </form>
            </>
          )}
        </section>
      )}

      <button
        type="button"
        className={`support-launcher${open ? ' is-open' : ''}`}
        aria-label="Mở hỗ trợ trực tuyến"
        aria-expanded={open}
        onClick={() => setOpen((current) => !current)}
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z" />
        </svg>
        <span>Hỗ trợ</span>
        {totalUnread > 0 && <span className="support-launcher-badge">{totalUnread > 99 ? '99+' : totalUnread}</span>}
      </button>
    </div>
  )
}
