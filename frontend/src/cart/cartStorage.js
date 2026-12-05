const legacyStorageKey = 'phonestore.cart'
const guestStorageKey = 'phonestore.cart.guest'

function storageKey(userId) {
  return userId == null ? guestStorageKey : `phonestore.cart.user.${userId}`
}

function parseCart(savedCart, key) {
  try {
    const items = JSON.parse(savedCart)
    if (!Array.isArray(items) || items.some((item) =>
      !item || typeof item !== 'object'
      || !Number.isInteger(item.variantId)
      || !Number.isInteger(item.quantity)
      || item.quantity < 1
      || item.quantity > 99)) {
      localStorage.removeItem(key)
      return []
    }
    return items
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error
    localStorage.removeItem(key)
    return []
  }
}

export function readCart(userId) {
  const key = storageKey(userId)
  const savedCart = localStorage.getItem(key)
  if (savedCart !== null) {
    const items = parseCart(savedCart, key)
    localStorage.removeItem(legacyStorageKey)
    return items
  }

  const legacyCart = localStorage.getItem(legacyStorageKey)
  if (legacyCart === null) return []

  const items = parseCart(legacyCart, legacyStorageKey)
  localStorage.setItem(key, JSON.stringify(items))
  localStorage.removeItem(legacyStorageKey)
  return items
}

export function writeCart(userId, items) {
  localStorage.setItem(storageKey(userId), JSON.stringify(items))
}

function mergeCarts(accountItems, guestItems) {
  const merged = [...accountItems]

  guestItems.forEach((guestItem) => {
    const existingIndex = merged.findIndex((item) => item.variantId === guestItem.variantId)
    if (existingIndex < 0) {
      merged.push(guestItem)
      return
    }

    const existingItem = merged[existingIndex]
    merged[existingIndex] = {
      ...existingItem,
      quantity: Math.min(99, existingItem.quantity + guestItem.quantity),
    }
  })

  return merged
}

export function mergeGuestCartIntoAccount(userId) {
  if (userId == null) return

  const accountItems = readCart(userId)
  const guestItems = readCart(null)
  if (guestItems.length === 0) return

  writeCart(userId, mergeCarts(accountItems, guestItems))
  localStorage.removeItem(guestStorageKey)
}
