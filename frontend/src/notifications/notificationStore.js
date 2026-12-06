const STORAGE_PREFIX = 'phonestore.notifications.v1.'
const ORDER_SNAPSHOT_PREFIX = 'phonestore.notification_orders.v1.'
const EVENT_NAME = 'phonestore:notifications-updated'
const MAX_NOTIFICATIONS = 30

function getStorageKey(userId) {
  return `${STORAGE_PREFIX}${userId || 'guest'}`
}

function getSnapshotKey(userId) {
  return `${ORDER_SNAPSHOT_PREFIX}${userId || 'guest'}`
}

export function readNotifications(userId) {
  try {
    const raw = window.localStorage.getItem(getStorageKey(userId))
    const parsed = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

function writeNotifications(userId, items) {
  try {
    window.localStorage.setItem(getStorageKey(userId), JSON.stringify(items.slice(0, MAX_NOTIFICATIONS)))
    window.dispatchEvent(new CustomEvent(EVENT_NAME, { detail: { userId: userId || 'guest' } }))
  } catch {
    // Ignore storage quota errors
  }
}

export function pushNotification(userId, { title, message, type = 'info', link = '' }) {
  const existing = readNotifications(userId)
  const item = {
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    title,
    message,
    type,
    link,
    read: false,
    createdAt: new Date().toISOString(),
  }
  writeNotifications(userId, [item, ...existing])
  return item
}

export function markNotificationRead(userId, notificationId) {
  const updated = readNotifications(userId).map((item) =>
    item.id === notificationId ? { ...item, read: true } : item)
  writeNotifications(userId, updated)
}

export function markAllNotificationsRead(userId) {
  const updated = readNotifications(userId).map((item) => ({ ...item, read: true }))
  writeNotifications(userId, updated)
}

export function clearNotifications(userId) {
  writeNotifications(userId, [])
}

export function subscribeNotifications(callback) {
  window.addEventListener(EVENT_NAME, callback)
  window.addEventListener('storage', callback)
  return () => {
    window.removeEventListener(EVENT_NAME, callback)
    window.removeEventListener('storage', callback)
  }
}

export function readOrderSnapshot(userId) {
  try {
    const raw = window.localStorage.getItem(getSnapshotKey(userId))
    const parsed = raw ? JSON.parse(raw) : null
    return parsed && typeof parsed === 'object' ? parsed : null
  } catch {
    return null
  }
}

export function writeOrderSnapshot(userId, snapshot) {
  try {
    window.localStorage.setItem(getSnapshotKey(userId), JSON.stringify(snapshot))
  } catch {
    // Ignore storage errors
  }
}
