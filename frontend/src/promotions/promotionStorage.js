function storageKey(userId) {
  return `phonestore.savedPromotions.${userId}`
}

export function readSavedPromotionCodes(userId) {
  if (!userId) return []

  const key = storageKey(userId)
  const saved = localStorage.getItem(key)
  if (!saved) return []

  try {
    const codes = JSON.parse(saved)
    if (!Array.isArray(codes)) {
      localStorage.removeItem(key)
      return []
    }
    return [...new Set(codes.filter((code) => typeof code === 'string'))]
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error
    localStorage.removeItem(key)
    return []
  }
}

export function writeSavedPromotionCodes(userId, codes) {
  if (!userId) return
  localStorage.setItem(storageKey(userId), JSON.stringify([...new Set(codes)]))
}
