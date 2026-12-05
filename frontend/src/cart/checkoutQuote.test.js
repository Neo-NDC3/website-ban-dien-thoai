// Runtime validation coverage for current checkout prices and stock.
import { describe, expect, it } from 'vitest'
import { buildCheckoutQuote, normalizeOrderAmount, quoteAmountsChanged } from './checkoutQuote'

const cartItems = [{
  variantId: 7,
  productId: 3,
  productName: 'Old name',
  brandName: 'Old brand',
  color: 'Black',
  storage: '128GB',
  price: 100,
  imageUrl: 'old.jpg',
  quantity: 2,
}]

const products = [{
  id: 3,
  name: 'Current phone',
  imageUrl: 'phone.jpg',
  brand: { name: 'Current brand' },
  variants: [{
    id: 7,
    color: 'Blue',
    storage: '256GB',
    price: 125,
    imageUrl: 'variant.jpg',
    stock: 3,
  }],
}]

describe('checkout quote', () => {
  it('uses the latest catalog details and calculates subtotal from current prices', () => {
    const quote = buildCheckoutQuote(cartItems, products)

    expect(quote.available).toBe(true)
    expect(quote.pricesChanged).toBe(true)
    expect(quote.subtotal).toBe(250)
    expect(quote.lines[0]).toMatchObject({
      productName: 'Current phone',
      brandName: 'Current brand',
      color: 'Blue',
      storage: '256GB',
      imageUrl: 'variant.jpg',
      price: 125,
      currentStock: 3,
    })
  })

  it('marks a missing variant or insufficient stock as unavailable', () => {
    const missingVariant = buildCheckoutQuote(cartItems, [{ ...products[0], variants: [] }])
    const insufficientStock = buildCheckoutQuote(cartItems, [{
      ...products[0],
      variants: [{ ...products[0].variants[0], stock: 1 }],
    }])

    expect(missingVariant.available).toBe(false)
    expect(missingVariant.lines[0].variantFound).toBe(false)
    expect(insufficientStock.available).toBe(false)
  })

  it('requires review when the displayed total or any line price changes', () => {
    const original = {
      lines: [{ price: 100 }],
      totalAmount: 200,
    }
    const changedLine = {
      lines: [{ price: 101 }],
      totalAmount: 200,
    }
    const changedTotal = {
      lines: [{ price: 100 }],
      totalAmount: 201,
    }

    expect(quoteAmountsChanged(original, changedLine)).toBe(true)
    expect(quoteAmountsChanged(original, changedTotal)).toBe(true)
    expect(normalizeOrderAmount(10.129)).toBe(10.13)
  })
})
