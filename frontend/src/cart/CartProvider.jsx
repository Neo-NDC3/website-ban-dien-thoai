import { useEffect, useState } from 'react'
import { useAuth } from '../auth/useAuth'
import { CartContext } from './CartContext'
import { readCart, writeCart } from './cartStorage'

export function CartProvider({ children }) {
  const { user } = useAuth()
  const userId = user?.id ?? null
  return <CartStateProvider key={userId ?? 'guest'} userId={userId}>{children}</CartStateProvider>
}

function CartStateProvider({ children, userId }) {
  const [items, setItems] = useState(() => readCart(userId))

  useEffect(() => {
    writeCart(userId, items)
  }, [items, userId])

  function addItem(product, variant, quantity = 1) {
    if (!variant || !Number.isInteger(variant.id)) {
      throw new Error('Select a valid product variant before adding it to the cart')
    }
    if (!Number.isInteger(quantity) || quantity < 1 || quantity > 99) {
      throw new RangeError('Added item quantity must be between 1 and 99')
    }

    setItems((current) => {
      const existing = current.find((item) => item.variantId === variant.id)
      if (existing) {
        if (existing.quantity + quantity > 99) {
          throw new RangeError('Cart quantity cannot exceed 99 for one product variant')
        }
        return current.map((item) => item.variantId === variant.id
          ? { ...item, quantity: item.quantity + quantity }
          : item)
      }

      return [...current, {
        variantId: variant.id,
        productId: product.id,
        productName: product.name,
        brandName: product.brand.name,
        color: variant.color,
        storage: variant.storage,
        price: variant.price,
        imageUrl: variant.imageUrl || product.imageUrl,
        quantity,
      }]
    })
  }

  function updateQuantity(variantId, quantity) {
    if (!Number.isInteger(quantity) || quantity < 1 || quantity > 99) {
      throw new RangeError('Cart quantity must be between 1 and 99')
    }
    setItems((current) => current.map((item) => item.variantId === variantId
      ? { ...item, quantity }
      : item))
  }

  function updateItemDetails(variantId, details) {
    setItems((current) => current.map((item) => item.variantId === variantId
      ? { ...item, ...details }
      : item))
  }

  function removeItem(variantId) {
    setItems((current) => current.filter((item) => item.variantId !== variantId))
  }

  function clearCart() {
    setItems([])
  }

  const itemCount = items.reduce((count, item) => count + item.quantity, 0)
  const subtotal = items.reduce((total, item) => total + item.price * item.quantity, 0)

  return (
    <CartContext.Provider value={{ items, itemCount, subtotal, addItem, updateQuantity, updateItemDetails, removeItem, clearCart }}>
      {children}
    </CartContext.Provider>
  )
}
