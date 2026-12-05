import { useEffect, useState } from 'react'
import { NavLink, useNavigate } from 'react-router-dom'
import apiClient from '../api/client'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { formatPrice } from '../utils/formatPrice'
import { readSavedPromotionCodes, writeSavedPromotionCodes } from './promotionStorage'

function discountLabel(promotion) {
  return promotion.discountType === 'PERCENTAGE'
    ? `Giảm ${promotion.discountValue}%`
    : `Giảm ${formatPrice(promotion.discountValue)}`
}

function PromotionCard({ promotion, saved, onToggleSave, onUse, showUseButton }) {
  return (
    <article className={`promotion-card${saved ? ' promotion-card--saved' : ''}`}>
      <div className="promotion-card-content">
        <p className="promotion-card-eyebrow">ƯU ĐÃI CỬA HÀNG</p>
        <h2>{promotion.name}</h2>
        <p className="promotion-card-discount">{discountLabel(promotion)}</p>
        {promotion.description && <p className="promotion-card-description">{promotion.description}</p>}
        <span className="promotion-code">{promotion.code}</span>
      </div>
      <dl className="promotion-card-details">
        <div><dt>Đơn tối thiểu</dt><dd>{formatPrice(promotion.minimumOrderAmount)}</dd></div>
        <div><dt>Hạn sử dụng</dt><dd>{new Date(`${promotion.endDate}T00:00:00`).toLocaleDateString('vi-VN')}</dd></div>
        <div>
          <dt>Lượt sử dụng còn lại</dt>
          <dd>{promotion.remainingUses == null ? 'Không giới hạn' : promotion.remainingUses}</dd>
        </div>
      </dl>
      <div className="promotion-card-actions">
        {showUseButton && (
          <button className="primary-button" type="button" onClick={() => onUse(promotion.code)}>
            Dùng mã →
          </button>
        )}
        <button
          className="promotion-save-button"
          type="button"
          aria-pressed={saved}
          onClick={() => onToggleSave(promotion.code)}
        >
          {saved ? 'Bỏ lưu' : 'Lưu mã'}
        </button>
      </div>
    </article>
  )
}

export default function PromotionsPage() {
  const { user } = useAuth()
  const { items } = useCart()
  const navigate = useNavigate()
  const [promotions, setPromotions] = useState([])
  const [savedCodes, setSavedCodes] = useState(() => readSavedPromotionCodes(user?.id))
  const [tab, setTab] = useState('public')
  const [loading, setLoading] = useState(Boolean(user))
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const userId = user?.id

  useEffect(() => {
    if (!userId) return undefined

    const controller = new AbortController()
    apiClient.get('/promotions/available', { signal: controller.signal })
      .then(({ data }) => setPromotions(data))
      .catch((requestError) => {
        if (!controller.signal.aborted) {
          setError(requestError.response?.data?.detail || 'Không thể tải ưu đãi lúc này.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })

    return () => controller.abort()
  }, [userId])

  function toggleSavedCode(code) {
    const nextCodes = savedCodes.includes(code)
      ? savedCodes.filter((savedCode) => savedCode !== code)
      : [...savedCodes, code]

    try {
      writeSavedPromotionCodes(userId, nextCodes)
      setSavedCodes(nextCodes)
      setNotice(nextCodes.includes(code) ? 'Đã lưu mã vào ưu đãi của bạn.' : 'Đã bỏ lưu mã ưu đãi.')
      setError('')
    } catch {
      setError('Không thể lưu mã ưu đãi trên thiết bị này.')
    }
  }

  function usePromotion(code) {
    if (items.length === 0) {
      navigate('/products')
      return
    }
    navigate(`/checkout?coupon=${encodeURIComponent(code)}`)
  }

  if (!user || user.role !== 'CUSTOMER') {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">ƯU ĐÃI PHONESTORE</p>
        <h1>Đăng nhập tài khoản khách hàng để xem ưu đãi</h1>
        <NavLink className="primary-button cart-continue" to="/login">Đăng nhập</NavLink>
      </section>
    )
  }

  const myPromotions = promotions.filter((promotion) => savedCodes.includes(promotion.code))
  const visiblePromotions = tab === 'public' ? promotions : myPromotions

  return (
    <section className="promotions-page">
      <p className="eyebrow">ƯU ĐÃI DÀNH CHO BẠN</p>
      <h1>Kho ưu đãi</h1>
      <div className="promotion-tabs" role="tablist" aria-label="Danh sách ưu đãi">
        <button
          className={tab === 'public' ? 'active' : ''}
          type="button"
          role="tab"
          aria-selected={tab === 'public'}
          onClick={() => setTab('public')}
        >
          Ưu đãi công khai
        </button>
        <button
          className={tab === 'mine' ? 'active' : ''}
          type="button"
          role="tab"
          aria-selected={tab === 'mine'}
          onClick={() => setTab('mine')}
        >
          Mã của tôi ({myPromotions.length})
        </button>
      </div>
      <p className="promotion-storage-note">
        Mã đã lưu chỉ được lưu trên thiết bị này, không đồng bộ giữa các thiết bị. Mã vẫn được kiểm tra điều kiện khi áp dụng.
      </p>
      {notice && <p className="profile-notice" role="status">{notice}</p>}
      {error && <p className="catalog-message catalog-message--error" role="alert">{error}</p>}
      {loading && <p className="catalog-message">Đang tải ưu đãi...</p>}
      {!loading && !error && visiblePromotions.length === 0 && (
        <div className="promotion-empty">
          <p>{tab === 'mine' ? 'Bạn chưa lưu mã ưu đãi nào.' : 'Hiện chưa có ưu đãi đang áp dụng.'}</p>
        </div>
      )}
      {!loading && !error && visiblePromotions.length > 0 && (
        <div className="promotion-grid">
          {visiblePromotions.map((promotion) => (
            <PromotionCard
              key={promotion.id}
              promotion={promotion}
              saved={savedCodes.includes(promotion.code)}
              onToggleSave={toggleSavedCode}
              onUse={usePromotion}
              showUseButton={tab === 'mine'}
            />
          ))}
        </div>
      )}
    </section>
  )
}
