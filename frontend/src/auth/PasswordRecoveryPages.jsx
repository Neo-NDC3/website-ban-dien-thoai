import { useState } from 'react'
import { NavLink, useSearchParams } from 'react-router-dom'
import apiClient from '../api/client'

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [submitting, setSubmitting] = useState(false)

  async function submit(event) {
    event.preventDefault()
    setError('')
    setNotice('')
    setSubmitting(true)

    try {
      const { data } = await apiClient.post('/auth/password-reset/request', { email }, {
        headers: { Authorization: null },
      })
      setNotice(data.message)
    } catch (requestError) {
      setError(requestError.response?.data?.detail || 'Không thể gửi yêu cầu. Vui lòng thử lại.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="auth-page">
      <div className="auth-card">
        <p className="eyebrow">KHÔI PHỤC TÀI KHOẢN</p>
        <h1>Quên mật khẩu?</h1>
        <p className="auth-intro">Nhập email đã đăng ký để nhận liên kết tạo mật khẩu mới.</p>
        <form className="auth-form" onSubmit={submit}>
          <label>
            Email
            <input
              autoComplete="email"
              type="email"
              required
              maxLength={254}
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </label>
          {error && <p className="auth-error" role="alert">{error}</p>}
          {notice && <p className="profile-notice" role="status">{notice}</p>}
          <button className="primary-button auth-submit" type="submit" disabled={submitting}>
            {submitting ? 'Đang gửi...' : 'Gửi liên kết đặt lại'}
          </button>
        </form>
        <p className="auth-switch"><NavLink to="/login">Quay lại đăng nhập</NavLink></p>
      </div>
    </section>
  )
}

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') || ''
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [error, setError] = useState('')
  const [completed, setCompleted] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  async function submit(event) {
    event.preventDefault()
    setError('')

    if (password !== confirmPassword) {
      setError('Mật khẩu nhập lại không khớp.')
      return
    }

    setSubmitting(true)
    try {
      await apiClient.post('/auth/password-reset/confirm', {
        token,
        newPassword: password,
      }, {
        headers: { Authorization: null },
      })
      setCompleted(true)
    } catch (requestError) {
      setError(requestError.response?.data?.detail || 'Liên kết không hợp lệ hoặc đã hết hạn.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="auth-page">
      <div className="auth-card">
        <p className="eyebrow">KHÔI PHỤC TÀI KHOẢN</p>
        <h1>Tạo mật khẩu mới</h1>
        <p className="auth-intro">Liên kết đặt lại chỉ sử dụng được một lần và hết hạn sau 15 phút.</p>
        {completed ? (
          <>
            <p className="profile-notice" role="status">Đặt lại mật khẩu thành công. Hãy đăng nhập bằng mật khẩu mới.</p>
            <p className="auth-switch"><NavLink to="/login">Đăng nhập</NavLink></p>
          </>
        ) : token ? (
          <form className="auth-form" onSubmit={submit}>
            <label>
              Mật khẩu mới
              <input
                autoComplete="new-password"
                type="password"
                required
                minLength={8}
                maxLength={72}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            </label>
            <label>
              Nhập lại mật khẩu
              <input
                autoComplete="new-password"
                type="password"
                required
                minLength={8}
                maxLength={72}
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
              />
            </label>
            {error && <p className="auth-error" role="alert">{error}</p>}
            <button className="primary-button auth-submit" type="submit" disabled={submitting}>
              {submitting ? 'Đang cập nhật...' : 'Đặt lại mật khẩu'}
            </button>
          </form>
        ) : (
          <>
            <p className="auth-error" role="alert">Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.</p>
            <p className="auth-switch"><NavLink to="/forgot-password">Yêu cầu liên kết mới</NavLink></p>
          </>
        )}
      </div>
    </section>
  )
}
