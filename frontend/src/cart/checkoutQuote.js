export function buildCheckoutQuote(items, products) {
  const productsById = new Map(products.map((product) => [product.id, product]))
  const lines = items.map((item) => {
    const product = productsById.get(item.productId)
    const variant = product?.variants.find((candidate) => candidate.id === item.variantId)

    if (!product || !variant) {
      return {
        ...item,
        available: false,
        variantFound: false,
        currentStock: 0,
      }
    }

    return {
      ...item,
      productName: product.name,
      brandName: product.brand.name,
      color: variant.color,
      storage: variant.storage,
      price: Number(variant.price),
      imageUrl: variant.imageUrl || product.imageUrl,
      currentStock: variant.stock,
      available: variant.stock >= item.quantity,
      variantFound: true,
    }
  })

  return {
    lines,
    subtotal: lines.reduce((total, item) => total + item.price * item.quantity, 0),
    available: lines.every((item) => item.available),
    pricesChanged: lines.some((item, index) => (
      !item.variantFound || Number(item.price) !== Number(items[index].price)
    )),
  }
}

export function quoteAmountsChanged(previousQuote, nextQuote) {
  if (!previousQuote || !nextQuote) return true

  return previousQuote.lines.some((item, index) => (
    Number(item.price) !== Number(nextQuote.lines[index]?.price)
  )) || Number(previousQuote.totalAmount) !== Number(nextQuote.totalAmount)
    || Number(previousQuote.discountAmount) !== Number(nextQuote.discountAmount)
    || previousQuote.couponCode !== nextQuote.couponCode
}

export function normalizeOrderAmount(amount) {
  return Number(Number(amount).toFixed(2))
}
