import { useEffect, useMemo, useState } from 'react'
import { NavLink } from 'react-router-dom'
import apiClient from '../api/client'
import { useAuth } from '../auth/useAuth'
import { formatPrice } from '../utils/formatPrice'

const blankSaleItem = () => ({ variantId: '', quantity: 1 })
const blankReceiptItem = () => ({ variantId: '', quantity: 1, unitCost: '' })
const receiptStatusLabels = { DRAFT: 'Bản nháp', RECEIVED: 'Đã nhận hàng', CANCELLED: 'Đã hủy' }
const EMPTY_LIST = []

function requestError(error, fallback) {
  return error.response?.data?.detail || fallback
}

async function fetchStaffData(signal) {
  const [variants, receipts] = await Promise.all([
    apiClient.get('/staff/variants', { signal }),
    apiClient.get('/staff/purchase-receipts', { signal }),
  ])
  return { variants: variants.data, receipts: receipts.data }
}

function updateLine(setter, index, field, value) {
  setter((current) => current.map((line, lineIndex) => (
    lineIndex === index ? { ...line, [field]: value } : line
  )))
}

export default function StaffPage() {
  const { user } = useAuth()
  const [staffData, setStaffData] = useState(null)
  const [tab, setTab] = useState('sales')
  const [working, setWorking] = useState(false)
  const [loadError, setLoadError] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [customerQuery, setCustomerQuery] = useState('')
  const [customerResults, setCustomerResults] = useState([])
  const [selectedCustomer, setSelectedCustomer] = useState(null)
  const [lookupError, setLookupError] = useState('')
  const [sale, setSale] = useState({ recipientName: '', phone: '', paymentMethod: 'CASH' })
  const [saleItems, setSaleItems] = useState([blankSaleItem()])
  const [receiptItems, setReceiptItems] = useState([blankReceiptItem()])
  const [receiptQuery, setReceiptQuery] = useState('')
  const [receiptStatusFilter, setReceiptStatusFilter] = useState('ALL')

  const variants = staffData?.variants || EMPTY_LIST
  const receipts = staffData?.receipts || EMPTY_LIST
  const loading = staffData === null && !loadError

  async function reload(signal) {
    setStaffData(await fetchStaffData(signal))
  }

  useEffect(() => {
    if (!user || (user.role !== 'EMPLOYEE' && user.role !== 'ADMIN')) {
      return undefined
    }

    let active = true
    const controller = new AbortController()
    fetchStaffData(controller.signal)
      .then((data) => {
        if (active) {
          setStaffData(data)
          setLoadError('')
        }
      })
      .catch((err) => {
        if (active && !controller.signal.aborted) {
          setLoadError(requestError(err, 'Không thể tải dữ liệu nhân viên.'))
        }
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [user])

  useEffect(() => {
    const query = customerQuery.trim()
    if (query.length < 2 || !user || (user.role !== 'EMPLOYEE' && user.role !== 'ADMIN')) {
      return undefined
    }

    const controller = new AbortController()
    const timer = setTimeout(() => {
      apiClient.get('/staff/customers', { params: { query }, signal: controller.signal })
        .then(({ data }) => {
          setCustomerResults(data)
          setLookupError('')
        })
        .catch((lookupRequestError) => {
          if (!controller.signal.aborted) {
            setLookupError(requestError(lookupRequestError, 'Không tìm được khách hàng.'))
          }
        })
    }, 250)

    return () => {
      clearTimeout(timer)
      controller.abort()
    }
  }, [customerQuery, user])

  async function mutate(action, successMessage) {
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const result = await action()
      await reload()
      setNotice(typeof successMessage === 'function' ? successMessage(result) : successMessage)
    } catch (actionError) {
      setError(requestError(actionError, 'Không thể lưu giao dịch. Hãy kiểm tra thông tin và thử lại.'))
    } finally {
      setWorking(false)
    }
  }

  const saleTotal = useMemo(() => saleItems.reduce((total, item) => {
    const variant = variants.find((candidate) => candidate.id === Number(item.variantId))
    return total + (variant ? variant.price * Number(item.quantity || 0) : 0)
  }, 0), [saleItems, variants])

  const receiptTotal = useMemo(() => receiptItems.reduce((total, item) => (
    total + (Number(item.unitCost || 0) * Number(item.quantity || 0))
  ), 0), [receiptItems])

  const filteredReceipts = useMemo(() => {
    const keyword = receiptQuery.trim().toLowerCase()
    return receipts.filter((entry) => {
      if (receiptStatusFilter !== 'ALL' && entry.status !== receiptStatusFilter) return false
      if (!keyword) return true
      const matchHeader = [entry.receiptNumber, entry.receivedByName]
        .some((field) => field?.toLowerCase().includes(keyword))
      const matchItem = entry.items.some((line) => line.productName?.toLowerCase().includes(keyword))
      return matchHeader || matchItem
    })
  }, [receipts, receiptQuery, receiptStatusFilter])

  if (!user) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">NGHIỆP VỤ CỬA HÀNG</p>
        <h1>Đăng nhập để tiếp tục</h1>
        <NavLink className="primary-button cart-continue" to="/login">Đăng nhập</NavLink>
      </section>
    )
  }

  if (user.role !== 'EMPLOYEE' && user.role !== 'ADMIN') {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">NGHIỆP VỤ CỬA HÀNG</p>
        <h1>Bạn không có quyền truy cập</h1>
        <p>Chỉ nhân viên và quản trị viên mới sử dụng được trang này.</p>
        <NavLink className="text-link" to="/">Quay về cửa hàng</NavLink>
      </section>
    )
  }

  async function submitSale(event) {
    event.preventDefault()
    await mutate(async () => {
      const { data } = await apiClient.post('/staff/sales', {
        customerId: selectedCustomer?.id,
        recipientName: sale.recipientName,
        phone: sale.phone,
        paymentMethod: sale.paymentMethod,
        items: saleItems.map((item) => ({
          variantId: Number(item.variantId),
          quantity: Number(item.quantity),
        })),
      })
      setSale({ recipientName: '', phone: '', paymentMethod: 'CASH' })
      setSaleItems([blankSaleItem()])
      setSelectedCustomer(null)
      setCustomerQuery('')
      return data
    }, (data) => `Đã tạo hóa đơn ${data.orderNumber} · ${formatPrice(data.totalAmount)}.`)
  }

  async function submitReceipt(event) {
    event.preventDefault()
    await mutate(async () => {
      const { data } = await apiClient.post('/staff/purchase-receipts', {
        items: receiptItems.map((item) => ({
          variantId: Number(item.variantId),
          quantity: Number(item.quantity),
          unitCost: Number(item.unitCost),
        })),
      })
      setReceiptItems([blankReceiptItem()])
      return data
    }, (data) => `Đã tạo phiếu nhập nháp ${data.receiptNumber}. Chưa cộng tồn kho cho đến khi xác nhận nhận hàng.`)
  }

  async function updateReceiptStatus(receiptId, action) {
    const endpoint = action === 'receive' ? 'receive' : 'cancel'
    await mutate(
      () => apiClient.patch(`/staff/purchase-receipts/${receiptId}/${endpoint}`),
      action === 'receive' ? 'Đã nhận hàng và cập nhật tồn kho.' : 'Đã hủy phiếu nhập nháp.',
    )
  }

  function selectTab(nextTab) {
    setTab(nextTab)
    setError('')
    setNotice('')
  }

  return (
    <section className="admin-page">
      <div className="admin-heading">
        <div>
          <p className="eyebrow">PHONESTORE STAFF</p>
          <h1>Nghiệp vụ cửa hàng</h1>
          <p>Xin chào {user.fullName}, tạo hóa đơn bán hàng và quản lý phiếu nhập kho.</p>
        </div>
      </div>

      <nav className="admin-tabs" aria-label="Mục nghiệp vụ">
        <button className={tab === 'sales' ? 'active' : ''} type="button" onClick={() => selectTab('sales')}>
          Bán hàng tại quầy
        </button>
        <button className={tab === 'inventory' ? 'active' : ''} type="button" onClick={() => selectTab('inventory')}>
          Nhập kho &amp; Phiếu nhập ({receipts.length})
        </button>
      </nav>

      {(loadError || error) && <p className="admin-alert admin-alert--error" role="alert">{loadError || error}</p>}
      {notice && <p className="admin-alert admin-alert--success" role="status">{notice}</p>}
      {loading && <p className="catalog-message">Đang tải dữ liệu...</p>}

      {!loading && !loadError && tab === 'sales' && (
        <div className="admin-content">
          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div><h2>Bán hàng tại quầy</h2><p>Tồn kho giảm ngay sau khi tạo hóa đơn. Chọn khách có tài khoản hoặc để trống để bán cho khách lẻ.</p></div>
            </div>
            <form className="admin-content staff-transaction-form" onSubmit={submitSale}>
              <div className="admin-form-grid">
                <label>Tìm khách hàng (tên, email hoặc số điện thoại)
                  <input value={customerQuery} minLength={2} onChange={(event) => {
                    const value = event.target.value
                    setCustomerQuery(value)
                    if (value.trim().length < 2) {
                      setCustomerResults([])
                      setLookupError('')
                    }
                  }} placeholder="Nhập ít nhất 2 ký tự" />
                </label>
                <label>Phương thức thanh toán
                  <select value={sale.paymentMethod} onChange={(event) => setSale({ ...sale, paymentMethod: event.target.value })}>
                    <option value="CASH">Tiền mặt</option>
                    <option value="BANK_TRANSFER">Chuyển khoản</option>
                  </select>
                </label>
              </div>
              {lookupError && <p className="admin-alert admin-alert--error" role="alert">{lookupError}</p>}
              {customerResults.length > 0 && (
                <div className="staff-customer-results">
                  {customerResults.map((customer) => (
                    <button className="admin-search-chip" type="button" key={customer.id} onClick={() => {
                      setSelectedCustomer(customer)
                      setSale((current) => ({
                        ...current,
                        recipientName: customer.fullName,
                        phone: customer.phone || '',
                      }))
                      setCustomerResults([])
                    }}>
                      {customer.fullName} · {customer.email}{customer.phone ? ` · ${customer.phone}` : ''}
                    </button>
                  ))}
                </div>
              )}
              {selectedCustomer && (
                <div className="staff-selected-customer">
                  <span>Khách đã liên kết: <strong>{selectedCustomer.fullName}</strong> · {selectedCustomer.email}</span>
                  <button className="admin-secondary-button" type="button" onClick={() => setSelectedCustomer(null)}>Bỏ liên kết</button>
                </div>
              )}
              <div className="admin-form-grid">
                <label>Tên khách mua<input required maxLength={120} value={sale.recipientName} onChange={(event) => setSale({ ...sale, recipientName: event.target.value })} placeholder="Khách lẻ hoặc tên người nhận" /></label>
                <label>Số điện thoại<input required pattern="[0-9+\x28\x29 \x2D]{8,30}" maxLength={30} value={sale.phone} onChange={(event) => setSale({ ...sale, phone: event.target.value })} placeholder="Ví dụ: 0912345678" /></label>
              </div>
              <div className="admin-content staff-item-list">
                {saleItems.map((item, index) => {
                  const chosenVariant = variants.find((candidate) => candidate.id === Number(item.variantId))
                  const lineTotal = chosenVariant ? chosenVariant.price * Number(item.quantity || 0) : 0
                  return (
                    <div className="staff-item-row" key={`sale-${index}`}>
                      <label>Phiên bản
                        <select required value={item.variantId} onChange={(event) => updateLine(setSaleItems, index, 'variantId', event.target.value)}>
                          <option value="">Chọn điện thoại / phụ kiện</option>
                          {variants.map((variant) => (
                            <option key={variant.id} value={variant.id}>
                              {variant.productName} · {variant.color} · {variant.storage} · {formatPrice(variant.price)} · kho {variant.stock}
                            </option>
                          ))}
                        </select>
                      </label>
                      <label>Số lượng
                        <input type="number" min="1" max="99" required value={item.quantity} onChange={(event) => updateLine(setSaleItems, index, 'quantity', event.target.valueAsNumber || '')} />
                      </label>
                      <div className="staff-line-subtotal">
                        <span>Thành tiền</span>
                        <strong>{formatPrice(lineTotal)}</strong>
                      </div>
                      <button className="admin-secondary-button" type="button" disabled={saleItems.length === 1} onClick={() => setSaleItems((current) => current.filter((_, lineIndex) => lineIndex !== index))}>Bỏ dòng</button>
                    </div>
                  )
                })}
              </div>
              <div className="staff-summary-bar">
                <span>Tổng thanh toán ({saleItems.length} dòng)</span>
                <strong>{formatPrice(saleTotal)}</strong>
              </div>
              {variants.length === 0 && <p className="catalog-message">Chưa có phiên bản sản phẩm đang hoạt động.</p>}
              <div className="staff-form-actions">
                <button className="primary-button" type="submit" disabled={working || variants.length === 0}>Tạo hóa đơn</button>
                <button className="admin-secondary-button" type="button" onClick={() => setSaleItems((current) => [...current, blankSaleItem()])}>+ Thêm sản phẩm</button>
              </div>
            </form>
          </section>
        </div>
      )}

      {!loading && !loadError && tab === 'inventory' && (
        <div className="admin-content">
          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div><h2>Tạo phiếu nhập hàng</h2><p>Phiếu ở trạng thái nháp chưa làm tăng tồn kho cho đến khi xác nhận nhận hàng.</p></div>
            </div>
            <form className="admin-content staff-transaction-form" onSubmit={submitReceipt}>
              <div className="admin-content staff-item-list">
                {receiptItems.map((item, index) => {
                  const lineCost = Number(item.unitCost || 0) * Number(item.quantity || 0)
                  return (
                    <div className="staff-item-row" key={`receipt-${index}`}>
                      <label>Phiên bản
                        <select required value={item.variantId} onChange={(event) => updateLine(setReceiptItems, index, 'variantId', event.target.value)}>
                          <option value="">Chọn điện thoại / phụ kiện</option>
                          {variants.map((variant) => (
                            <option key={variant.id} value={variant.id}>
                              {variant.productName} · {variant.color} · {variant.storage} · SKU {variant.sku} · kho {variant.stock}
                            </option>
                          ))}
                        </select>
                      </label>
                      <label>Số lượng
                        <input type="number" min="1" max="9999" required value={item.quantity} onChange={(event) => updateLine(setReceiptItems, index, 'quantity', event.target.valueAsNumber || '')} />
                      </label>
                      <label>Giá nhập (₫)
                        <input type="number" min="0.01" step="0.01" required value={item.unitCost} onChange={(event) => updateLine(setReceiptItems, index, 'unitCost', event.target.value)} placeholder="VD: 15000000" />
                      </label>
                      <div className="staff-line-subtotal">
                        <span>Thành tiền</span>
                        <strong>{formatPrice(lineCost)}</strong>
                      </div>
                      <button className="admin-secondary-button" type="button" disabled={receiptItems.length === 1} onClick={() => setReceiptItems((current) => current.filter((_, lineIndex) => lineIndex !== index))}>Bỏ dòng</button>
                    </div>
                  )
                })}
              </div>
              <div className="staff-summary-bar">
                <span>Tổng giá trị phiếu nhập ({receiptItems.length} dòng)</span>
                <strong>{formatPrice(receiptTotal)}</strong>
              </div>
              <div className="staff-form-actions">
                <button className="primary-button" type="submit" disabled={working || variants.length === 0}>Tạo phiếu nhập nháp</button>
                <button className="admin-secondary-button" type="button" onClick={() => setReceiptItems((current) => [...current, blankReceiptItem()])}>+ Thêm sản phẩm</button>
              </div>
            </form>
          </section>

          <section className="admin-panel">
            <div className="admin-panel-heading">
              <div>
                <h2>Lịch sử phiếu nhập</h2>
                <p>{filteredReceipts.length} / {receipts.length} phiếu · chỉ xác nhận nhận hàng sau khi hàng đã về cửa hàng.</p>
              </div>
            </div>
            <div className="admin-toolbar">
              <div className="admin-search-box">
                <svg className="admin-search-icon" viewBox="0 0 24 24" aria-hidden="true">
                  <circle cx="10.8" cy="10.8" r="6.3" />
                  <path d="m15.4 15.4 4.2 4.2" />
                </svg>
                <input
                  type="search"
                  aria-label="Tìm phiếu nhập theo mã phiếu, nhân viên hoặc sản phẩm"
                  placeholder="Tìm mã phiếu, nhân viên hoặc tên sản phẩm..."
                  value={receiptQuery}
                  onChange={(event) => setReceiptQuery(event.target.value)}
                />
                {receiptQuery && (
                  <button type="button" className="admin-search-clear" aria-label="Xóa từ khóa" onClick={() => setReceiptQuery('')}>×</button>
                )}
              </div>
              <select
                aria-label="Lọc trạng thái phiếu nhập"
                value={receiptStatusFilter}
                onChange={(event) => setReceiptStatusFilter(event.target.value)}
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="DRAFT">Bản nháp</option>
                <option value="RECEIVED">Đã nhận hàng</option>
                <option value="CANCELLED">Đã hủy</option>
              </select>
              {(receiptQuery || receiptStatusFilter !== 'ALL') && (
                <button
                  type="button"
                  className="admin-toolbar-reset"
                  onClick={() => {
                    setReceiptQuery('')
                    setReceiptStatusFilter('ALL')
                  }}
                >
                  Xóa lọc
                </button>
              )}
            </div>

            {filteredReceipts.length > 0 ? (
              <div className="admin-table-wrap">
                <table className="admin-order-table">
                  <thead>
                    <tr>
                      <th>Mã phiếu</th>
                      <th>Chi tiết hàng nhập</th>
                      <th>Tổng tiền</th>
                      <th>Trạng thái</th>
                      <th>Thao tác</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredReceipts.map((entry) => (
                      <tr key={entry.id}>
                        <td className="admin-order-cell-code">
                          <strong>{entry.receiptNumber}</strong>
                          <span>{new Date(entry.createdAt).toLocaleString('vi-VN')}</span>
                          <span className="admin-order-channel">NV: {entry.receivedByName}</span>
                        </td>
                        <td className="admin-order-cell-items">
                          {entry.items.map((line) => (
                            <span key={`${entry.id}-${line.variantId}`}>
                              {line.productName} ({line.color} · {line.storage}) × <b>{line.quantity}</b> · {formatPrice(line.lineTotal)}
                            </span>
                          ))}
                        </td>
                        <td className="admin-order-cell-total">
                          <strong>{formatPrice(entry.totalAmount)}</strong>
                        </td>
                        <td className="admin-order-cell-status">
                          <span className={`staff-receipt-status staff-receipt-status--${entry.status.toLowerCase()}`}>
                            {receiptStatusLabels[entry.status] || entry.status}
                          </span>
                        </td>
                        <td className="admin-order-cell-status">
                          {entry.status === 'DRAFT' ? (
                            <div className="staff-table-actions">
                              <button className="staff-receive-button" type="button" disabled={working} onClick={() => updateReceiptStatus(entry.id, 'receive')}>Nhận hàng</button>
                              <button className="staff-cancel-button" type="button" disabled={working} onClick={() => updateReceiptStatus(entry.id, 'cancel')}>Hủy</button>
                            </div>
                          ) : (
                            <span className="staff-no-action">—</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="catalog-message">
                {receipts.length === 0 ? 'Chưa có phiếu nhập hàng.' : 'Không tìm thấy phiếu nhập phù hợp.'}
              </p>
            )}
          </section>
        </div>
      )}
    </section>
  )
}
