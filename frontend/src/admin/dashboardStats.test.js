import { describe, expect, it } from 'vitest'
import { buildDashboardStats } from './dashboardStats'

describe('admin dashboard statistics', () => {
  it('counts orders by status and ranks only completed sales', () => {
    const stats = buildDashboardStats({
      orders: [
        {
          status: 'DELIVERED',
          customerId: 7,
          recipientName: 'Customer',
          totalAmount: 300,
          items: [{ productName: 'Phone A', quantity: 2, lineTotal: 200, imageUrl: 'phone.jpg' }],
        },
        {
          status: 'COMPLETED',
          customerId: 7,
          recipientName: 'Customer',
          totalAmount: 100,
          items: [{ productName: 'Phone A', quantity: 1, lineTotal: 100, imageUrl: '' }],
        },
        {
          status: 'CANCELLED',
          customerId: 7,
          recipientName: 'Customer',
          totalAmount: 900,
          items: [{ productName: 'Phone B', quantity: 5, lineTotal: 900, imageUrl: '' }],
        },
      ],
      users: [{ id: 7, fullName: 'Customer', role: 'CUSTOMER' }],
      products: [{ name: 'Phone A', active: true, imageUrl: '', variants: [] }],
    })

    expect(stats.totalOrders).toBe(3)
    expect(stats.statusCounts).toMatchObject({ DELIVERED: 1, COMPLETED: 1, CANCELLED: 1 })
    expect(stats.topCustomers).toEqual([{
      id: 7,
      name: 'Customer',
      orderCount: 2,
      totalSpend: 400,
    }])
    expect(stats.topProducts).toEqual([{
      productName: 'Phone A',
      quantity: 3,
      revenue: 300,
      imageUrl: 'phone.jpg',
    }])
  })

  it('returns empty rankings and zero counts when there is no data', () => {
    expect(buildDashboardStats({ orders: [], users: [], products: [] })).toMatchObject({
      totalOrders: 0,
      customerCount: 0,
      activeProductCount: 0,
      topCustomers: [],
      topProducts: [],
    })
  })
})
