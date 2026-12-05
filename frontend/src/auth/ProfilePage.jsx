import { useEffect, useState } from 'react'
import { NavLink } from 'react-router-dom'
import apiClient from '../api/client'
import { useAuth } from './useAuth'

export default function ProfilePage() {
  const { user, updateUser } = useAuth()
  const userId = user?.id
  const [form, setForm] = useState({
    fullName: user?.fullName ?? '',
    phone: user?.phone ?? '',
    defaultShippingAddress: user?.defaultShippingAddress ?? '',
  })
  const [loading, setLoading] = useState(Boolean(user))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    if (!userId) return undefined
    const controller = new AbortController()
    apiClient.get('/customer/profile', { signal: controller.signal })
      .then(({ data }) => {
        setForm({
          fullName: data.fullName,
          phone: data.phone || '',
          defaultShippingAddress: data.defaultShippingAddress || '',
        })
        updateUser(data)
      })
      .catch((requestError) => {
        if (!controller.signal.aborted) {
          setError(requestError.response?.data?.detail || 'Không thể tải thông tin hồ sơ.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [userId, updateUser])

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setNotice('')
    try {
      const { data } = await apiClient.put('/customer/profile', form)
      updateUser(data)
      setForm({
        fullName: data.fullName,
        phone: data.phone || '',
        defaultShippingAddress: data.defaultShippingAddress || '',
      })
      setNotice('Đã lưu thông tin hồ sơ.')
    } catch (requestError) {
      setError(requestError.response?.data?.detail || 'Không thể lưu hồ sơ. Hãy kiểm tra số điện thoại.')
    } finally {
      setSaving(false)
    }
  }

  if (!user) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">HỒ SƠ CỦA TÔI</p>
        <h1>Đăng nhập để xem hồ sơ</h1>
        <NavLink className="primary-button cart-continue" to="/login">Đăng nhập</NavLink>
      </section>
    )
  }

  return (
    <section className="auth-page">
      <div className="auth-card">
        <p className="eyebrow">HỒ SƠ PHONESTORE</p>
        <h1>Thông tin cá nhân</h1>
        {loading
          ? <p className="catalog-message">Đang tải hồ sơ...</p>
          : (
            <form className="auth-form profile-form" onSubmit={submit}>
              <label>
                Họ và tên
                <input required maxLength={120} value={form.fullName} onChange={(event) => setForm({ ...form, fullName: event.target.value })} />
              </label>
              <label>
                Email
                <input type="email" value={user.email} disabled />
                <span className="field-hint">Email đăng nhập không thể sửa.</span>
              </label>
              <label>
                Số điện thoại
                <input type="tel" maxLength={30} pattern="([0-9+\x28\x29 \x2D]{8,30})?" value={form.phone} onChange={(event) => setForm({ ...form, phone: event.target.value })} placeholder="Ví dụ: 0901234567" />
              </label>
              <label>
                Địa chỉ giao hàng mặc định
                <textarea
                  autoComplete="street-address"
                  maxLength={500}
                  rows={3}
                  value={form.defaultShippingAddress}
                  onChange={(event) => setForm({ ...form, defaultShippingAddress: event.target.value })}
                  placeholder="Số nhà, đường, phường/xã, quận/huyện, tỉnh/thành phố"
                />
                <span className="field-hint">Địa chỉ này sẽ được điền sẵn khi bạn đặt hàng.</span>
              </label>
              {error && <p className="auth-error" role="alert">{error}</p>}
              {notice && <p className="profile-notice" role="status">{notice}</p>}
              <button className="primary-button auth-submit" type="submit" disabled={saving}>
                {saving ? 'Đang lưu...' : 'Lưu hồ sơ'}
              </button>
            </form>
          )}
      </div>
    </section>
  )
}
