const EVENT_NAME = 'phonestore:notifications-updated'
const OPEN_SUPPORT_EVENT = 'phonestore:open-support-chat'

export function notifyNotificationsChanged() {
  window.dispatchEvent(new CustomEvent(EVENT_NAME))
}

export function subscribeNotifications(callback) {
  window.addEventListener(EVENT_NAME, callback)
  return () => {
    window.removeEventListener(EVENT_NAME, callback)
  }
}

export function openSupportChat(customerId = null) {
  window.dispatchEvent(new CustomEvent(OPEN_SUPPORT_EVENT, { detail: { customerId } }))
}

export function subscribeOpenSupportChat(callback) {
  window.addEventListener(OPEN_SUPPORT_EVENT, callback)
  return () => {
    window.removeEventListener(OPEN_SUPPORT_EVENT, callback)
  }
}
