const orderStatuses = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'COMPLETED', 'CANCELLED']
const revenueStatuses = new Set(['DELIVERED', 'COMPLETED'])

export function buildDashboardStats({ orders, users, products }) {
  const statusCounts = Object.fromEntries(orderStatuses.map((status) => [status, 0]))
  const statusAmounts = Object.fromEntries(orderStatuses.map((status) => [status, 0]))
  const customersById = new Map(
    users.filter((user) => user.role === 'CUSTOMER').map((user) => [String(user.id), user]),
  )
  const customerTotals = new Map()
  const productTotals = new Map()
  const productImages = new Map(products.map((product) => [
    product.name.toLocaleLowerCase(),
    product.variants.find((variant) => variant.imageUrl)?.imageUrl || product.imageUrl || '',
  ]))

  for (const order of orders) {
    if (statusCounts[order.status] !== undefined) {
      statusCounts[order.status] += 1
      statusAmounts[order.status] += Number(order.totalAmount || 0)
    }
    if (!revenueStatuses.has(order.status)) continue

    if (order.customerId != null) {
      const customerKey = String(order.customerId)
      const customer = customersById.get(customerKey)
      const totals = customerTotals.get(customerKey) || {
        id: order.customerId,
        name: customer?.fullName || order.recipientName,
        orderCount: 0,
        totalSpend: 0,
      }
      totals.orderCount += 1
      totals.totalSpend += Number(order.totalAmount)
      customerTotals.set(customerKey, totals)
    }

    for (const item of order.items) {
      const productKey = item.productName.toLocaleLowerCase()
      const totals = productTotals.get(productKey) || {
        productName: item.productName,
        quantity: 0,
        revenue: 0,
        imageUrl: item.imageUrl || productImages.get(productKey) || '',
      }
      totals.quantity += item.quantity
      totals.revenue += Number(item.lineTotal)
      productTotals.set(productKey, totals)
    }
  }

  const sortedCustomers = [...customerTotals.values()]
    .sort((left, right) => right.totalSpend - left.totalSpend || right.orderCount - left.orderCount)
  const sortedProducts = [...productTotals.values()]
    .sort((left, right) => right.quantity - left.quantity || right.revenue - left.revenue)

  const totalStock = products.reduce(
    (sum, product) => sum + (product.variants || []).reduce(
      (variantSum, variant) => variantSum + Number(variant.stock || 0),
      0,
    ),
    0,
  )
  const successOrderCount = (statusCounts.DELIVERED || 0) + (statusCounts.COMPLETED || 0)
  const inProgressOrderCount = (statusCounts.PENDING || 0) + (statusCounts.CONFIRMED || 0) + (statusCounts.SHIPPED || 0)
  const cancelledOrderCount = statusCounts.CANCELLED || 0

  return {
    totalOrders: orders.length,
    customerCount: users.filter((user) => user.role === 'CUSTOMER').length,
    activeProductCount: products.filter((product) => product.active).length,
    totalStock,
    successOrderCount,
    inProgressOrderCount,
    cancelledOrderCount,
    statusCounts,
    statusAmounts,
    customerSpendings: sortedCustomers,
    productSales: sortedProducts,
    topCustomers: sortedCustomers.slice(0, 10),
    topProducts: sortedProducts.slice(0, 5),
  }
}
