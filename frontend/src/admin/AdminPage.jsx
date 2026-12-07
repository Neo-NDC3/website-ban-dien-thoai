import { useEffect, useMemo, useRef, useState } from 'react'
import { NavLink, useSearchParams } from 'react-router-dom'
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import apiClient from '../api/client'
import { useAuth } from '../auth/useAuth'
import { buildDashboardStats } from './dashboardStats'
import { formatPrice } from '../utils/formatPrice'

const CURRENT_YEAR = new Date().getFullYear()
const ADMIN_YEAR_OPTIONS = Array.from(
  { length: Math.max(8, CURRENT_YEAR - 2019) },
  (_, index) => (CURRENT_YEAR + 1) - index,
)
const monthLabels = ['Thg 1', 'Thg 2', 'Thg 3', 'Thg 4', 'Thg 5', 'Thg 6', 'Thg 7', 'Thg 8', 'Thg 9', 'Thg 10', 'Thg 11', 'Thg 12']
const statusLabels = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  SHIPPED: 'Đang giao',
  DELIVERED: 'Đã giao',
  COMPLETED: 'Hoàn tất tại quầy',
  CANCELLED: 'Đã hủy',
}
const paymentMethodLabels = { COD: 'COD', CASH: 'Tiền mặt', BANK_TRANSFER: 'Chuyển khoản' }
const statusOptions = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  COMPLETED: [],
  CANCELLED: [],
}
const roleLabels = { CUSTOMER: 'Khách hàng', EMPLOYEE: 'Nhân viên', ADMIN: 'Quản trị viên' }
const adminTabs = ['overview', 'catalog', 'orders', 'promotions', 'users']
const currentYear = new Date().getFullYear()
const maxProductImageSizeBytes = 5 * 1024 * 1024
const blankProduct = { name: '', slug: '', model: '', description: '', imageUrl: '', productType: 'PHONE', brandId: '', categoryId: '' }
const blankVariant = { sku: '', color: '', storage: '', price: '', imageUrl: '', stock: 0 }
const blankPromotion = {
  name: '',
  code: '',
  description: '',
  discountType: 'PERCENTAGE',
  discountValue: '',
  minimumOrderAmount: '0',
  startDate: '',
  endDate: '',
  maxUses: '',
}

async function fetchAdminData(year, signal) {
  const [brands, categories, products, orders, revenue, users, promotions, paymentSettings] = await Promise.all([
    apiClient.get('/admin/brands', { signal }),
    apiClient.get('/admin/categories', { signal }),
    apiClient.get('/admin/products', { signal }),
    apiClient.get('/admin/orders', { signal }),
    apiClient.get('/admin/stats/revenue', { params: { year }, signal }),
    apiClient.get('/admin/users', { signal }),
    apiClient.get('/admin/promotions', { signal }),
    apiClient.get('/payment-settings', { signal }).catch(() => ({
      data: { bankName: 'MB Bank', accountNumber: '0987654321', accountHolder: 'PHONESTORE', qrImageUrl: '' },
    })),
  ])
  return {
    brands: brands.data,
    categories: categories.data,
    products: products.data,
    orders: orders.data,
    revenue: revenue.data,
    users: users.data,
    promotions: promotions.data,
    paymentSettings: paymentSettings.data,
  }
}

function requestError(error, fallback) {
  if (error.response?.status === 401) {
    return 'Phiên đăng nhập không còn hợp lệ. Hãy đăng nhập lại rồi thử lưu.'
  }
  const detail = error.response?.data?.detail
  if (typeof detail === 'string' && detail.trim()) return detail
  const message = error.response?.data?.message
  if (typeof message === 'string' && message.trim()) return message
  if (error.response) return `${fallback} (HTTP ${error.response.status}).`
  if (error.message) return `${fallback} (${error.message}).`
  return fallback
}

function formatPromotionDate(value) {
  return new Date(`${value}T00:00:00`).toLocaleDateString('vi-VN')
}

function toSlug(value) {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
    .trim()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
}

export default function AdminPage() {
  const { user } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()
  const requestedTab = searchParams.get('tab')
  const [tab, setTab] = useState(() => adminTabs.includes(requestedTab) ? requestedTab : 'overview')
  const [year, setYear] = useState(currentYear)
  const [yearInput, setYearInput] = useState(String(currentYear))
  const [brands, setBrands] = useState([])
  const [categories, setCategories] = useState([])
  const [products, setProducts] = useState([])
  const [orders, setOrders] = useState([])
  const [users, setUsers] = useState([])
  const [promotions, setPromotions] = useState([])
  const [paymentSettings, setPaymentSettings] = useState({
    bankName: 'MB Bank',
    accountNumber: '0987654321',
    accountHolder: 'PHONESTORE',
    qrImageUrl: '',
  })
  const [revenue, setRevenue] = useState(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [working, setWorking] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [newBrand, setNewBrand] = useState({ name: '', slug: '', slugEdited: false })
  const [newCategory, setNewCategory] = useState({ name: '', slug: '', description: '', slugEdited: false })
  const [newProduct, setNewProduct] = useState({ ...blankProduct, slugEdited: false })
  const [newProductImage, setNewProductImage] = useState(null)
  const newProductImageInputRef = useRef(null)
  const [productImageFiles, setProductImageFiles] = useState({})
  const productImageInputRefs = useRef({})
  const [variantDrafts, setVariantDrafts] = useState({})
  const [newEmployee, setNewEmployee] = useState({ fullName: '', email: '', password: '' })
  const [promotionDraft, setPromotionDraft] = useState(blankPromotion)
  const [editingPromotionId, setEditingPromotionId] = useState(null)
  const [editPromotionDraft, setEditPromotionDraft] = useState(blankPromotion)
  const [productQuery, setProductQuery] = useState('')
  const [productStatusFilter, setProductStatusFilter] = useState('ALL')
  const [orderQuery, setOrderQuery] = useState('')
  const [orderStatusFilter, setOrderStatusFilter] = useState('ALL')
  const [orderChannelFilter, setOrderChannelFilter] = useState('ALL')
  const [orderProductTypeFilter, setOrderProductTypeFilter] = useState('ALL')
  const [orderBrandFilter, setOrderBrandFilter] = useState('ALL')
  const [customerSpendingQuery, setCustomerSpendingQuery] = useState('')
  const [customerSpendingPage, setCustomerSpendingPage] = useState(0)
  const [productSalesQuery, setProductSalesQuery] = useState('')
  const [productSalesPage, setProductSalesPage] = useState(0)
  const [userQuery, setUserQuery] = useState('')
  const [userRoleFilter, setUserRoleFilter] = useState('ALL')
  const [taxonomyTab, setTaxonomyTab] = useState('brands')
  const [editingProductId, setEditingProductId] = useState(null)
  const [selectedUserId, setSelectedUserId] = useState(null)
  const [promotionQuery, setPromotionQuery] = useState('')
  const [promotionStatusFilter, setPromotionStatusFilter] = useState('ALL')

  const newProductPreviewUrl = useMemo(
    () => (newProductImage ? URL.createObjectURL(newProductImage) : ''),
    [newProductImage],
  )

  useEffect(() => {
    if (!newProductPreviewUrl) return undefined
    return () => URL.revokeObjectURL(newProductPreviewUrl)
  }, [newProductPreviewUrl])

  const productPreviewUrls = useMemo(() => {
    const urls = {}
    Object.entries(productImageFiles).forEach(([productId, file]) => {
      if (file) urls[productId] = URL.createObjectURL(file)
    })
    return urls
  }, [productImageFiles])

  useEffect(() => () => {
    Object.values(productPreviewUrls).forEach((url) => URL.revokeObjectURL(url))
  }, [productPreviewUrls])

  useEffect(() => {
    if (editingProductId == null && selectedUserId == null && editingPromotionId == null) return undefined
    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        setEditingProductId(null)
        setSelectedUserId(null)
        setEditingPromotionId(null)
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [editingProductId, selectedUserId, editingPromotionId])

  function selectTab(nextTab) {
    setTab(nextTab)
    setError('')
    setNotice('')
    const nextParams = new URLSearchParams(searchParams)
    if (nextTab === 'overview') {
      nextParams.delete('tab')
    } else {
      nextParams.set('tab', nextTab)
    }
    setSearchParams(nextParams, { replace: true })
  }

  useEffect(() => {
    let active = true
    const controller = new AbortController()
    fetchAdminData(year, controller.signal)
      .then((data) => {
        if (active) {
          setBrands(data.brands)
          setCategories(data.categories)
          setProducts(data.products)
          setOrders(data.orders)
          setRevenue(data.revenue)
          setUsers(data.users)
          setPromotions(data.promotions)
          if (data.paymentSettings) {
            setPaymentSettings({
              bankName: data.paymentSettings.bankName || 'MB Bank',
              accountNumber: data.paymentSettings.accountNumber || '0987654321',
              accountHolder: data.paymentSettings.accountHolder || 'PHONESTORE',
              qrImageUrl: data.paymentSettings.qrImageUrl || '',
            })
          }
          setLoadError('')
        }
      })
      .catch((loadErr) => {
        if (active && !controller.signal.aborted) {
          setLoadError(requestError(loadErr, 'Không thể tải dữ liệu quản trị. Hãy kiểm tra quyền ADMIN và backend.'))
        }
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [year])

  async function reload() {
    const data = await fetchAdminData(year)
    setBrands(data.brands)
    setCategories(data.categories)
    setProducts(data.products)
    setOrders(data.orders)
    setRevenue(data.revenue)
    setUsers(data.users)
    setPromotions(data.promotions)
    if (data.paymentSettings) {
      setPaymentSettings({
        bankName: data.paymentSettings.bankName || 'MB Bank',
        accountNumber: data.paymentSettings.accountNumber || '0987654321',
        accountHolder: data.paymentSettings.accountHolder || 'PHONESTORE',
        qrImageUrl: data.paymentSettings.qrImageUrl || '',
      })
    }
  }

  async function mutate(action, message) {
    setWorking(true)
    setError('')
    setNotice('')
    try {
      await action()
      await reload()
      setNotice(message)
      return true
    } catch (actionError) {
      setError(requestError(actionError, 'Không thể lưu thay đổi. Vui lòng kiểm tra dữ liệu và thử lại.'))
      return false
    } finally {
      setWorking(false)
    }
  }

  if (!user) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">KHU VỰC QUẢN TRỊ</p>
        <h1>Đăng nhập để tiếp tục</h1>
        <NavLink className="primary-button cart-continue" to="/login">Đăng nhập</NavLink>
      </section>
    )
  }

  if (user.role !== 'ADMIN') {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">KHU VỰC QUẢN TRỊ</p>
        <h1>Bạn không có quyền truy cập</h1>
        <p>Chỉ tài khoản ADMIN mới sử dụng được trang này.</p>
        <NavLink className="text-link" to="/">Quay về cửa hàng</NavLink>
      </section>
    )
  }

  function updateBrand(id, field, value) {
    setBrands((current) => current.map((brand) => brand.id === id ? { ...brand, [field]: value } : brand))
  }

  function updateCategory(id, field, value) {
    setCategories((current) => current.map((category) => category.id === id ? { ...category, [field]: value } : category))
  }

  function updateProduct(id, field, value) {
    setProducts((current) => current.map((product) => product.id === id ? { ...product, [field]: value } : product))
  }

  function updateVariant(productId, variantId, field, value) {
    setProducts((current) => current.map((product) => product.id === productId
      ? {
          ...product,
          variants: product.variants.map((variant) => variant.id === variantId
            ? { ...variant, [field]: value }
            : variant),
        }
      : product))
  }

  async function submitBrand(event) {
    event.preventDefault()
    await mutate(async () => {
      await apiClient.post('/admin/brands', { name: newBrand.name, slug: newBrand.slug })
      setNewBrand({ name: '', slug: '', slugEdited: false })
    }, 'Đã thêm thương hiệu.')
  }

  async function submitCategory(event) {
    event.preventDefault()
    await mutate(async () => {
      await apiClient.post('/admin/categories', { name: newCategory.name, slug: newCategory.slug, description: newCategory.description })
      setNewCategory({ name: '', slug: '', description: '', slugEdited: false })
    }, 'Đã thêm danh mục.')
  }

  async function submitProduct(event) {
    event.preventDefault()
    if (newProductImage && newProductImage.size > maxProductImageSizeBytes) {
      setError('Ảnh phải có dung lượng tối đa 5 MB. Hãy chọn ảnh khác.')
      return
    }
    await mutate(async () => {
      const { slugEdited: _slugEdited, ...productPayload } = newProduct
      const product = {
        ...productPayload,
        brandId: Number(newProduct.brandId),
        categoryId: Number(newProduct.categoryId),
      }
      const formData = new FormData()
      formData.append('product', new Blob([JSON.stringify(product)], { type: 'application/json' }))
      if (newProductImage) formData.append('image', newProductImage)
      await apiClient.post('/admin/products', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      setNewProduct({ ...blankProduct, slugEdited: false })
      setNewProductImage(null)
      if (newProductImageInputRef.current) newProductImageInputRef.current.value = ''
    }, 'Đã thêm sản phẩm.')
  }

  async function submitEmployee(event) {
    event.preventDefault()
    await mutate(async () => {
      await apiClient.post('/admin/employees', newEmployee)
      setNewEmployee({ fullName: '', email: '', password: '' })
    }, 'Đã tạo tài khoản nhân viên.')
  }

  async function submitPromotion(event) {
    event.preventDefault()
    const request = {
      ...promotionDraft,
      discountValue: Number(promotionDraft.discountValue),
      minimumOrderAmount: Number(promotionDraft.minimumOrderAmount),
      maxUses: promotionDraft.maxUses === '' ? null : Number(promotionDraft.maxUses),
    }
    await mutate(async () => {
      await apiClient.post('/admin/promotions', request)
      setPromotionDraft(blankPromotion)
    }, 'Đã tạo mã giảm giá.')
  }

  async function saveEditedPromotion(event) {
    event.preventDefault()
    if (!editingPromotionId) return
    const request = {
      ...editPromotionDraft,
      discountValue: Number(editPromotionDraft.discountValue),
      minimumOrderAmount: Number(editPromotionDraft.minimumOrderAmount),
      maxUses: editPromotionDraft.maxUses === '' ? null : Number(editPromotionDraft.maxUses),
    }
    await mutate(async () => {
      await apiClient.put(`/admin/promotions/${editingPromotionId}`, request)
      setEditingPromotionId(null)
      setEditPromotionDraft(blankPromotion)
    }, 'Đã cập nhật mã giảm giá.')
  }

  function editPromotion(promotion) {
    setError('')
    setNotice('')
    setEditingPromotionId(promotion.id)
    setEditPromotionDraft({
      name: promotion.name,
      code: promotion.code,
      description: promotion.description || '',
      discountType: promotion.discountType,
      discountValue: String(promotion.discountValue),
      minimumOrderAmount: String(promotion.minimumOrderAmount),
      startDate: promotion.startDate,
      endDate: promotion.endDate,
      maxUses: promotion.maxUses == null ? '' : String(promotion.maxUses),
    })
  }

  async function deletePromotion(promotion) {
    if (!window.confirm(`Bạn có chắc muốn xóa mã ${promotion.code}? Mã đã được dùng trong đơn hàng sẽ không thể xóa.`)) return

    await mutate(async () => {
      await apiClient.delete(`/admin/promotions/${promotion.id}`)
      if (editingPromotionId === promotion.id) {
        setEditingPromotionId(null)
        setPromotionDraft(blankPromotion)
      }
    }, 'Đã xóa mã giảm giá.')
  }

  async function saveProduct(product) {
    const imageFile = productImageFiles[product.id]
    if (imageFile && imageFile.size > maxProductImageSizeBytes) {
      setError('Ảnh phải có dung lượng tối đa 5 MB. Hãy chọn ảnh khác.')
      return
    }
    const request = {
      name: product.name,
      slug: product.slug,
      model: product.model,
      description: product.description,
      imageUrl: product.imageUrl,
      productType: product.productType,
      brandId: Number(product.brandId),
      categoryId: Number(product.categoryId),
    }
    const saved = await mutate(async () => {
      if (imageFile) {
        const formData = new FormData()
        formData.append('product', new Blob([JSON.stringify(request)], { type: 'application/json' }))
        formData.append('image', imageFile)
        await apiClient.put(`/admin/products/${product.id}`, formData, {
          headers: { 'Content-Type': 'multipart/form-data' },
        })
      } else {
        await apiClient.put(`/admin/products/${product.id}`, request)
      }
    }, 'Đã cập nhật sản phẩm.')
    if (saved && imageFile) {
      setProductImageFiles((current) => {
        const next = { ...current }
        delete next[product.id]
        return next
      })
      if (productImageInputRefs.current[product.id]) {
        productImageInputRefs.current[product.id].value = ''
      }
    }
  }

  async function submitVariant(event, productId) {
    event.preventDefault()
    const draft = variantDrafts[productId] || blankVariant
    await mutate(async () => {
      await apiClient.post(`/admin/products/${productId}/variants`, { ...draft, price: Number(draft.price), stock: Number(draft.stock) })
      setVariantDrafts((current) => ({ ...current, [productId]: blankVariant }))
    }, 'Đã thêm phiên bản.')
  }

  async function saveVariant(variant) {
    await mutate(() => apiClient.put(`/admin/variants/${variant.id}`, {
      sku: variant.sku,
      color: variant.color,
      storage: variant.storage,
      price: Number(variant.price),
      imageUrl: variant.imageUrl,
      stock: Number(variant.stock),
    }), 'Đã cập nhật phiên bản.')
  }

  async function uploadVariantImage(event, onUploaded) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    const formData = new FormData()
    formData.append('image', file)
    setWorking(true)
    setActionError('')
    setNotice('')
    try {
      const { data } = await apiClient.post('/admin/uploads/images', formData)
      if (data?.imageUrl) {
        onUploaded(data.imageUrl)
        setNotice('Đã tải ảnh phiên bản. Bấm Lưu / Thêm phiên bản để lưu lại.')
      }
    } catch (requestError) {
      setActionError(requestError?.response?.data?.detail || requestError?.response?.data?.message || 'Không thể tải ảnh phiên bản lên.')
    } finally {
      setWorking(false)
    }
  }

  async function updateOrderStatus(orderId, status) {
    await mutate(() => apiClient.patch(`/admin/orders/${orderId}/status`, { status }), 'Đã cập nhật trạng thái đơn hàng.')
  }

  async function savePaymentSettings(event) {
    event.preventDefault()
    await mutate(
      () => apiClient.put('/admin/payment-settings', {
        bankName: paymentSettings.bankName,
        accountNumber: paymentSettings.accountNumber,
        accountHolder: paymentSettings.accountHolder,
        qrImageUrl: paymentSettings.qrImageUrl || '',
      }),
      'Đã lưu cài đặt chuyển khoản ngân hàng.',
    )
  }

  const revenueChart = revenue?.months.map((month) => ({
    ...month,
    label: monthLabels[month.month - 1],
  })) || []
  const dashboardStats = buildDashboardStats({ orders, users, products })
  const customerSpendingSearch = customerSpendingQuery.trim().toLocaleLowerCase()
  const filteredCustomerSpendings = customerSpendingSearch
    ? dashboardStats.customerSpendings.filter((customer) =>
      [customer.name, customer.email].some((field) => String(field || '').toLocaleLowerCase().includes(customerSpendingSearch)))
    : dashboardStats.customerSpendings
  const CUSTOMER_SPENDING_PER_PAGE = 5
  const totalCustomerSpendingPages = Math.max(1, Math.ceil(filteredCustomerSpendings.length / CUSTOMER_SPENDING_PER_PAGE))
  const safeCustomerSpendingPage = Math.min(customerSpendingPage, totalCustomerSpendingPages - 1)
  const visibleCustomerSpendings = filteredCustomerSpendings.slice(
    safeCustomerSpendingPage * CUSTOMER_SPENDING_PER_PAGE,
    (safeCustomerSpendingPage + 1) * CUSTOMER_SPENDING_PER_PAGE,
  )
  const productSalesSearch = productSalesQuery.trim().toLocaleLowerCase()
  const filteredProductSales = productSalesSearch
    ? dashboardStats.productSales.filter((product) =>
      String(product.productName || '').toLocaleLowerCase().includes(productSalesSearch))
    : dashboardStats.productSales
  const PRODUCT_SALES_PER_PAGE = 5
  const totalProductSalesPages = Math.max(1, Math.ceil(filteredProductSales.length / PRODUCT_SALES_PER_PAGE))
  const safeProductSalesPage = Math.min(productSalesPage, totalProductSalesPages - 1)
  const visibleProductSales = filteredProductSales.slice(
    safeProductSalesPage * PRODUCT_SALES_PER_PAGE,
    (safeProductSalesPage + 1) * PRODUCT_SALES_PER_PAGE,
  )
  const dashboardStatuses = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'COMPLETED', 'CANCELLED']

  const normalizedProductQuery = productQuery.trim().toLowerCase()
  const filteredProducts = products.filter((product) => {
    if (productStatusFilter === 'ACTIVE' && !product.active) return false
    if (productStatusFilter === 'INACTIVE' && product.active) return false
    if (!normalizedProductQuery) return true
    const matchesProduct = [product.name, product.model, product.brandName, product.categoryName]
      .some((field) => field?.toLowerCase().includes(normalizedProductQuery))
    const matchesVariant = product.variants.some((variant) => variant.sku?.toLowerCase().includes(normalizedProductQuery))
    return matchesProduct || matchesVariant
  })

  const productMetaByName = new Map(
    products.map((product) => [
      String(product.name || '').toLocaleLowerCase(),
      { productType: product.productType || 'PHONE', brandName: product.brandName || '' },
    ]),
  )

  const normalizedOrderQuery = orderQuery.trim().toLowerCase()
  const filteredOrders = orders.filter((order) => {
    if (orderStatusFilter !== 'ALL' && order.status !== orderStatusFilter) return false
    if (orderChannelFilter !== 'ALL' && order.channel !== orderChannelFilter) return false
    if (orderProductTypeFilter !== 'ALL') {
      const hasType = (order.items || []).some(
        (item) => productMetaByName.get(String(item.productName || '').toLocaleLowerCase())?.productType === orderProductTypeFilter,
      )
      if (!hasType) return false
    }
    if (orderBrandFilter !== 'ALL') {
      const targetBrand = orderBrandFilter.toLocaleLowerCase()
      const hasBrand = (order.items || []).some((item) => {
        const meta = productMetaByName.get(String(item.productName || '').toLocaleLowerCase())
        return (meta?.brandName || '').toLocaleLowerCase() === targetBrand
          || String(item.productName || '').toLocaleLowerCase().includes(targetBrand)
      })
      if (!hasBrand) return false
    }
    if (!normalizedOrderQuery) return true
    const matchesHeader = [order.orderNumber, order.recipientName, order.phone, order.createdByEmployeeName]
      .some((field) => field?.toLowerCase().includes(normalizedOrderQuery))
    if (matchesHeader) return true
    return (order.items || []).some((item) =>
      String(item.productName || '').toLowerCase().includes(normalizedOrderQuery))
  })

  const normalizedUserQuery = userQuery.trim().toLowerCase()
  const filteredUsers = users.filter((account) => {
    if (userRoleFilter !== 'ALL' && account.role !== userRoleFilter) return false
    if (!normalizedUserQuery) return true
    return [account.fullName, account.email, account.phone]
      .some((field) => field?.toLowerCase().includes(normalizedUserQuery))
  })

  const orderSearchSuggestions = orders.slice(0, 8).map((order) => ({
    value: order.recipientName || order.orderNumber,
    label: order.recipientName || order.orderNumber,
    meta: `${order.phone ? `${order.phone} · ` : ''}${order.orderNumber} · ${formatPrice(order.totalAmount)}`,
  }))

  const productSearchSuggestions = products.slice(0, 8).map((product) => ({
    value: product.name,
    label: product.name,
    meta: `${product.brandName || ''}${product.variants[0]?.sku ? ` · ${product.variants[0].sku}` : ''}`,
  }))

  const userSearchSuggestions = users.slice(0, 8).map((account) => ({
    value: account.fullName || account.email,
    label: account.fullName || account.email,
    meta: `${account.email}${account.phone ? ` · ${account.phone}` : ''}`,
  }))

  const normalizedPromotionQuery = promotionQuery.trim().toLowerCase()
  const filteredPromotions = promotions.filter((promotion) => {
    if (promotionStatusFilter === 'ACTIVE' && !promotion.active) return false
    if (promotionStatusFilter === 'INACTIVE' && promotion.active) return false
    if (!normalizedPromotionQuery) return true
    return [promotion.name, promotion.code, promotion.description]
      .some((field) => field?.toLowerCase().includes(normalizedPromotionQuery))
  })

  const promotionSearchSuggestions = promotions.slice(0, 8).map((promotion) => ({
    value: promotion.code,
    label: `${promotion.code} · ${promotion.name}`,
    meta: promotion.discountType === 'PERCENTAGE'
      ? `Giảm ${promotion.discountValue}%`
      : `Giảm ${formatPrice(promotion.discountValue)}`,
  }))

  const editingProduct = editingProductId == null
    ? null
    : products.find((product) => product.id === editingProductId) || null

  const selectedUser = selectedUserId == null
    ? null
    : users.find((account) => account.id === selectedUserId) || null

  return (
    <section className="admin-page">
      <div className="admin-heading">
        <div>
          <p className="eyebrow">PHONESTORE ADMIN</p>
          <h1>Quản trị cửa hàng</h1>
          <p>Xin chào {user.fullName}, quản lý sản phẩm, đơn hàng và doanh thu tại đây.</p>
        </div>
        <label className="admin-year">
          Năm thống kê
          <input
            type="text"
            inputMode="numeric"
            list="admin-year-options"
            aria-label="Chọn hoặc nhập năm thống kê"
            placeholder="Nhập năm..."
            maxLength={4}
            value={yearInput}
            onChange={(event) => {
              const raw = event.target.value.replace(/\D/g, '').slice(0, 4)
              setYearInput(raw)
              const nextYear = Number(raw)
              if (raw.length === 4 && Number.isInteger(nextYear) && nextYear >= 2000 && nextYear <= 2100 && nextYear !== year) {
                setError('')
                setLoading(true)
                setYear(nextYear)
              }
            }}
            onBlur={() => setYearInput(String(year))}
          />
          <datalist id="admin-year-options">
            {Array.from(new Set([...ADMIN_YEAR_OPTIONS, year]))
              .sort((a, b) => b - a)
              .map((optionYear) => (
                <option key={optionYear} value={optionYear} />
              ))}
          </datalist>
        </label>
      </div>
      <nav className="admin-tabs" aria-label="Mục quản trị">
        <button className={tab === 'overview' ? 'active' : ''} type="button" onClick={() => selectTab('overview')}>Tổng quan</button>
        <button className={tab === 'catalog' ? 'active' : ''} type="button" onClick={() => selectTab('catalog')}>Sản phẩm & danh mục</button>
        <button className={tab === 'orders' ? 'active' : ''} type="button" onClick={() => selectTab('orders')}>Đơn hàng</button>
        <button className={tab === 'promotions' ? 'active' : ''} type="button" onClick={() => selectTab('promotions')}>Khuyến mãi</button>
        <button className={tab === 'users' ? 'active' : ''} type="button" onClick={() => selectTab('users')}>Tài khoản</button>
      </nav>
      {(loadError || error) && <p className="admin-alert admin-alert--error" role="alert">{loadError || error}</p>}
      {notice && <p className="admin-alert admin-alert--success" role="status">{notice}</p>}
      {loading && <p className="catalog-message">Đang tải dữ liệu quản trị...</p>}

      {!loading && !loadError && tab === 'overview' && (
        <div className="admin-dashboard">
          <div className="admin-dashboard-kpis">
            <article className="admin-kpi">
              <div>
                <span>Tổng đơn hàng</span>
                <strong>{dashboardStats.totalOrders}</strong>
                <small className="admin-kpi-sub">
                  Thành công: {dashboardStats.successOrderCount} · Đang xử lý: {dashboardStats.inProgressOrderCount} · Đã hủy: {dashboardStats.cancelledOrderCount}
                </small>
              </div>
              <span className="admin-kpi-icon admin-kpi-icon--orders" aria-hidden="true">▤</span>
            </article>
            <article className="admin-kpi">
              <div>
                <span>Doanh thu năm {year}</span>
                <strong>{formatPrice(revenue?.totalRevenue ?? 0)}</strong>
                <small className="admin-kpi-sub">
                  Từ {revenue?.totalOrders ?? dashboardStats.successOrderCount} đơn thành công
                </small>
              </div>
              <span className="admin-kpi-icon admin-kpi-icon--revenue" aria-hidden="true">₫</span>
            </article>
            <article className="admin-kpi">
              <div>
                <span>Sản phẩm đang bán</span>
                <strong>{dashboardStats.activeProductCount}</strong>
                <small className="admin-kpi-sub">Tổng tồn kho: {dashboardStats.totalStock} sp</small>
              </div>
              <span className="admin-kpi-icon admin-kpi-icon--products" aria-hidden="true">▣</span>
            </article>
            <article className="admin-kpi">
              <div>
                <span>Khách hàng</span>
                <strong>{dashboardStats.customerCount}</strong>
                <small className="admin-kpi-sub">
                  Đã từng mua: {dashboardStats.customerSpendings.length} khách
                </small>
              </div>
              <span className="admin-kpi-icon admin-kpi-icon--customers" aria-hidden="true">♙</span>
            </article>
          </div>

          <section className="admin-panel admin-dashboard-status">
            <div className="admin-panel-heading">
              <div><h2>Trạng thái đơn hàng</h2><p>Số đơn hiện có theo từng trạng thái.</p></div>
            </div>
            <div className="admin-status-grid">
              {dashboardStatuses.map((status) => {
                const count = dashboardStats.statusCounts[status] || 0
                const amount = dashboardStats.statusAmounts[status] || 0
                const percent = dashboardStats.totalOrders > 0
                  ? Math.round((count / dashboardStats.totalOrders) * 100)
                  : 0
                return (
                  <article className={`admin-status-card admin-status-card--${status.toLowerCase()}`} key={status}>
                    <div className="admin-status-top">
                      <strong>{count}</strong>
                      <span className="admin-status-percent">{percent}%</span>
                    </div>
                    <span className="admin-status-label">{statusLabels[status]}</span>
                    <small className="admin-status-amount">{formatPrice(amount)}</small>
                    <div className="admin-status-bar" aria-hidden="true">
                      <div style={{ width: `${percent}%` }} />
                    </div>
                  </article>
                )
              })}
            </div>
          </section>

          <div className="admin-dashboard-rankings">
            <section className="admin-panel">
              <div className="admin-panel-heading admin-spending-heading">
                <div>
                  <h2>Bảng khách hàng chi tiêu</h2>
                  <p>Tổng hợp tất cả khách hàng đã mua (chỉ tính đơn đã giao hoặc hoàn tất tại quầy).</p>
                </div>
                {dashboardStats.customerSpendings.length > 0 && (
                  <div className="admin-spending-search">
                    <input
                      type="search"
                      aria-label="Tìm kiếm tên khách hàng chi tiêu"
                      placeholder="Tìm tên khách hàng..."
                      value={customerSpendingQuery}
                      onChange={(event) => {
                        setCustomerSpendingQuery(event.target.value)
                        setCustomerSpendingPage(0)
                      }}
                    />
                    {customerSpendingQuery && (
                      <button
                        type="button"
                        className="orders-search-clear"
                        onClick={() => {
                          setCustomerSpendingQuery('')
                          setCustomerSpendingPage(0)
                        }}
                      >
                        Xóa
                      </button>
                    )}
                  </div>
                )}
              </div>
              {dashboardStats.customerSpendings.length > 0 ? (
                filteredCustomerSpendings.length > 0 ? (
                  <>
                    <div className="admin-customer-table-wrap">
                      <table className="admin-customer-table">
                        <thead><tr><th>Khách hàng</th><th>Đơn thành công</th><th>Tổng chi</th></tr></thead>
                        <tbody>
                          {visibleCustomerSpendings.map((customer, index) => (
                            <tr key={customer.id}>
                              <td>
                                <span className="admin-rank">
                                  #{safeCustomerSpendingPage * CUSTOMER_SPENDING_PER_PAGE + index + 1}
                                </span>
                                {customer.name}
                              </td>
                              <td>{customer.orderCount}</td>
                              <td className="admin-ranking-value">{formatPrice(customer.totalSpend)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                    <nav className="reviews-pagination" aria-label="Phân trang bảng khách hàng chi tiêu">
                      <button
                        type="button"
                        className="reviews-page-arrow"
                        aria-label="Trang trước"
                        disabled={safeCustomerSpendingPage === 0}
                        onClick={() => setCustomerSpendingPage(safeCustomerSpendingPage - 1)}
                      >
                        ‹
                      </button>
                      <div className="reviews-page-list">
                        {Array.from({ length: totalCustomerSpendingPages }, (_, pageIndex) => (
                          <button
                            key={pageIndex}
                            type="button"
                            className={`reviews-page-num${pageIndex === safeCustomerSpendingPage ? ' is-active' : ''}`}
                            aria-current={pageIndex === safeCustomerSpendingPage ? 'page' : undefined}
                            onClick={() => setCustomerSpendingPage(pageIndex)}
                          >
                            {pageIndex + 1}
                          </button>
                        ))}
                      </div>
                      <button
                        type="button"
                        className="reviews-page-arrow"
                        aria-label="Trang sau"
                        disabled={safeCustomerSpendingPage >= totalCustomerSpendingPages - 1}
                        onClick={() => setCustomerSpendingPage(safeCustomerSpendingPage + 1)}
                      >
                        ›
                      </button>
                      <span className="reviews-page-info">
                        Trang {safeCustomerSpendingPage + 1}/{totalCustomerSpendingPages} · {filteredCustomerSpendings.length} khách hàng
                      </span>
                    </nav>
                  </>
                ) : (
                  <p className="admin-empty-ranking">Không tìm thấy khách hàng nào khớp với "{customerSpendingQuery.trim()}".</p>
                )
              ) : <p className="admin-empty-ranking">Chưa có đơn hoàn tất để tổng hợp khách hàng.</p>}
            </section>

            <section className="admin-panel">
              <div className="admin-panel-heading admin-spending-heading">
                <div>
                  <h2>Bảng sản phẩm đã bán</h2>
                  <p>Tổng hợp sản phẩm trong đơn đã giao hoặc hoàn tất tại quầy.</p>
                </div>
                {dashboardStats.productSales.length > 0 && (
                  <div className="admin-spending-search">
                    <input
                      type="search"
                      aria-label="Tìm kiếm tên sản phẩm đã bán"
                      placeholder="Tìm tên sản phẩm..."
                      value={productSalesQuery}
                      onChange={(event) => {
                        setProductSalesQuery(event.target.value)
                        setProductSalesPage(0)
                      }}
                    />
                    {productSalesQuery && (
                      <button
                        type="button"
                        className="orders-search-clear"
                        onClick={() => {
                          setProductSalesQuery('')
                          setProductSalesPage(0)
                        }}
                      >
                        Xóa
                      </button>
                    )}
                  </div>
                )}
              </div>
              {dashboardStats.productSales.length > 0 ? (
                filteredProductSales.length > 0 ? (
                  <>
                    <div className="admin-customer-table-wrap">
                      <table className="admin-customer-table">
                        <thead><tr><th>Sản phẩm</th><th>Đã bán</th><th>Doanh thu</th></tr></thead>
                        <tbody>
                          {visibleProductSales.map((product, index) => (
                            <tr key={product.productName}>
                              <td>
                                <div className="admin-product-cell">
                                  <span className="admin-rank">
                                    #{safeProductSalesPage * PRODUCT_SALES_PER_PAGE + index + 1}
                                  </span>
                                  <span className="admin-ranking-image">
                                    {product.imageUrl
                                      ? <img src={product.imageUrl} alt="" loading="lazy" />
                                      : <span aria-hidden="true">P</span>}
                                  </span>
                                  <span>{product.productName}</span>
                                </div>
                              </td>
                              <td>{product.quantity}</td>
                              <td className="admin-ranking-value">{formatPrice(product.revenue)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                    <nav className="reviews-pagination" aria-label="Phân trang bảng sản phẩm đã bán">
                      <button
                        type="button"
                        className="reviews-page-arrow"
                        aria-label="Trang trước"
                        disabled={safeProductSalesPage === 0}
                        onClick={() => setProductSalesPage(safeProductSalesPage - 1)}
                      >
                        ‹
                      </button>
                      <div className="reviews-page-list">
                        {Array.from({ length: totalProductSalesPages }, (_, pageIndex) => (
                          <button
                            key={pageIndex}
                            type="button"
                            className={`reviews-page-num${pageIndex === safeProductSalesPage ? ' is-active' : ''}`}
                            aria-current={pageIndex === safeProductSalesPage ? 'page' : undefined}
                            onClick={() => setProductSalesPage(pageIndex)}
                          >
                            {pageIndex + 1}
                          </button>
                        ))}
                      </div>
                      <button
                        type="button"
                        className="reviews-page-arrow"
                        aria-label="Trang sau"
                        disabled={safeProductSalesPage >= totalProductSalesPages - 1}
                        onClick={() => setProductSalesPage(safeProductSalesPage + 1)}
                      >
                        ›
                      </button>
                      <span className="reviews-page-info">
                        Trang {safeProductSalesPage + 1}/{totalProductSalesPages} · {filteredProductSales.length} sản phẩm
                      </span>
                    </nav>
                  </>
                ) : (
                  <p className="admin-empty-ranking">Không tìm thấy sản phẩm nào khớp với "{productSalesQuery.trim()}".</p>
                )
              ) : <p className="admin-empty-ranking">Chưa có sản phẩm bán thành công.</p>}
            </section>
          </div>

          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div><h2>Doanh thu theo tháng (năm {year})</h2><p>Chỉ tính đơn online đã giao và đơn bán tại quầy đã hoàn tất.</p></div>
            </div>
            <div className="revenue-chart">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={revenueChart} margin={{ top: 10, right: 12, left: 8, bottom: 0 }}>
                  <defs>
                    <linearGradient id="adminRevenueGradient" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor="#eb5a67" />
                      <stop offset="100%" stopColor="#f5a2a3" />
                    </linearGradient>
                  </defs>
                  <CartesianGrid stroke="#eceef1" vertical={false} />
                  <XAxis dataKey="label" tickLine={false} axisLine={false} fontSize={10} />
                  <YAxis tickFormatter={(value) => `${Math.round(value / 1000000)}tr`} tickLine={false} axisLine={false} fontSize={9} width={44} />
                  <Tooltip formatter={(value) => formatPrice(Number(value))} />
                  <Bar dataKey="revenue" name="Doanh thu" fill="url(#adminRevenueGradient)" radius={[5, 5, 0, 0]} maxBarSize={38} />
                </BarChart>
              </ResponsiveContainer>
            </div>
            <div className="admin-chart-summary">
              <div><span>Tổng doanh thu</span><strong>{formatPrice(revenue?.totalRevenue ?? 0)}</strong></div>
              <div><span>Đơn tính doanh thu</span><strong>{revenue?.totalOrders ?? 0}</strong></div>
            </div>
          </section>
        </div>
      )}

      {!loading && !loadError && tab === 'catalog' && (
        <div className="admin-content">
          <div className="admin-catalog-top-grid">
          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div>
                <h2>Thương hiệu &amp; danh mục</h2>
                <p>Ngừng kích hoạt thay vì xóa để giữ liên kết dữ liệu.</p>
              </div>
              <div className="admin-subtabs" role="tablist" aria-label="Chọn thương hiệu hoặc danh mục">
                <button
                  type="button"
                  role="tab"
                  aria-selected={taxonomyTab === 'brands'}
                  className={taxonomyTab === 'brands' ? 'is-active' : ''}
                  onClick={() => setTaxonomyTab('brands')}
                >
                  Thương hiệu ({brands.length})
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={taxonomyTab === 'categories'}
                  className={taxonomyTab === 'categories' ? 'is-active' : ''}
                  onClick={() => setTaxonomyTab('categories')}
                >
                  Danh mục ({categories.length})
                </button>
              </div>
            </div>

            {taxonomyTab === 'brands' ? (
              <div className="admin-taxonomy-panel">
                <form className="admin-taxonomy-add-form" onSubmit={submitBrand}>
                  <label className="admin-taxonomy-field">
                    Tên thương hiệu mới
                    <input
                      required
                      maxLength={100}
                      placeholder="Ví dụ: Apple"
                      value={newBrand.name}
                      onChange={(event) => {
                        const name = event.target.value
                        setNewBrand((current) => ({
                          ...current,
                          name,
                          slug: current.slugEdited ? current.slug : toSlug(name),
                        }))
                      }}
                    />
                  </label>
                  <label className="admin-taxonomy-field">
                    Đường dẫn (slug)
                    <input
                      required
                      maxLength={120}
                      placeholder="vi-du-apple"
                      value={newBrand.slug}
                      onChange={(event) => setNewBrand((current) => ({ ...current, slug: event.target.value, slugEdited: true }))}
                    />
                  </label>
                  <button type="submit" disabled={working}>Thêm thương hiệu</button>
                </form>

                {brands.length > 0 ? (
                  <div className="admin-taxonomy-table-wrap">
                    <table className="admin-taxonomy-table">
                      <thead>
                        <tr>
                          <th>Tên thương hiệu</th>
                          <th>Đường dẫn (slug)</th>
                          <th>Trạng thái</th>
                          <th>Thao tác</th>
                        </tr>
                      </thead>
                      <tbody>
                        {brands.map((brand) => {
                          const formId = `brand-form-${brand.id}`
                          return (
                            <tr key={brand.id}>
                              <td>
                                <input
                                  form={formId}
                                  aria-label={`Tên thương hiệu ${brand.name}`}
                                  required
                                  maxLength={100}
                                  value={brand.name}
                                  onChange={(event) => updateBrand(brand.id, 'name', event.target.value)}
                                />
                              </td>
                              <td>
                                <input
                                  form={formId}
                                  aria-label={`Slug thương hiệu ${brand.name}`}
                                  required
                                  maxLength={120}
                                  value={brand.slug}
                                  onChange={(event) => updateBrand(brand.id, 'slug', event.target.value)}
                                />
                              </td>
                              <td>
                                <span className={`admin-taxonomy-state${brand.active ? ' admin-taxonomy-state--active' : ''}`}>
                                  {brand.active ? 'Đang hoạt động' : 'Đã ngừng'}
                                </span>
                              </td>
                              <td>
                                <form
                                  id={formId}
                                  className="admin-taxonomy-inline-actions"
                                  onSubmit={(event) => {
                                    event.preventDefault()
                                    mutate(() => apiClient.put(`/admin/brands/${brand.id}`, { name: brand.name, slug: brand.slug }), 'Đã cập nhật thương hiệu.')
                                  }}
                                >
                                  <button type="submit" disabled={working}>Lưu</button>
                                  <button
                                    className="admin-taxonomy-toggle"
                                    type="button"
                                    disabled={working}
                                    onClick={() => mutate(
                                      () => apiClient.patch(`/admin/brands/${brand.id}/active`, { active: !brand.active }),
                                      brand.active ? 'Đã ngừng thương hiệu.' : 'Đã kích hoạt thương hiệu.',
                                    )}
                                  >
                                    {brand.active ? 'Ngừng' : 'Kích hoạt'}
                                  </button>
                                </form>
                              </td>
                            </tr>
                          )
                        })}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <p className="admin-taxonomy-empty">Chưa có thương hiệu. Hãy thêm thương hiệu ở biểu mẫu phía trên.</p>
                )}
              </div>
            ) : (
              <div className="admin-taxonomy-panel">
                <form className="admin-taxonomy-add-form" onSubmit={submitCategory}>
                  <label className="admin-taxonomy-field">
                    Tên danh mục mới
                    <input
                      required
                      maxLength={120}
                      placeholder="Ví dụ: Điện thoại"
                      value={newCategory.name}
                      onChange={(event) => {
                        const name = event.target.value
                        setNewCategory((current) => ({
                          ...current,
                          name,
                          slug: current.slugEdited ? current.slug : toSlug(name),
                        }))
                      }}
                    />
                  </label>
                  <label className="admin-taxonomy-field">
                    Đường dẫn (slug)
                    <input
                      required
                      maxLength={140}
                      placeholder="vi-du-dien-thoai"
                      value={newCategory.slug}
                      onChange={(event) => setNewCategory((current) => ({ ...current, slug: event.target.value, slugEdited: true }))}
                    />
                  </label>
                  <button type="submit" disabled={working}>Thêm danh mục</button>
                </form>

                {categories.length > 0 ? (
                  <div className="admin-taxonomy-table-wrap">
                    <table className="admin-taxonomy-table">
                      <thead>
                        <tr>
                          <th>Tên danh mục</th>
                          <th>Đường dẫn (slug)</th>
                          <th>Trạng thái</th>
                          <th>Thao tác</th>
                        </tr>
                      </thead>
                      <tbody>
                        {categories.map((category) => {
                          const formId = `category-form-${category.id}`
                          return (
                            <tr key={category.id}>
                              <td>
                                <input
                                  form={formId}
                                  aria-label={`Tên danh mục ${category.name}`}
                                  required
                                  maxLength={120}
                                  value={category.name}
                                  onChange={(event) => updateCategory(category.id, 'name', event.target.value)}
                                />
                              </td>
                              <td>
                                <input
                                  form={formId}
                                  aria-label={`Slug danh mục ${category.name}`}
                                  required
                                  maxLength={140}
                                  value={category.slug}
                                  onChange={(event) => updateCategory(category.id, 'slug', event.target.value)}
                                />
                              </td>
                              <td>
                                <span className={`admin-taxonomy-state${category.active ? ' admin-taxonomy-state--active' : ''}`}>
                                  {category.active ? 'Đang hoạt động' : 'Đã ngừng'}
                                </span>
                              </td>
                              <td>
                                <form
                                  id={formId}
                                  className="admin-taxonomy-inline-actions"
                                  onSubmit={(event) => {
                                    event.preventDefault()
                                    mutate(() => apiClient.put(`/admin/categories/${category.id}`, { name: category.name, slug: category.slug, description: category.description }), 'Đã cập nhật danh mục.')
                                  }}
                                >
                                  <button type="submit" disabled={working}>Lưu</button>
                                  <button
                                    className="admin-taxonomy-toggle"
                                    type="button"
                                    disabled={working}
                                    onClick={() => mutate(
                                      () => apiClient.patch(`/admin/categories/${category.id}/active`, { active: !category.active }),
                                      category.active ? 'Đã ngừng danh mục.' : 'Đã kích hoạt danh mục.',
                                    )}
                                  >
                                    {category.active ? 'Ngừng' : 'Kích hoạt'}
                                  </button>
                                </form>
                              </td>
                            </tr>
                          )
                        })}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <p className="admin-taxonomy-empty">Chưa có danh mục. Hãy thêm danh mục ở biểu mẫu phía trên.</p>
                )}
              </div>
            )}
          </section>

          <section className="admin-panel">
            <div className="admin-panel-heading"><div><h2>Thêm sản phẩm</h2><p>Chọn loại sản phẩm, sau đó thêm các phiên bản màu và thông số.</p></div></div>
            <form className="admin-form-grid" onSubmit={submitProduct}>
              <label>
                Tên sản phẩm
                <input
                  required
                  maxLength={180}
                  value={newProduct.name}
                  onChange={(event) => {
                    const name = event.target.value
                    setNewProduct((current) => ({
                      ...current,
                      name,
                      slug: current.slugEdited ? current.slug : toSlug(name),
                    }))
                  }}
                />
              </label>
              <label>
                Slug
                <input
                  required
                  maxLength={200}
                  value={newProduct.slug}
                  onChange={(event) => setNewProduct((current) => ({ ...current, slug: event.target.value, slugEdited: true }))}
                  placeholder="ten-san-pham"
                />
              </label>
              <label>Model<input maxLength={100} value={newProduct.model} onChange={(event) => setNewProduct({ ...newProduct, model: event.target.value })} /></label>
              <label>Loại sản phẩm<select required value={newProduct.productType} onChange={(event) => setNewProduct({ ...newProduct, productType: event.target.value })}><option value="PHONE">Điện thoại</option><option value="USED_PHONE">Điện thoại cũ</option><option value="ACCESSORY">Phụ kiện</option></select></label>
              <label className="admin-full-width">
                {newProduct.productType === 'ACCESSORY' ? 'Ảnh phụ kiện' : 'Ảnh điện thoại'}
                <input ref={newProductImageInputRef} type="file" accept="image/jpeg,image/png" onChange={(event) => setNewProductImage(event.target.files?.[0] || null)} />
                <span className="admin-help-text">Chọn ảnh JPEG hoặc PNG từ máy tính, tối đa 5 MB. Có thể bỏ trống nếu chưa có ảnh.</span>
                {newProductPreviewUrl && (
                  <div className="admin-image-preview">
                    <img src={newProductPreviewUrl} alt="Xem trước ảnh sản phẩm" />
                    <span className="admin-image-selected">{newProductImage?.name}</span>
                  </div>
                )}
              </label>
              <label>Thương hiệu<select required value={newProduct.brandId} onChange={(event) => setNewProduct({ ...newProduct, brandId: event.target.value })}><option value="">Chọn thương hiệu</option>{brands.filter((brand) => brand.active).map((brand) => <option key={brand.id} value={brand.id}>{brand.name}</option>)}</select></label>
              <label>Danh mục<select required value={newProduct.categoryId} onChange={(event) => setNewProduct({ ...newProduct, categoryId: event.target.value })}><option value="">Chọn danh mục</option>{categories.filter((category) => category.active).map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>
              <label className="admin-full-width">Giới thiệu & thông số kỹ thuật<textarea maxLength={3000} rows={5} placeholder={newProduct.productType === 'ACCESSORY' ? 'Công suất:\nChuẩn kết nối:\nThiết bị tương thích:\nBảo hành:' : newProduct.productType === 'USED_PHONE' ? 'Tình trạng máy (VD: 99%, nguyên zin):\nPin:\nMàn hình:\nCamera:\nBảo hành:' : 'Điểm nổi bật:\nMàn hình:\nCamera:\nPin:\nBảo hành:'} value={newProduct.description} onChange={(event) => setNewProduct({ ...newProduct, description: event.target.value })} /><span className="admin-help-text">Chỉ nhập thông tin đã xác minh. Mỗi ý một dòng; nội dung sẽ hiển thị công khai trên trang sản phẩm, tối đa 3000 ký tự.</span></label>
              <button className="primary-button" type="submit" disabled={working || !brands.some((brand) => brand.active) || !categories.some((category) => category.active)}>Tạo sản phẩm</button>
            </form>
          </section>
          </div>

          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div>
                <h2>Danh sách sản phẩm & tồn kho</h2>
                <p>{filteredProducts.length} / {products.length} sản phẩm · bấm vào sản phẩm để xem và chỉnh sửa thông tin.</p>
              </div>
            </div>
            <div className="admin-toolbar">
              <AdminSearchBox
                storageKey="phonestore.admin.search.products"
                label="Tìm sản phẩm theo tên, model hoặc SKU"
                placeholder="Tìm theo tên, model, hãng hoặc SKU..."
                value={productQuery}
                onChange={setProductQuery}
                suggestions={productSearchSuggestions}
                suggestionTitle="Sản phẩm gợi ý"
              />
              <select
                aria-label="Lọc trạng thái sản phẩm"
                value={productStatusFilter}
                onChange={(event) => setProductStatusFilter(event.target.value)}
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="ACTIVE">Đang bán</option>
                <option value="INACTIVE">Đã ẩn</option>
              </select>
              {(productQuery || productStatusFilter !== 'ALL') && (
                <button
                  type="button"
                  className="admin-toolbar-reset"
                  onClick={() => {
                    setProductQuery('')
                    setProductStatusFilter('ALL')
                  }}
                >
                  Xóa lọc
                </button>
              )}
            </div>
            <div className="admin-product-list">
              {filteredProducts.map((product) => {
                const totalStock = product.variants.reduce((total, variant) => total + Number(variant.stock || 0), 0)
                return (
                  <div
                    className="admin-product admin-product--row"
                    key={product.id}
                    role="button"
                    tabIndex={0}
                    onClick={() => setEditingProductId(product.id)}
                    onKeyDown={(event) => {
                      if (event.key === 'Enter' || event.key === ' ') {
                        event.preventDefault()
                        setEditingProductId(product.id)
                      }
                    }}
                  >
                    <div className="admin-product-summary">
                      <div className="admin-product-title-group">
                        <span className="admin-product-thumb">
                          {product.imageUrl
                            ? <img src={product.imageUrl} alt="" loading="lazy" />
                            : <span aria-hidden="true">P</span>}
                        </span>
                        <div className="admin-product-title-copy">
                          <h3>{product.name}</h3>
                          <span>{product.productType === 'ACCESSORY' ? 'Phụ kiện' : product.productType === 'USED_PHONE' ? 'Điện thoại cũ' : 'Điện thoại'} · {product.brandName} · {product.categoryName}</span>
                        </div>
                      </div>
                      <div className="admin-product-indicators">
                        <span>{product.variants.length} phiên bản</span>
                        <span>{totalStock} sp tồn</span>
                        <span className={product.active ? 'admin-product-state--active' : 'admin-product-state--inactive'}>{product.active ? 'Đang bán' : 'Đã ẩn'}</span>
                      </div>
                      <span className="admin-product-edit-chip">Chi tiết</span>
                    </div>
                  </div>
                )
              })}
              {filteredProducts.length === 0 && (
                <p className="catalog-message">
                  {products.length === 0 ? 'Chưa có sản phẩm. Hãy tạo sản phẩm ở biểu mẫu phía trên.' : 'Không tìm thấy sản phẩm phù hợp với bộ lọc.'}
                </p>
              )}
            </div>
          </section>

          {editingProduct && (() => {
            const isAccessory = editingProduct.productType === 'ACCESSORY'
            const variantColorLabel = isAccessory ? 'Màu sắc / lựa chọn' : 'Màu sắc'
            const variantOptionLabel = isAccessory ? 'Thông số / kiểu' : 'Dung lượng'
            const availableBrands = brands.filter((brand) => brand.active || Number(brand.id) === Number(editingProduct.brandId))
            const availableCategories = categories.filter((category) => category.active || Number(category.id) === Number(editingProduct.categoryId))
            const previewImageUrl = productPreviewUrls[editingProduct.id] || editingProduct.imageUrl
            return (
              <div
                className="admin-modal-backdrop"
                role="presentation"
                onClick={(event) => {
                  if (event.target === event.currentTarget) setEditingProductId(null)
                }}
              >
                <div className="admin-modal admin-product-modal" role="dialog" aria-modal="true" aria-labelledby="admin-product-modal-title">
                  <div className="admin-modal-header">
                    <div>
                      <p className="eyebrow">CHỈNH SỬA SẢN PHẨM</p>
                      <h2 id="admin-product-modal-title">{editingProduct.name}</h2>
                      <span>{editingProduct.productType === 'ACCESSORY' ? 'Phụ kiện' : editingProduct.productType === 'USED_PHONE' ? 'Điện thoại cũ' : 'Điện thoại'} · {editingProduct.brandName} · {editingProduct.categoryName}</span>
                    </div>
                    <div className="admin-modal-header-actions">
                      <button
                        className={`admin-toggle${editingProduct.active ? '' : ' admin-toggle--activate'}`}
                        type="button"
                        disabled={working}
                        onClick={() => mutate(
                          () => apiClient.patch(`/admin/products/${editingProduct.id}/active`, { active: !editingProduct.active }),
                          editingProduct.active ? 'Đã ẩn sản phẩm.' : 'Đã kích hoạt sản phẩm.',
                        )}
                      >
                        {editingProduct.active ? 'Ngừng bán' : 'Kích hoạt'}
                      </button>
                      <button
                        type="button"
                        className="admin-modal-close"
                        aria-label="Đóng cửa sổ chỉnh sửa"
                        onClick={() => setEditingProductId(null)}
                      >
                        ×
                      </button>
                    </div>
                  </div>
                  <div className="admin-modal-body">
                    {error && <p className="admin-alert admin-alert--error" role="alert">{error}</p>}
                    {notice && <p className="admin-alert admin-alert--success" role="status">{notice}</p>}
                    <form className="admin-form-grid admin-product-edit" onSubmit={(event) => { event.preventDefault(); saveProduct(editingProduct) }}>
                      <label>Tên<input required maxLength={180} value={editingProduct.name} onChange={(event) => updateProduct(editingProduct.id, 'name', event.target.value)} /></label>
                      <label>Slug<input required maxLength={200} value={editingProduct.slug} onChange={(event) => updateProduct(editingProduct.id, 'slug', event.target.value)} /></label>
                      <label>Model<input maxLength={100} value={editingProduct.model || ''} onChange={(event) => updateProduct(editingProduct.id, 'model', event.target.value)} /></label>
                      <label>Loại sản phẩm<select required value={editingProduct.productType} onChange={(event) => updateProduct(editingProduct.id, 'productType', event.target.value)}><option value="PHONE">Điện thoại</option><option value="USED_PHONE">Điện thoại cũ</option><option value="ACCESSORY">Phụ kiện</option></select></label>
                      <label>Thương hiệu<select value={editingProduct.brandId} onChange={(event) => updateProduct(editingProduct.id, 'brandId', event.target.value)}>{availableBrands.map((brand) => <option key={brand.id} value={brand.id}>{brand.name}{brand.active ? '' : ' (Đã ngừng)'}</option>)}</select></label>
                      <label>Danh mục<select value={editingProduct.categoryId} onChange={(event) => updateProduct(editingProduct.id, 'categoryId', event.target.value)}>{availableCategories.map((category) => <option key={category.id} value={category.id}>{category.name}{category.active ? '' : ' (Đã ngừng)'}</option>)}</select></label>
                      <div className="admin-product-split">
                        <label className="admin-product-image-field">
                          Ảnh sản phẩm
                          <input ref={(element) => { productImageInputRefs.current[editingProduct.id] = element }} type="file" accept="image/jpeg,image/png" onChange={(event) => setProductImageFiles((current) => ({ ...current, [editingProduct.id]: event.target.files?.[0] || null }))} />
                          <span className="admin-help-text">JPEG/PNG tối đa 5 MB. Bỏ trống nếu giữ ảnh cũ.</span>
                          {previewImageUrl && (
                            <div className="admin-image-preview">
                              <img src={previewImageUrl} alt={editingProduct.name} />
                              <span className={productImageFiles[editingProduct.id] ? 'admin-image-selected' : 'admin-help-text'}>
                                {productImageFiles[editingProduct.id] ? productImageFiles[editingProduct.id].name : 'Ảnh hiện tại'}
                              </span>
                            </div>
                          )}
                        </label>
                        <label className="admin-product-desc-field">Giới thiệu &amp; thông số kỹ thuật<textarea maxLength={3000} rows={4} placeholder={'Điểm nổi bật:\nMàn hình:\nCamera:\nPin:\nBảo hành:'} value={editingProduct.description || ''} onChange={(event) => updateProduct(editingProduct.id, 'description', event.target.value)} /></label>
                      </div>
                      <button type="submit" disabled={working}>Lưu thông tin</button>
                    </form>
                    <div className="admin-variants">
                      <h4>Biến thể và tồn kho</h4>
                      <p className="admin-help-text">Tồn kho sửa trực tiếp chỉ dùng để điều chỉnh sau kiểm kê; hàng nhập thường ngày cần qua phiếu nhập.</p>
                      {editingProduct.variants.length > 0 && (
                        <div className="admin-variant-header" aria-hidden="true">
                          <span>SKU</span>
                          <span>{variantColorLabel}</span>
                          <span>{variantOptionLabel}</span>
                          <span>Giá (₫)</span>
                          <span>Tồn kho</span>
                          <span>Ảnh phiên bản</span>
                          <span>Thao tác</span>
                        </div>
                      )}
                      {editingProduct.variants.map((variant) => (
                        <form className="admin-variant-row" key={variant.id} onSubmit={(event) => { event.preventDefault(); saveVariant(variant) }}>
                          <input aria-label="SKU" required value={variant.sku} onChange={(event) => updateVariant(editingProduct.id, variant.id, 'sku', event.target.value)} />
                          <input aria-label={variantColorLabel} placeholder={variantColorLabel} required value={variant.color} onChange={(event) => updateVariant(editingProduct.id, variant.id, 'color', event.target.value)} />
                          <input aria-label={variantOptionLabel} placeholder={variantOptionLabel} required value={variant.storage} onChange={(event) => updateVariant(editingProduct.id, variant.id, 'storage', event.target.value)} />
                          <input aria-label="Giá" required type="number" min="0.01" step="0.01" value={variant.price} onChange={(event) => updateVariant(editingProduct.id, variant.id, 'price', event.target.value)} />
                          <input aria-label="Tồn kho" required type="number" min="0" value={variant.stock} onChange={(event) => updateVariant(editingProduct.id, variant.id, 'stock', event.target.value)} />
                          <div className="admin-variant-image-cell">
                            {variant.imageUrl && (
                              <img className="admin-variant-thumb" src={variant.imageUrl} alt="" />
                            )}
                            <input
                              aria-label="Ảnh phiên bản"
                              placeholder="URL hoặc chọn ảnh"
                              value={variant.imageUrl || ''}
                              onChange={(event) => updateVariant(editingProduct.id, variant.id, 'imageUrl', event.target.value)}
                            />
                            <label className="admin-variant-upload-btn">
                              Chọn ảnh
                              <input
                                type="file"
                                accept="image/png,image/jpeg"
                                disabled={working}
                                onChange={(event) => uploadVariantImage(
                                  event,
                                  (imageUrl) => updateVariant(editingProduct.id, variant.id, 'imageUrl', imageUrl),
                                )}
                              />
                            </label>
                          </div>
                          <button type="submit" disabled={working}>Lưu</button>
                          <button className="admin-toggle" type="button" disabled={working} onClick={() => mutate(() => apiClient.patch(`/admin/variants/${variant.id}/active`, { active: !variant.active }), variant.active ? 'Đã ẩn phiên bản.' : 'Đã kích hoạt phiên bản.')}>{variant.active ? 'Đang bán' : 'Đã ẩn'}</button>
                        </form>
                      ))}
                      <form className="admin-variant-row admin-variant-new" onSubmit={(event) => submitVariant(event, editingProduct.id)}>
                        {[
                          { field: 'sku', label: 'SKU', required: true },
                          { field: 'color', label: variantColorLabel, required: true },
                          { field: 'storage', label: variantOptionLabel, required: true },
                          { field: 'price', label: 'Giá', required: true },
                          { field: 'stock', label: 'Kho', required: true },
                        ].map(({ field, label, required }) => (
                          <input
                            key={field}
                            aria-label={label}
                            required={required}
                            placeholder={label}
                            type={field === 'price' || field === 'stock' ? 'number' : 'text'}
                            min={field === 'price' ? '0.01' : field === 'stock' ? '0' : undefined}
                            step={field === 'price' ? '0.01' : undefined}
                            value={variantDrafts[editingProduct.id]?.[field] ?? (field === 'stock' ? 0 : '')}
                            onChange={(event) => setVariantDrafts((current) => ({
                              ...current,
                              [editingProduct.id]: { ...(current[editingProduct.id] || blankVariant), [field]: event.target.value },
                            }))}
                          />
                        ))}
                        <div className="admin-variant-image-cell">
                          {variantDrafts[editingProduct.id]?.imageUrl && (
                            <img className="admin-variant-thumb" src={variantDrafts[editingProduct.id].imageUrl} alt="" />
                          )}
                          <input
                            aria-label="Ảnh phiên bản"
                            placeholder="URL hoặc chọn ảnh"
                            value={variantDrafts[editingProduct.id]?.imageUrl ?? ''}
                            onChange={(event) => setVariantDrafts((current) => ({
                              ...current,
                              [editingProduct.id]: { ...(current[editingProduct.id] || blankVariant), imageUrl: event.target.value },
                            }))}
                          />
                          <label className="admin-variant-upload-btn">
                            Chọn ảnh
                            <input
                              type="file"
                              accept="image/png,image/jpeg"
                              disabled={working}
                              onChange={(event) => uploadVariantImage(
                                event,
                                (imageUrl) => setVariantDrafts((current) => ({
                                  ...current,
                                  [editingProduct.id]: { ...(current[editingProduct.id] || blankVariant), imageUrl },
                                })),
                              )}
                            />
                          </label>
                        </div>
                        <button type="submit" disabled={working}>Thêm phiên bản</button>
                      </form>
                    </div>
                  </div>
                </div>
              </div>
            )
          })()}
        </div>
      )}

      {!loading && !loadError && tab === 'orders' && (
        <>
        <section className="admin-panel admin-order-panel">
          <div className="admin-panel-heading">
            <div>
              <h2>Quản lý đơn hàng</h2>
              <p>{filteredOrders.length} / {orders.length} đơn hàng · các đơn bị hủy sẽ được hoàn lại tồn kho.</p>
            </div>
          </div>
          <div className="admin-toolbar">
            <AdminSearchBox
              storageKey="phonestore.admin.search.orders"
              label="Tìm đơn hàng theo mã, tên khách, SĐT hoặc sản phẩm"
              placeholder="Tìm mã đơn, tên khách, SĐT, tên sản phẩm..."
              value={orderQuery}
              onChange={setOrderQuery}
              suggestions={orderSearchSuggestions}
              suggestionTitle="Đơn hàng gần đây"
            />
            <select
              aria-label="Lọc trạng thái đơn hàng"
              value={orderStatusFilter}
              onChange={(event) => setOrderStatusFilter(event.target.value)}
            >
              <option value="ALL">Tất cả trạng thái</option>
              {dashboardStatuses.map((status) => <option key={status} value={status}>{statusLabels[status]}</option>)}
            </select>
            <select
              aria-label="Lọc kênh bán hàng"
              value={orderChannelFilter}
              onChange={(event) => setOrderChannelFilter(event.target.value)}
            >
              <option value="ALL">Tất cả kênh</option>
              <option value="ONLINE">Đơn online</option>
              <option value="COUNTER">Bán tại quầy</option>
            </select>
            <select
              aria-label="Lọc loại sản phẩm trong đơn"
              value={orderProductTypeFilter}
              onChange={(event) => setOrderProductTypeFilter(event.target.value)}
            >
              <option value="ALL">Tất cả loại SP</option>
              <option value="PHONE">Điện thoại</option>
              <option value="USED_PHONE">Điện thoại cũ</option>
              <option value="ACCESSORY">Phụ kiện</option>
            </select>
            <select
              aria-label="Lọc thương hiệu sản phẩm trong đơn"
              value={orderBrandFilter}
              onChange={(event) => setOrderBrandFilter(event.target.value)}
            >
              <option value="ALL">Tất cả thương hiệu</option>
              {brands.map((brand) => <option key={brand.id} value={brand.name}>{brand.name}</option>)}
            </select>
            {(orderQuery || orderStatusFilter !== 'ALL' || orderChannelFilter !== 'ALL' || orderProductTypeFilter !== 'ALL' || orderBrandFilter !== 'ALL') && (
              <button
                type="button"
                className="admin-toolbar-reset"
                onClick={() => {
                  setOrderQuery('')
                  setOrderStatusFilter('ALL')
                  setOrderChannelFilter('ALL')
                  setOrderProductTypeFilter('ALL')
                  setOrderBrandFilter('ALL')
                }}
              >
                Xóa lọc
              </button>
            )}
          </div>
          <OrderTable orders={filteredOrders} working={working} onUpdate={updateOrderStatus} />
        </section>

        <section className="admin-panel" style={{ marginTop: '20px' }}>
          <div className="admin-panel-heading">
            <div>
              <h2>Cài đặt chuyển khoản ngân hàng</h2>
              <p>Đổi thông tin tài khoản và ảnh mã QR hiển thị cho khách khi chọn thanh toán chuyển khoản.</p>
            </div>
          </div>
          <form className="admin-form-grid" onSubmit={savePaymentSettings}>
            <label>
              Tên ngân hàng
              <input
                required
                maxLength={120}
                value={paymentSettings.bankName}
                onChange={(event) => setPaymentSettings((current) => ({ ...current, bankName: event.target.value }))}
              />
            </label>
            <label>
              Số tài khoản
              <input
                required
                maxLength={60}
                value={paymentSettings.accountNumber}
                onChange={(event) => setPaymentSettings((current) => ({ ...current, accountNumber: event.target.value }))}
              />
            </label>
            <label>
              Tên chủ tài khoản
              <input
                required
                maxLength={120}
                value={paymentSettings.accountHolder}
                onChange={(event) => setPaymentSettings((current) => ({ ...current, accountHolder: event.target.value }))}
              />
            </label>
            <label className="admin-form-wide">
              Ảnh mã QR chuyển khoản (để trống sẽ tự tạo QR VietQR)
              <div className="admin-variant-image-cell">
                {paymentSettings.qrImageUrl && (
                  <img className="admin-variant-thumb" src={paymentSettings.qrImageUrl} alt="Mã QR chuyển khoản" />
                )}
                <input
                  maxLength={1000}
                  placeholder="Dán link ảnh hoặc bấm Chọn ảnh QR từ máy"
                  value={paymentSettings.qrImageUrl || ''}
                  onChange={(event) => setPaymentSettings((current) => ({ ...current, qrImageUrl: event.target.value }))}
                />
                <label className="admin-variant-upload-btn">
                  Chọn ảnh QR
                  <input
                    type="file"
                    accept="image/png,image/jpeg"
                    disabled={working}
                    onChange={(event) => uploadVariantImage(
                      event,
                      (qrImageUrl) => setPaymentSettings((current) => ({ ...current, qrImageUrl })),
                    )}
                  />
                </label>
                {paymentSettings.qrImageUrl && (
                  <button
                    type="button"
                    className="orders-search-clear"
                    onClick={() => setPaymentSettings((current) => ({ ...current, qrImageUrl: '' }))}
                  >
                    Xóa ảnh
                  </button>
                )}
              </div>
            </label>
            <div className="admin-form-wide">
              <button className="primary-button" type="submit" disabled={working}>
                Lưu cài đặt chuyển khoản
              </button>
            </div>
          </form>
        </section>
        </>
      )}
      {!loading && !loadError && tab === 'promotions' && (
        <div className="admin-content">
          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div>
                <h2>Tạo mã giảm giá</h2>
                <p>Điền thông tin chính để tạo mã dùng cho tất cả sản phẩm. Điều kiện phụ có thể mở khi cần.</p>
              </div>
            </div>
            <form className="admin-form-grid promotion-admin-form" onSubmit={submitPromotion}>
              <fieldset className="promotion-form-section">
                <legend>1. Thông tin mã</legend>
                <div className="promotion-form-fields">
                  <label>
                    Tên chương trình
                    <input required maxLength={120} value={promotionDraft.name} onChange={(event) => setPromotionDraft({ ...promotionDraft, name: event.target.value })} placeholder="Ví dụ: Ưu đãi cuối tuần" />
                  </label>
                  <label>
                    Mã khách nhập
                    <input required maxLength={40} pattern="[A-Za-z0-9_-]{3,40}" value={promotionDraft.code} onChange={(event) => setPromotionDraft({ ...promotionDraft, code: event.target.value.toUpperCase() })} placeholder="Ví dụ: PHONE10" />
                    <span className="admin-help-text">Từ 3–40 ký tự, chỉ dùng chữ, số, dấu gạch ngang hoặc gạch dưới.</span>
                  </label>
                </div>
              </fieldset>
              <fieldset className="promotion-form-section">
                <legend>2. Mức giảm</legend>
                <div className="promotion-form-fields">
                  <label>
                    Cách giảm
                    <select value={promotionDraft.discountType} onChange={(event) => setPromotionDraft({ ...promotionDraft, discountType: event.target.value })}>
                      <option value="PERCENTAGE">Theo phần trăm</option>
                      <option value="FIXED_AMOUNT">Theo số tiền</option>
                    </select>
                  </label>
                  <label>
                    {promotionDraft.discountType === 'PERCENTAGE' ? 'Mức giảm (%)' : 'Số tiền giảm (đ)'}
                    <input required type="number" min="0.01" max={promotionDraft.discountType === 'PERCENTAGE' ? 100 : undefined} step="0.01" value={promotionDraft.discountValue} onChange={(event) => setPromotionDraft({ ...promotionDraft, discountValue: event.target.value })} placeholder={promotionDraft.discountType === 'PERCENTAGE' ? 'Ví dụ: 10' : 'Ví dụ: 50000'} />
                    {promotionDraft.discountType === 'PERCENTAGE' && <span className="admin-help-text">Tối đa 100% giá trị sản phẩm đủ điều kiện.</span>}
                  </label>
                </div>
              </fieldset>
              <fieldset className="promotion-form-section">
                <legend>3. Thời hạn</legend>
                <div className="promotion-form-fields">
                  <label>
                    Bắt đầu từ
                    <input required type="date" value={promotionDraft.startDate} onChange={(event) => setPromotionDraft({ ...promotionDraft, startDate: event.target.value })} />
                  </label>
                  <label>
                    Kết thúc vào
                    <input required type="date" min={promotionDraft.startDate || undefined} value={promotionDraft.endDate} onChange={(event) => setPromotionDraft({ ...promotionDraft, endDate: event.target.value })} />
                  </label>
                </div>
                <p className="admin-help-text promotion-all-products">Mã giảm giá áp dụng cho tất cả sản phẩm trong đơn hàng.</p>
              </fieldset>
              <details className="promotion-advanced">
                <summary>
                  <strong>Điều kiện nâng cao</strong>
                  <span>Đơn tối thiểu · giới hạn lượt dùng · mô tả</span>
                </summary>
                <div className="promotion-form-fields">
                  <label>
                    Đơn hàng tối thiểu (đ)
                    <input required type="number" min="0" step="0.01" value={promotionDraft.minimumOrderAmount} onChange={(event) => setPromotionDraft({ ...promotionDraft, minimumOrderAmount: event.target.value })} />
                    <span className="admin-help-text">Để 0 nếu không yêu cầu giá trị đơn tối thiểu.</span>
                  </label>
                  <label>
                    Giới hạn lượt dùng
                    <input type="number" min="1" value={promotionDraft.maxUses} onChange={(event) => setPromotionDraft({ ...promotionDraft, maxUses: event.target.value })} placeholder="Để trống nếu không giới hạn" />
                  </label>
                  <label className="admin-full-width">
                    Mô tả cho khách hàng
                    <input maxLength={500} value={promotionDraft.description} onChange={(event) => setPromotionDraft({ ...promotionDraft, description: event.target.value })} placeholder="Không bắt buộc" />
                  </label>
                </div>
              </details>
              <div className="promotion-form-actions admin-full-width">
                <button className="primary-button" type="submit" disabled={working}>Tạo mã giảm giá</button>
              </div>
            </form>
          </section>
          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div>
                <h2>Danh sách mã giảm giá</h2>
                <p>{filteredPromotions.length} / {promotions.length} mã · lượt dùng được hoàn lại tự động khi hủy đơn.</p>
              </div>
            </div>
            <div className="admin-toolbar">
              <AdminSearchBox
                storageKey="phonestore.admin.search.promotions"
                label="Tìm mã giảm giá theo tên hoặc mã"
                placeholder="Tìm theo tên chương trình hoặc mã (VD: PHONE10)..."
                value={promotionQuery}
                onChange={setPromotionQuery}
                suggestions={promotionSearchSuggestions}
                suggestionTitle="Mã giảm giá gợi ý"
              />
              <select
                aria-label="Lọc trạng thái mã giảm giá"
                value={promotionStatusFilter}
                onChange={(event) => setPromotionStatusFilter(event.target.value)}
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="ACTIVE">Đang bật</option>
                <option value="INACTIVE">Đã tắt</option>
              </select>
              {(promotionQuery || promotionStatusFilter !== 'ALL') && (
                <button
                  type="button"
                  className="admin-toolbar-reset"
                  onClick={() => {
                    setPromotionQuery('')
                    setPromotionStatusFilter('ALL')
                  }}
                >
                  Xóa lọc
                </button>
              )}
            </div>

            {filteredPromotions.length > 0 ? (
              <div className="admin-table-wrap">
                <table className="admin-order-table">
                  <thead>
                    <tr>
                      <th>Chương trình &amp; Mã</th>
                      <th>Mức giảm</th>
                      <th>Thời hạn</th>
                      <th>Lượt dùng</th>
                      <th>Trạng thái</th>
                      <th>Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredPromotions.map((promotion) => (
                      <tr key={promotion.id}>
                        <td className="admin-promo-cell-title">
                          <strong>{promotion.name}</strong>
                          <span className="admin-promotion-code">{promotion.code}</span>
                          {promotion.description && <p>{promotion.description}</p>}
                        </td>
                        <td className="admin-promo-cell-discount">
                          <strong>
                            {promotion.discountType === 'PERCENTAGE'
                              ? `Giảm ${promotion.discountValue}%`
                              : `Giảm ${formatPrice(promotion.discountValue)}`}
                          </strong>
                          <span>Đơn tối thiểu {formatPrice(promotion.minimumOrderAmount)}</span>
                        </td>
                        <td className="admin-promo-cell-dates">
                          <span>{formatPromotionDate(promotion.startDate)}</span>
                          <span>đến {formatPromotionDate(promotion.endDate)}</span>
                        </td>
                        <td className="admin-promo-cell-uses">
                          <strong>{promotion.usedCount}</strong>
                          <span>/ {promotion.maxUses ?? 'Không giới hạn'}</span>
                        </td>
                        <td className="admin-order-cell-status">
                          <span className={`admin-promotion-status${promotion.active ? ' admin-promotion-status--active' : ' admin-promotion-status--inactive'}`}>
                            {promotion.active ? 'Đang bật' : 'Đã tắt'}
                          </span>
                        </td>
                        <td className="admin-order-cell-status">
                          <div className="admin-promo-actions">
                            <button className="admin-promo-edit-btn" type="button" disabled={working} onClick={() => editPromotion(promotion)}>Sửa</button>
                            <button
                              className={`admin-toggle${promotion.active ? '' : ' admin-toggle--activate'}`}
                              type="button"
                              disabled={working}
                              onClick={() => mutate(
                                () => apiClient.patch(`/admin/promotions/${promotion.id}/active`, { active: !promotion.active }),
                                promotion.active ? 'Đã tắt mã giảm giá.' : 'Đã bật mã giảm giá.',
                              )}
                            >
                              {promotion.active ? 'Tắt' : 'Bật'}
                            </button>
                            <button className="admin-promotion-delete" type="button" disabled={working} onClick={() => deletePromotion(promotion)}>Xóa</button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="catalog-message">
                {promotions.length === 0 ? 'Chưa có mã giảm giá. Hãy tạo mã ở biểu mẫu phía trên.' : 'Không tìm thấy mã giảm giá phù hợp.'}
              </p>
            )}
          </section>

          {editingPromotionId && (
            <div
              className="admin-modal-backdrop"
              role="presentation"
              onClick={(event) => {
                if (event.target === event.currentTarget) setEditingPromotionId(null)
              }}
            >
              <div className="admin-modal admin-promo-modal" role="dialog" aria-modal="true" aria-labelledby="admin-promo-modal-title">
                <div className="admin-modal-header">
                  <div>
                    <p className="eyebrow">CHỈNH SỬA MÃ GIẢM GIÁ</p>
                    <h2 id="admin-promo-modal-title">{editPromotionDraft.name || editPromotionDraft.code}</h2>
                    <span>Mã: {editPromotionDraft.code}</span>
                  </div>
                  <div className="admin-modal-header-actions">
                    <button
                      type="button"
                      className="admin-modal-close"
                      aria-label="Đóng cửa sổ chỉnh sửa mã giảm giá"
                      onClick={() => setEditingPromotionId(null)}
                    >
                      ×
                    </button>
                  </div>
                </div>
                <div className="admin-modal-body">
                  {error && <p className="admin-alert admin-alert--error" role="alert">{error}</p>}
                  <form className="admin-form-grid promotion-admin-form" onSubmit={saveEditedPromotion}>
                    <fieldset className="promotion-form-section">
                      <legend>1. Thông tin mã</legend>
                      <div className="promotion-form-fields">
                        <label>
                          Tên chương trình
                          <input required maxLength={120} value={editPromotionDraft.name} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, name: event.target.value })} />
                        </label>
                        <label>
                          Mã khách nhập
                          <input required maxLength={40} pattern="[A-Za-z0-9_-]{3,40}" value={editPromotionDraft.code} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, code: event.target.value.toUpperCase() })} />
                        </label>
                      </div>
                    </fieldset>
                    <fieldset className="promotion-form-section">
                      <legend>2. Mức giảm</legend>
                      <div className="promotion-form-fields">
                        <label>
                          Cách giảm
                          <select value={editPromotionDraft.discountType} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, discountType: event.target.value })}>
                            <option value="PERCENTAGE">Theo phần trăm</option>
                            <option value="FIXED_AMOUNT">Theo số tiền</option>
                          </select>
                        </label>
                        <label>
                          {editPromotionDraft.discountType === 'PERCENTAGE' ? 'Mức giảm (%)' : 'Số tiền giảm (đ)'}
                          <input required type="number" min="0.01" max={editPromotionDraft.discountType === 'PERCENTAGE' ? 100 : undefined} step="0.01" value={editPromotionDraft.discountValue} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, discountValue: event.target.value })} />
                        </label>
                      </div>
                    </fieldset>
                    <fieldset className="promotion-form-section promotion-form-section--wide">
                      <legend>3. Thời hạn &amp; Điều kiện</legend>
                      <div className="promotion-form-fields">
                        <label>
                          Bắt đầu từ
                          <input required type="date" value={editPromotionDraft.startDate} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, startDate: event.target.value })} />
                        </label>
                        <label>
                          Kết thúc vào
                          <input required type="date" min={editPromotionDraft.startDate || undefined} value={editPromotionDraft.endDate} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, endDate: event.target.value })} />
                        </label>
                        <label>
                          Đơn hàng tối thiểu (đ)
                          <input required type="number" min="0" step="0.01" value={editPromotionDraft.minimumOrderAmount} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, minimumOrderAmount: event.target.value })} />
                        </label>
                        <label>
                          Giới hạn lượt dùng
                          <input type="number" min="1" value={editPromotionDraft.maxUses} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, maxUses: event.target.value })} placeholder="Không giới hạn" />
                        </label>
                        <label className="admin-full-width">
                          Mô tả cho khách hàng
                          <input maxLength={500} value={editPromotionDraft.description} onChange={(event) => setEditPromotionDraft({ ...editPromotionDraft, description: event.target.value })} placeholder="Không bắt buộc" />
                        </label>
                      </div>
                    </fieldset>
                    <div className="promotion-form-actions admin-full-width">
                      <button className="primary-button" type="submit" disabled={working}>Lưu thay đổi</button>
                      <button className="admin-secondary-button" type="button" disabled={working} onClick={() => setEditingPromotionId(null)}>Hủy</button>
                    </div>
                  </form>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
      {!loading && !loadError && tab === 'users' && (
        <div className="admin-content">
          <section className="admin-panel">
            <div className="admin-panel-heading"><div><h2>Tạo tài khoản nhân viên</h2><p>Nhân viên có thể đăng nhập, cập nhật hồ sơ và thực hiện nghiệp vụ cửa hàng.</p></div></div>
            <form className="admin-form-grid admin-employee-form" onSubmit={submitEmployee}>
              <label>Họ và tên<input required maxLength={120} value={newEmployee.fullName} onChange={(event) => setNewEmployee({ ...newEmployee, fullName: event.target.value })} /></label>
              <label>Email đăng nhập<input required type="email" maxLength={254} value={newEmployee.email} onChange={(event) => setNewEmployee({ ...newEmployee, email: event.target.value })} /></label>
              <label>Mật khẩu tạm thời<input required type="password" minLength={8} maxLength={72} value={newEmployee.password} onChange={(event) => setNewEmployee({ ...newEmployee, password: event.target.value })} /></label>
              <button className="primary-button" type="submit" disabled={working}>Tạo nhân viên</button>
            </form>
          </section>
          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div>
                <h2>Tài khoản</h2>
                <p>{filteredUsers.length} / {users.length} tài khoản · tài khoản ngừng kích hoạt không thể đăng nhập hoặc dùng JWT đang còn hạn.</p>
              </div>
            </div>
            <div className="admin-user-stats-grid">
              {[
                { role: 'ALL', label: 'Tổng tài khoản', count: users.length, dot: 'all' },
                { role: 'ADMIN', label: 'Quản trị viên (Admin)', count: users.filter((item) => item.role === 'ADMIN').length, dot: 'admin' },
                { role: 'EMPLOYEE', label: 'Nhân viên', count: users.filter((item) => item.role === 'EMPLOYEE').length, dot: 'employee' },
                { role: 'CUSTOMER', label: 'Khách hàng', count: users.filter((item) => item.role === 'CUSTOMER').length, dot: 'customer' },
              ].map((stat) => (
                <button
                  key={stat.role}
                  type="button"
                  className={`admin-user-stat-card admin-user-stat-card--${stat.dot}${userRoleFilter === stat.role ? ' is-active' : ''}`}
                  onClick={() => setUserRoleFilter(stat.role)}
                >
                  <strong>{stat.count}</strong>
                  <span>{stat.label}</span>
                </button>
              ))}
            </div>
            <div className="admin-toolbar">
              <AdminSearchBox
                storageKey="phonestore.admin.search.users"
                label="Tìm tài khoản theo tên, email hoặc SĐT"
                placeholder="Tìm theo tên, email hoặc số điện thoại..."
                value={userQuery}
                onChange={setUserQuery}
                suggestions={userSearchSuggestions}
                suggestionTitle="Tài khoản gợi ý"
              />
              <select
                aria-label="Lọc vai trò tài khoản"
                value={userRoleFilter}
                onChange={(event) => setUserRoleFilter(event.target.value)}
              >
                <option value="ALL">Tất cả vai trò</option>
                <option value="CUSTOMER">Khách hàng</option>
                <option value="EMPLOYEE">Nhân viên</option>
                <option value="ADMIN">Quản trị viên</option>
              </select>
              {(userQuery || userRoleFilter !== 'ALL') && (
                <button
                  type="button"
                  className="admin-toolbar-reset"
                  onClick={() => {
                    setUserQuery('')
                    setUserRoleFilter('ALL')
                  }}
                >
                  Xóa lọc
                </button>
              )}
            </div>
            <div className="admin-user-list">
              {filteredUsers.map((account) => (
                <article
                  className="admin-user-row admin-user-row--clickable"
                  key={account.id}
                  role="button"
                  tabIndex={0}
                  onClick={() => setSelectedUserId(account.id)}
                  onKeyDown={(event) => {
                    if (event.key === 'Enter' || event.key === ' ') {
                      event.preventDefault()
                      setSelectedUserId(account.id)
                    }
                  }}
                >
                  <div>
                    <strong>{account.fullName}</strong>
                    <span>{account.email}{account.phone ? ` · ${account.phone}` : ''}</span>
                  </div>
                  <span className="admin-user-role">{roleLabels[account.role] || account.role}</span>
                  <span className={account.active ? 'admin-user-state' : 'admin-user-state admin-user-state--inactive'}>{account.active ? 'Đang hoạt động' : 'Đã khóa'}</span>
                  <div className="admin-user-row-actions">
                    <button
                      type="button"
                      className="admin-user-view-btn"
                      onClick={(event) => {
                        event.stopPropagation()
                        setSelectedUserId(account.id)
                      }}
                    >
                      Xem thông tin
                    </button>
                    <button
                      className={`admin-toggle${account.active ? '' : ' admin-toggle--activate'}`}
                      type="button"
                      disabled={working || account.email.toLowerCase() === user.email.toLowerCase()}
                      onClick={(event) => {
                        event.stopPropagation()
                        mutate(() => apiClient.patch(`/admin/users/${account.id}/active`, { active: !account.active }), account.active ? 'Đã khóa tài khoản.' : 'Đã kích hoạt tài khoản.')
                      }}
                    >
                      {account.active ? 'Khóa tài khoản' : 'Mở khóa'}
                    </button>
                  </div>
                </article>
              ))}
              {filteredUsers.length === 0 && (
                <p className="catalog-message">
                  {users.length === 0 ? 'Chưa có tài khoản.' : 'Không tìm thấy tài khoản phù hợp.'}
                </p>
              )}
            </div>
          </section>

          {selectedUser && (() => {
            const userOrders = orders.filter((order) => Number(order.customerId) === Number(selectedUser.id))
            const employeeOrders = orders.filter((order) => order.createdByEmployeeName && order.createdByEmployeeName === selectedUser.fullName)
            const relatedOrders = selectedUser.role === 'CUSTOMER' ? userOrders : employeeOrders
            const completedOrders = relatedOrders.filter((order) => order.status === 'DELIVERED' || order.status === 'COMPLETED')
            const totalSpend = completedOrders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0)
            const latestAddress = userOrders.find((order) => order.shippingAddress)?.shippingAddress
            return (
              <div
                className="admin-modal-backdrop"
                role="presentation"
                onClick={(event) => {
                  if (event.target === event.currentTarget) setSelectedUserId(null)
                }}
              >
                <div className="admin-modal admin-user-modal" role="dialog" aria-modal="true" aria-labelledby="admin-user-modal-title">
                  <div className="admin-modal-header">
                    <div>
                      <p className="eyebrow">HỒ SƠ TÀI KHOẢN</p>
                      <h2 id="admin-user-modal-title">{selectedUser.fullName}</h2>
                      <span>{selectedUser.email} · {roleLabels[selectedUser.role] || selectedUser.role}</span>
                    </div>
                    <div className="admin-modal-header-actions">
                      <button
                        className={`admin-toggle${selectedUser.active ? '' : ' admin-toggle--activate'}`}
                        type="button"
                        disabled={working || selectedUser.email.toLowerCase() === user.email.toLowerCase()}
                        onClick={() => mutate(() => apiClient.patch(`/admin/users/${selectedUser.id}/active`, { active: !selectedUser.active }), selectedUser.active ? 'Đã khóa tài khoản.' : 'Đã kích hoạt tài khoản.')}
                      >
                        {selectedUser.active ? 'Khóa tài khoản' : 'Mở khóa'}
                      </button>
                      <button
                        type="button"
                        className="admin-modal-close"
                        aria-label="Đóng thông tin tài khoản"
                        onClick={() => setSelectedUserId(null)}
                      >
                        ×
                      </button>
                    </div>
                  </div>
                  <div className="admin-modal-body">
                    <dl className="admin-user-detail-grid">
                      <div>
                        <dt>Họ và tên</dt>
                        <dd>{selectedUser.fullName}</dd>
                      </div>
                      <div>
                        <dt>Email</dt>
                        <dd>{selectedUser.email}</dd>
                      </div>
                      <div>
                        <dt>Số điện thoại</dt>
                        <dd>{selectedUser.phone || 'Chưa cập nhật'}</dd>
                      </div>
                      <div>
                        <dt>Vai trò</dt>
                        <dd>{roleLabels[selectedUser.role] || selectedUser.role}</dd>
                      </div>
                      <div>
                        <dt>Trạng thái</dt>
                        <dd>
                          <span className={selectedUser.active ? 'admin-user-state' : 'admin-user-state admin-user-state--inactive'}>
                            {selectedUser.active ? 'Đang hoạt động' : 'Đã khóa'}
                          </span>
                        </dd>
                      </div>
                      <div>
                        <dt>Ngày tạo</dt>
                        <dd>{selectedUser.createdAt ? new Date(selectedUser.createdAt).toLocaleString('vi-VN') : '—'}</dd>
                      </div>
                      {latestAddress && (
                        <div className="admin-full-width">
                          <dt>Địa chỉ giao hàng gần nhất</dt>
                          <dd>{latestAddress}</dd>
                        </div>
                      )}
                    </dl>

                    <div className="admin-user-stats">
                      <div>
                        <span>{selectedUser.role === 'CUSTOMER' ? 'Tổng đơn đã đặt' : 'Đơn đã xử lý'}</span>
                        <strong>{relatedOrders.length}</strong>
                      </div>
                      <div>
                        <span>Đơn thành công</span>
                        <strong>{completedOrders.length}</strong>
                      </div>
                      <div>
                        <span>{selectedUser.role === 'CUSTOMER' ? 'Tổng chi tiêu' : 'Doanh số tại quầy'}</span>
                        <strong>{formatPrice(totalSpend)}</strong>
                      </div>
                    </div>

                    <div className="admin-user-orders">
                      <h3>{selectedUser.role === 'CUSTOMER' ? 'Lịch sử đơn hàng' : 'Giao dịch gần đây'}</h3>
                      {relatedOrders.length > 0 ? (
                        <div className="admin-taxonomy-table-wrap">
                          <table className="admin-taxonomy-table">
                            <thead>
                              <tr>
                                <th>Mã đơn</th>
                                <th>Ngày</th>
                                <th>Tổng tiền</th>
                                <th>Trạng thái</th>
                              </tr>
                            </thead>
                            <tbody>
                              {relatedOrders.slice(0, 10).map((order) => (
                                <tr key={order.id}>
                                  <td><strong>{order.orderNumber}</strong></td>
                                  <td>{new Date(order.createdAt).toLocaleString('vi-VN')}</td>
                                  <td><strong className="admin-user-order-total">{formatPrice(order.totalAmount)}</strong></td>
                                  <td>
                                    <span className={`order-status order-status--${order.status.toLowerCase()}`}>
                                      {statusLabels[order.status] || order.status}
                                    </span>
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      ) : (
                        <p className="admin-taxonomy-empty">Tài khoản này chưa có đơn hàng nào.</p>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            )
          })()}
        </div>
      )}
    </section>
  )
}

function AdminSearchBox({ label, placeholder, value, onChange }) {
  return (
    <div className="admin-search-box">
      <svg className="admin-search-icon" viewBox="0 0 24 24" aria-hidden="true">
        <circle cx="10.8" cy="10.8" r="6.3" />
        <path d="m15.4 15.4 4.2 4.2" />
      </svg>
      <input
        type="search"
        aria-label={label}
        placeholder={placeholder}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
      {value && (
        <button
          type="button"
          className="admin-search-clear"
          aria-label="Xóa từ khóa"
          onClick={() => onChange('')}
        >
          ×
        </button>
      )}
    </div>
  )
}

function OrderTable({ orders, working, onUpdate }) {
  const [selectedStatuses, setSelectedStatuses] = useState({})

  if (orders.length === 0) return <p className="catalog-message">Chưa có đơn hàng.</p>

  async function confirmStatus(orderId) {
    const status = selectedStatuses[orderId]
    if (!status) return

    const updated = await onUpdate(orderId, status)
    if (updated) {
      setSelectedStatuses((current) => ({ ...current, [orderId]: '' }))
    }
  }

  return (
    <div className="admin-table-wrap">
      <table className="admin-order-table">
        <thead>
          <tr>
            <th>Đơn hàng</th>
            <th>Khách hàng &amp; Giao nhận</th>
            <th>Sản phẩm</th>
            <th>Thanh toán</th>
            <th>Trạng thái &amp; Xử lý</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => {
            const options = statusOptions[order.status] || []
            return (
              <tr key={order.id}>
                <td className="admin-order-cell-code">
                  <strong>{order.orderNumber}</strong>
                  <span>{new Date(order.createdAt).toLocaleString('vi-VN')}</span>
                  <span className="admin-order-channel">
                    {order.channel === 'COUNTER' ? 'Tại quầy' : 'Online'}
                    {order.createdByEmployeeName ? ` · NV: ${order.createdByEmployeeName}` : ''}
                  </span>
                </td>
                <td className="admin-order-cell-customer">
                  <strong>{order.recipientName} · {order.phone}</strong>
                  <span>{order.shippingAddress}</span>
                  {order.customerNote && <em>Ghi chú: {order.customerNote}</em>}
                </td>
                <td className="admin-order-cell-items">
                  {order.items.map((item) => (
                    <span key={`${order.id}-${item.variantId}`}>
                      {item.productName} ({item.color} · {item.storage}) × <b>{item.quantity}</b>
                    </span>
                  ))}
                </td>
                <td className="admin-order-cell-total">
                  <strong>{formatPrice(order.totalAmount)}</strong>
                  <span>{paymentMethodLabels[order.paymentMethod] || order.paymentMethod}</span>
                  {order.couponCode && (
                    <span className="admin-order-coupon">
                      {order.couponCode} (-{formatPrice(order.discountAmount)})
                    </span>
                  )}
                </td>
                <td className="admin-order-cell-status">
                  <span className={`order-status order-status--${order.status.toLowerCase()}`}>
                    {statusLabels[order.status] || order.status}
                  </span>
                  {options.length > 0 && (
                    <div className="admin-order-inline-action">
                      <select
                        aria-label={`Cập nhật trạng thái đơn ${order.orderNumber}`}
                        disabled={working}
                        value={selectedStatuses[order.id] || ''}
                        onChange={(event) => setSelectedStatuses((current) => ({
                          ...current,
                          [order.id]: event.target.value,
                        }))}
                      >
                        <option value="" disabled>Chọn trạng thái</option>
                        {options.map((status) => <option key={status} value={status}>{statusLabels[status]}</option>)}
                      </select>
                      <button
                        className="admin-order-confirm"
                        type="button"
                        disabled={working || !selectedStatuses[order.id]}
                        onClick={() => confirmStatus(order.id)}
                      >
                        Xác nhận
                      </button>
                    </div>
                  )}
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
