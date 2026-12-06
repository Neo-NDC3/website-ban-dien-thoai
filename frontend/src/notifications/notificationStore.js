const EVENT_NAME = 'phonestore:notifications-updated'

export function notifyNotificationsChanged() {
  window.dispatchEvent(new CustomEvent(EVENT_NAME))
}

export function subscribeNotifications(callback) {
  window.addEventListener(EVENT_NAME, callback)
  return () => {
    window.removeEventListener(EVENT_NAME, callback)
  }
}
