import { lazy, Suspense, useEffect, useRef, useState } from 'react'
import { BrowserRouter, NavLink, Route, Routes, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import apiClient from './api/client'
import { AuthProvider } from './auth/AuthProvider'
import { useAuth } from './auth/useAuth'
import { ForgotPasswordPage, ResetPasswordPage } from './auth/PasswordRecoveryPages'
import { CartProvider } from './cart/CartProvider'
import { useCart } from './cart/useCart'
import { buildCheckoutQuote, normalizeOrderAmount, quoteAmountsChanged } from './cart/checkoutQuote'
import ProfilePage from './auth/ProfilePage'
import PromotionsPage from './promotions/PromotionsPage'
import { readSavedPromotionCodes } from './promotions/promotionStorage'
import NotificationBell from './notifications/NotificationBell'
import { notifyNotificationsChanged, openSupportChat } from './notifications/notificationStore'
import SupportChatWidget from './support/SupportChatWidget'
import { formatPrice } from './utils/formatPrice'
import './App.css'

const AdminPage = lazy(() => import('./admin/AdminPage'))
const StaffPage = lazy(() => import('./staff/StaffPage'))

function StoreLayout({ apiStatus }) {
  const { user, logout } = useAuth()
  const { itemCount } = useCart()
  const location = useLocation()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const searchKeyword = searchParams.get('keyword') || ''
  const [searchQuery, setSearchQuery] = useState(searchKeyword)

  function submitSearch(event) {
    event.preventDefault()
    const keyword = searchQuery.trim()
    const catalogPath = location.pathname === '/accessories'
      ? '/accessories'
      : location.pathname === '/used-phones'
        ? '/used-phones'
        : '/products'
    navigate(keyword ? `${catalogPath}?keyword=${encodeURIComponent(keyword)}` : catalogPath)
  }

  return (
    <div className="app-shell">
      <header className="site-header">
        <div className="header-main">
          <NavLink className="brand" to="/" aria-label="PhoneStore trang chủ">
            <span className="brand-mark">P</span>
            <span>Phone<span className="brand-accent">Store</span></span>
          </NavLink>
          <form className="header-search" role="search" onSubmit={submitSearch}>
            <input
              aria-label="Tìm điện thoại hoặc phụ kiện"
              type="search"
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              placeholder="Tìm điện thoại, phụ kiện, thương hiệu..."
            />
            <button type="submit" aria-label="Tìm kiếm">
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <circle cx="10.8" cy="10.8" r="6.3" />
                <path d="m15.4 15.4 4.2 4.2" />
              </svg>
            </button>
          </form>
          <div className="header-actions">
            {user && (
              <NavLink className="account-user" to="/profile" aria-label={`Hồ sơ của ${user.fullName}`}>
                <span className="account-user-name">{user.fullName}</span>
              </NavLink>
            )}
            <NavLink className="header-cart" to="/cart" title="Giỏ hàng" aria-label={`Giỏ hàng${itemCount > 0 ? `, ${itemCount} sản phẩm` : ''}`}>
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <circle cx="9" cy="20" r="1.5" />
                <circle cx="18" cy="20" r="1.5" />
                <path d="M2.5 4h2.8l2.2 11h10.8l2-7.5H6.2" />
              </svg>
              {itemCount > 0 && <span className="header-cart-count">{itemCount}</span>}
            </NavLink>
            <NotificationBell key={user?.id || 'guest'} />
            {user ? (
              <button className="account-logout" type="button" onClick={logout}>
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M10 4H5v16h5" />
                  <path d="M14 8l4 4-4 4" />
                  <path d="M18 12H9" />
                </svg>
                <span>Đăng xuất</span>
              </button>
            ) : (
              <NavLink className="account-link" to="/login">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <circle cx="12" cy="8" r="3.5" />
                  <path d="M5 20a7 7 0 0 1 14 0" />
                </svg>
                <span>Đăng nhập</span>
              </NavLink>
            )}
          </div>
        </div>
        <nav className="main-nav" aria-label="Điều hướng chính">
          <NavLink to="/" end>Trang chủ</NavLink>
          <NavLink to="/products">Điện thoại</NavLink>
          <NavLink to="/used-phones">Điện thoại cũ</NavLink>
          <NavLink to="/accessories">Phụ kiện</NavLink>
          {user?.role === 'ADMIN'
            ? <>
                <NavLink to="/admin">Quản trị</NavLink>
                <NavLink to="/staff">Nghiệp vụ</NavLink>
                <NavLink to="/profile">Hồ sơ</NavLink>
              </>
            : <>
                {user?.role === 'CUSTOMER' && <NavLink to="/promotions">Ưu đãi</NavLink>}
                {user?.role === 'CUSTOMER' && <NavLink to="/orders">Lịch sử mua hàng</NavLink>}
                {user?.role === 'EMPLOYEE' && <NavLink to="/staff">Nghiệp vụ</NavLink>}
                {user && <NavLink to="/profile">Hồ sơ</NavLink>}
              </>}
        </nav>
      </header>

      <main>
        <Routes>
          <Route path="/" element={<HomePage apiStatus={apiStatus} />} />
          <Route path="/products" element={<CatalogPage key={`${location.pathname}${location.search}`} productType="PHONE" />} />
          <Route path="/used-phones" element={<CatalogPage key={`${location.pathname}${location.search}`} productType="USED_PHONE" />} />
          <Route path="/accessories" element={<CatalogPage key={`${location.pathname}${location.search}`} productType="ACCESSORY" />} />
          <Route path="/products/:id" element={<ProductDetailPage />} />
          <Route path="/cart" element={<CartPage />} />
          <Route path="/checkout" element={<CheckoutPage />} />
          <Route path="/promotions" element={<PromotionsPage />} />
          <Route path="/orders" element={<OrderHistoryPage />} />
          <Route path="/profile" element={<ProfilePage />} />
          <Route path="/admin" element={<Suspense fallback={<p className="catalog-message">Đang mở trang quản trị...</p>}><AdminPage /></Suspense>} />
          <Route path="/staff" element={<Suspense fallback={<p className="catalog-message">Đang mở nghiệp vụ cửa hàng...</p>}><StaffPage /></Suspense>} />
          <Route path="/policies" element={<PoliciesPage />} />
          <Route path="/login" element={<AuthPage mode="login" />} />
          <Route path="/register" element={<AuthPage mode="register" />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="*" element={<PlaceholderPage title="Không tìm thấy trang" />} />
        </Routes>
      </main>

      <footer className="site-footer">
        <div className="footer-main">
          <div className="footer-brand">
            <NavLink className="brand footer-logo" to="/" aria-label="PhoneStore trang chủ">
              <span className="brand-mark">P</span>
              <span>Phone<span className="brand-accent">Store</span></span>
            </NavLink>
            <p className="footer-description">
              Không gian mua sắm điện thoại &amp; phụ kiện chính hãng cùng hệ thống quản lý bán hàng toàn diện.
            </p>
            <div className="footer-badge">
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <rect x="3" y="5" width="18" height="14" rx="2.5" />
                <path d="M3 10h18" />
                <path d="M7 15h4" />
              </svg>
              <span>Hỗ trợ COD &amp; Thanh toán tại quầy</span>
            </div>
          </div>

          <div className="footer-column">
            <h3>KHÁM PHÁ</h3>
            <ul>
              <li><NavLink to="/products">Điện thoại chính hãng</NavLink></li>
              <li><NavLink to="/used-phones">Điện thoại cũ giá tốt</NavLink></li>
              <li><NavLink to="/accessories">Phụ kiện công nghệ</NavLink></li>
              <li><NavLink to="/products?sort=newest">Sản phẩm mới nhất</NavLink></li>
              <li><NavLink to="/promotions">Ưu đãi &amp; Mã giảm giá</NavLink></li>
            </ul>
          </div>

          <div className="footer-column">
            <h3>DỊCH VỤ KHÁCH HÀNG</h3>
            <ul>
              <li><NavLink to="/cart">Giỏ hàng &amp; Thanh toán</NavLink></li>
              <li><NavLink to="/orders">Lịch sử &amp; Theo dõi đơn</NavLink></li>
              <li><NavLink to="/profile">Hồ sơ thành viên</NavLink></li>
              <li><NavLink to={user ? '/profile' : '/login'}>{user ? 'Tài khoản của tôi' : 'Đăng nhập / Đăng ký'}</NavLink></li>
            </ul>
          </div>
        </div>

        <div className="footer-bottom">
          <span className="footer-copyright">
            © 2026 PhoneStore. Bản quyền đã được bảo hộ.
          </span>
          <div className="footer-bottom-links">
            <NavLink to="/policies#warranty">Chính sách bảo hành</NavLink>
            <NavLink to="/policies#promotions">Điều khoản ưu đãi</NavLink>
            <NavLink to="/policies#payment">Quy định thanh toán</NavLink>
          </div>
        </div>
      </footer>
      <SupportChatWidget key={user?.id || 'guest'} />
      <BackToTopButton />
    </div>
  )
}

function HomePage({ apiStatus }) {
  return (
    <>
      <section className="hero">
        <div className="hero-copy">
          <p className="eyebrow">CÔNG NGHỆ TRONG TẦM TAY</p>
          <h1>Chiếc điện thoại<br />tiếp theo <span>đang chờ bạn.</span></h1>
          <p className="hero-description">
            Khám phá những mẫu điện thoại chính hãng, chọn đúng phiên bản dành cho bạn.
          </p>
          <NavLink className="primary-button hero-cta" to="/products">Khám phá điện thoại</NavLink>
          <div className="trust-note">
            <span className="trust-icon" aria-hidden="true">✓</span>
            Sản phẩm chính hãng · Tư vấn tận tâm
          </div>
        </div>
        <div className="hero-art" aria-label="Hình minh họa điện thoại">
          <div className="art-glow" />
          <div className="phone phone--back">
            <div className="camera camera--one" />
            <div className="camera camera--two" />
            <div className="camera camera--three" />
          </div>
          <div className="phone phone--front">
            <div className="phone-screen">
              <span className="screen-orb screen-orb--one" />
              <span className="screen-orb screen-orb--two" />
              <span className="screen-shine" />
            </div>
            <div className="phone-island" />
          </div>
          <span className="art-spark art-spark--one" aria-hidden="true">✳</span>
          <span className="art-spark art-spark--two" aria-hidden="true">✧</span>
        </div>
        <div className="hero-bottom">
          <span>THIẾT BỊ PHÙ HỢP. TRẢI NGHIỆM ĐÁNG NHỚ.</span>
          <span>{apiStatus.detail}</span>
        </div>
      </section>
      {apiStatus.state === 'checking' && (
        <div className="cold-start-notice" role="status" aria-live="polite">
          <strong>Lưu ý:</strong> Máy chủ đang khởi động, lần tải dữ liệu đầu tiên có thể mất khoảng <strong>30–60 giây</strong>. Vui lòng đợi trong giây lát...
        </div>
      )}
      {apiStatus.state === 'disconnected' && (
        <div className="cold-start-notice cold-start-notice--error" role="alert">
          <strong>Không kết nối được máy chủ.</strong> Vui lòng kiểm tra backend trên Render hoặc bấm{' '}
          <button type="button" className="text-link" onClick={() => window.location.reload()}>
            Tải lại trang
          </button>.
        </div>
      )}
      <HomeRecommendations apiStatusState={apiStatus.state} />
      <HomeUsedPhoneRecommendations apiStatusState={apiStatus.state} />
      <HomeAccessoryRecommendations apiStatusState={apiStatus.state} />
      <HomeBuyingGuide />
    </>
  )
}

const quickSuggestionItems = [
  { label: 'iPhone', keyword: 'iPhone', path: '/products' },
  { label: 'Realme', keyword: 'Realme', path: '/products' },
  { label: 'Samsung', keyword: 'Samsung', path: '/products' },
  { label: 'Xiaomi', keyword: 'Xiaomi', path: '/products' },
  { label: 'Phụ kiện', keyword: '', path: '/accessories' },
]

const quickAccessorySuggestionItems = [
  { label: 'Ốp lưng', keyword: 'Ốp lưng', path: '/accessories' },
  { label: 'Tai nghe', keyword: 'Tai nghe', path: '/accessories' },
  { label: 'Sạc', keyword: 'Sạc', path: '/accessories' },
  { label: 'Cáp', keyword: 'Cáp', path: '/accessories' },
  { label: 'Anker', keyword: 'Anker', path: '/accessories' },
  { label: 'Baseus', keyword: 'Baseus', path: '/accessories' },
]

const HOME_CACHE_PREFIX = 'phonestore.home_carousel.v2.'
const HOME_CACHE_TTL_MS = 24 * 60 * 60 * 1000

function readHomeCarouselCache(productType) {
  try {
    const raw = window.localStorage.getItem(`${HOME_CACHE_PREFIX}${productType}`)
    const parsed = raw ? JSON.parse(raw) : null
    if (
      parsed
      && Array.isArray(parsed.products)
      && typeof parsed.updatedAt === 'number'
      && Date.now() - parsed.updatedAt < HOME_CACHE_TTL_MS
    ) {
      return { products: parsed.products, brands: Array.isArray(parsed.brands) ? parsed.brands : [] }
    }
  } catch {
    // Ignore storage errors
  }
  return null
}

function writeHomeCarouselCache(productType, products, brands) {
  try {
    window.localStorage.setItem(
      `${HOME_CACHE_PREFIX}${productType}`,
      JSON.stringify({ products, brands, updatedAt: Date.now() }),
    )
  } catch {
    // Ignore quota errors
  }
}

function HomeProductCarousel({
  productType,
  eyebrow,
  title,
  subtitle,
  viewAllPath,
  quickItems,
  loadingText,
  errorText,
  emptyText,
  showBrands = false,
  apiStatusState = 'checking',
}) {
  const apiReady = apiStatusState === 'connected'
  const initialCache = readHomeCarouselCache(productType)
  const [products, setProducts] = useState(() => initialCache?.products ?? [])
  const [brands, setBrands] = useState(() => initialCache?.brands ?? [])
  const [loading, setLoading] = useState(() => !initialCache)
  const [error, setError] = useState('')
  const [canScrollPrev, setCanScrollPrev] = useState(false)
  const [canScrollNext, setCanScrollNext] = useState(false)
  const trackRef = useRef(null)

  useEffect(() => {
    const controller = new AbortController()
    if (products.length === 0) setLoading(true)
    setError('')
    Promise.all([
      apiClient.get('/products', {
        params: { page: 0, size: 10, sort: 'newest', productType },
        signal: controller.signal,
      }),
      showBrands
        ? apiClient.get('/brands', { signal: controller.signal }).catch(() => ({ data: [] }))
        : Promise.resolve({ data: [] }),
    ])
      .then(([productsResult, brandsResult]) => {
        const nextProducts = productsResult.data.content || []
        const nextBrands = brandsResult.data || []
        setProducts(nextProducts)
        setBrands(nextBrands)
        setError('')
        writeHomeCarouselCache(productType, nextProducts, nextBrands)
      })
      .catch(() => {
        if (!controller.signal.aborted && !readHomeCarouselCache(productType) && apiStatusState !== 'checking') {
          setError(errorText)
        }
      })
      .finally(() => {
        if (!controller.signal.aborted && (apiStatusState !== 'checking' || readHomeCarouselCache(productType))) {
          setLoading(false)
        }
      })

    return () => controller.abort()
  }, [productType, showBrands, errorText, apiReady, apiStatusState])

  function syncCarouselControls() {
    const track = trackRef.current
    if (!track) return
    setCanScrollPrev(track.scrollLeft > 4)
    setCanScrollNext(track.scrollLeft + track.clientWidth < track.scrollWidth - 4)
  }

  useEffect(() => {
    syncCarouselControls()
    window.addEventListener('resize', syncCarouselControls)
    return () => window.removeEventListener('resize', syncCarouselControls)
  }, [products])

  function scrollCarousel(direction) {
    const track = trackRef.current
    if (!track) return
    const step = Math.max(track.clientWidth * 0.78, 260)
    track.scrollBy({ left: direction * step, behavior: 'smooth' })
  }

  return (
    <section className="recommendations">
      <div className="recommendation-heading">
        <div>
          <p className="eyebrow">{eyebrow}</p>
          <h2>{title}</h2>
          <p>{subtitle}</p>
        </div>
        <div className="recommendation-heading-actions">
          {products.length > 0 && (
            <div className="recommendation-arrows" aria-label={`Điều hướng ${title}`}>
              <button
                type="button"
                className="carousel-arrow"
                aria-label="Xem sản phẩm trước"
                disabled={!canScrollPrev}
                onClick={() => scrollCarousel(-1)}
              >
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 18-6-6 6-6" /></svg>
              </button>
              <button
                type="button"
                className="carousel-arrow"
                aria-label="Xem thêm sản phẩm"
                disabled={!canScrollNext}
                onClick={() => scrollCarousel(1)}
              >
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m9 18 6-6-6-6" /></svg>
              </button>
            </div>
          )}
          <NavLink className="text-link recommendation-all" to={viewAllPath}>Xem tất cả</NavLink>
        </div>
      </div>
      <div className="home-suggestion-strip" aria-label={`Gợi ý nhanh ${title}`}>
        {quickItems.map((item) => (
          <NavLink
            key={item.label}
            className="home-suggestion-chip"
            to={item.keyword ? `${item.path}?keyword=${encodeURIComponent(item.keyword)}` : item.path}
          >
            {item.label}
          </NavLink>
        ))}
        {showBrands && brands.slice(0, 6).map((brand) => (
          <NavLink
            key={brand.id}
            className="home-suggestion-chip home-suggestion-chip--brand"
            to={`/products?brandId=${brand.id}`}
          >
            {brand.name}
          </NavLink>
        ))}
      </div>
      {loading && <p className="catalog-message">{loadingText}</p>}
      {error && <p className="catalog-message catalog-message--error" role="alert">{error}</p>}
      {!loading && !error && products.length === 0 && (
        <p className="catalog-message">{emptyText}</p>
      )}
      {!error && products.length > 0 && (
        <div className="recommendation-carousel">
          <div
            ref={trackRef}
            className="recommendation-track"
            onScroll={syncCarouselControls}
          >
            {products.map((product) => <ProductCard key={product.id} product={product} />)}
          </div>
        </div>
      )}
    </section>
  )
}

function HomeRecommendations({ apiStatusState }) {
  return (
    <HomeProductCarousel
      productType="PHONE"
      eyebrow="PHONESTORE GỢI Ý"
      title="Gợi ý cho bạn"
      subtitle="10 mẫu điện thoại nổi bật hàng đầu tại cửa hàng · bấm mũi tên để trượt sang xem thêm."
      viewAllPath="/products"
      quickItems={quickSuggestionItems}
      loadingText="Đang tải gợi ý điện thoại..."
      errorText="Không tải được gợi ý điện thoại. Vui lòng kiểm tra kết nối."
      emptyText="Chưa có điện thoại để gợi ý. Hãy thêm sản phẩm trong trang Quản trị."
      showBrands
      apiStatusState={apiStatusState}
    />
  )
}

const quickUsedPhoneSuggestionItems = [
  { label: 'iPhone cũ', keyword: 'iPhone', path: '/used-phones' },
  { label: 'Samsung cũ', keyword: 'Samsung', path: '/used-phones' },
  { label: 'Xiaomi cũ', keyword: 'Xiaomi', path: '/used-phones' },
  { label: 'Realme cũ', keyword: 'Realme', path: '/used-phones' },
]

function HomeUsedPhoneRecommendations({ apiStatusState }) {
  return (
    <HomeProductCarousel
      productType="USED_PHONE"
      eyebrow="TIẾT KIỆM · CHẤT LƯỢNG"
      title="Điện thoại cũ gợi ý"
      subtitle="10 mẫu điện thoại cũ đã kiểm tra kỹ lưỡng · bấm mũi tên để trượt sang xem thêm."
      viewAllPath="/used-phones"
      quickItems={quickUsedPhoneSuggestionItems}
      loadingText="Đang tải gợi ý điện thoại cũ..."
      errorText="Không tải được gợi ý điện thoại cũ. Vui lòng kiểm tra kết nối."
      emptyText="Chưa có điện thoại cũ để gợi ý. Hãy thêm sản phẩm loại Điện thoại cũ trong trang Quản trị."
      apiStatusState={apiStatusState}
    />
  )
}

function HomeAccessoryRecommendations({ apiStatusState }) {
  return (
    <HomeProductCarousel
      productType="ACCESSORY"
      eyebrow="PHỤ KIỆN ĐỀ XUẤT"
      title="Phụ kiện gợi ý"
      subtitle="10 mẫu phụ kiện nổi bật đi kèm điện thoại · bấm mũi tên để trượt sang xem thêm."
      viewAllPath="/accessories"
      quickItems={quickAccessorySuggestionItems}
      loadingText="Đang tải gợi ý phụ kiện..."
      errorText="Không tải được gợi ý phụ kiện. Vui lòng kiểm tra kết nối."
      emptyText="Chưa có phụ kiện để gợi ý. Hãy thêm phụ kiện trong trang Quản trị."
      apiStatusState={apiStatusState}
    />
  )
}

function HomeBuyingGuide() {
  return (
    <section className="home-info" aria-label="Hướng dẫn mua điện thoại và giới thiệu PhoneStore">
      <article className="buying-guide">
        <p className="eyebrow">CHỌN ĐIỆN THOẠI PHÙ HỢP</p>
        <h2>Mua đúng chiếc máy hợp với nhu cầu của bạn</h2>
        <p className="buying-guide-intro">
          Điện thoại có nhiều lựa chọn từ phổ thông đến cao cấp. Hãy bắt đầu với ngân sách và cách bạn thường sử dụng máy,
          rồi cân nhắc những yếu tố quan trọng như pin, camera, hiệu năng và dung lượng lưu trữ.
        </p>
        <div className="buying-guide-tips">
          <div>
            <strong>01 <span>Xác định nhu cầu</span></strong>
            <p>Chọn tính năng phù hợp với công việc, học tập, chụp ảnh hay giải trí hằng ngày.</p>
          </div>
          <div>
            <strong>02 <span>Chọn phiên bản</span></strong>
            <p>So sánh màu sắc, dung lượng và giá để tìm phiên bản vừa ý.</p>
          </div>
          <div>
            <strong>03 <span>Kiểm tra thông tin</span></strong>
            <p>Xem giá và tình trạng hàng của sản phẩm trước khi thêm vào giỏ.</p>
          </div>
        </div>
      </article>
      <aside className="store-intro">
        <p className="eyebrow">VỀ PHONESTORE</p>
        <h3>Mua sắm đơn giản, chọn lựa rõ ràng</h3>
        <p>
          PhoneStore giúp bạn xem các mẫu điện thoại, chọn màu và dung lượng phù hợp, rồi đặt hàng trực tuyến với hình thức thanh toán COD.
        </p>
        <NavLink className="primary-button" to="/products">Khám phá điện thoại</NavLink>
      </aside>
    </section>
  )
}

function ProductCard({ product }) {
  const { user } = useAuth()
  const { addItem, items: cartItems } = useCart()
  const navigate = useNavigate()
  const [justAdded, setJustAdded] = useState(false)
  const [cartNotice, setCartNotice] = useState('')
  const [imageRetry, setImageRetry] = useState(0)
  const [imageFailed, setImageFailed] = useState(false)

  const activeVariants = product.variants.filter((variant) => variant.active !== false)
  const defaultVariant = activeVariants.find((variant) => variant.stock > 0) || activeVariants[0] || product.variants[0]
  const imageUrl = defaultVariant?.imageUrl || product.imageUrl
  const resolvedImageUrl = imageUrl && imageRetry > 0 && imageUrl.startsWith('/api/')
    ? `${imageUrl}${imageUrl.includes('?') ? '&' : '?'}retry=${imageRetry}`
    : imageUrl

  useEffect(() => {
    if (!imageFailed || !imageUrl || !imageUrl.startsWith('/api/') || imageRetry >= 6) return
    const timer = window.setTimeout(() => {
      setImageFailed(false)
      setImageRetry((count) => count + 1)
    }, 8000)
    return () => window.clearTimeout(timer)
  }, [imageFailed, imageRetry, imageUrl])
  const totalStock = activeVariants.reduce((sum, variant) => sum + (variant.stock ?? 0), 0)
  const inStock = totalStock > 0 && Boolean(defaultVariant && defaultVariant.stock > 0)
  const inCartQuantity = defaultVariant
    ? (cartItems.find((item) => item.variantId === defaultVariant.id)?.quantity ?? 0)
    : 0
  const remainingStock = defaultVariant ? Math.max(0, defaultVariant.stock - inCartQuantity) : 0
  const badgeLabel = product.productType === 'USED_PHONE'
    ? 'Điện thoại cũ'
    : (product.category?.name || product.brand?.name)

  function handleAddToCart() {
    if (!inStock || !defaultVariant) return
    if (remainingStock <= 0) {
      setCartNotice(`Đã đạt số lượng tồn kho tối đa (${defaultVariant.stock} sp) trong giỏ.`)
      return
    }
    try {
      addItem(product, defaultVariant, 1)
      setCartNotice('')
      setJustAdded(true)
      window.setTimeout(() => setJustAdded(false), 1500)
    } catch (err) {
      setCartNotice(err.message || 'Không thể thêm vào giỏ.')
    }
  }

  function handleBuyNow() {
    if (!inStock || !defaultVariant) return
    if (user && user.role !== 'CUSTOMER') {
      setCartNotice('Đặt hàng online chỉ dành cho tài khoản Khách hàng.')
      return
    }
    if (remainingStock <= 0) {
      navigate('/checkout')
      return
    }
    try {
      addItem(product, defaultVariant, 1)
      setCartNotice('')
      navigate('/checkout')
    } catch (err) {
      setCartNotice(err.message || 'Không thể mua ngay.')
    }
  }

  return (
    <article className="product-card">
      <NavLink className="product-card-image" to={`/products/${product.id}`} aria-label={`Xem ${product.name}`}>
        {resolvedImageUrl
          ? (
            <img
              src={resolvedImageUrl}
              alt={product.name}
              loading="lazy"
              onError={() => {
                if (imageUrl && imageUrl.startsWith('/api/') && imageRetry < 6) {
                  setImageFailed(true)
                }
              }}
            />
          )
          : <span className="product-image-placeholder" aria-hidden="true">P</span>}
        {badgeLabel && <span className="product-card-badge">{badgeLabel}</span>}
      </NavLink>

      <div className="product-card-copy">
        <h2>
          <NavLink to={`/products/${product.id}`}>{product.name}</NavLink>
        </h2>
        <p className="product-card-subtitle">
          {product.brand.name}{product.model ? ` · ${product.model}` : ''}
        </p>

        <div className="product-card-rating">
          <StarRatingDisplay rating={product.averageRating || 0} />
          <span>
            {Number(product.reviewCount || 0) > 0
              ? `${Number(product.averageRating).toFixed(1)} (${product.reviewCount})`
              : 'Chưa có đánh giá'}
          </span>
        </div>

        <div className="product-card-price-row">
          <strong>{formatPrice(product.startingPrice)}</strong>
        </div>

        <div className="product-card-meta">
          <span className={`product-stock-dot${inStock ? ' is-in-stock' : ' is-out-of-stock'}`}>
            <i aria-hidden="true" />
            {inStock ? `Còn hàng (${totalStock} sp)` : 'Tạm hết hàng'}
          </span>
          <span className="product-variant-tag">{product.variants.length} phiên bản</span>
        </div>

        {cartNotice && <p className="product-card-notice" role="alert">{cartNotice}</p>}

        <div className="product-card-actions">
          <button
            type="button"
            className="product-card-buy-now"
            disabled={!inStock}
            onClick={handleBuyNow}
          >
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M13 2 4 14h7l-1 8 9-12h-7l1-8Z" />
            </svg>
            <span>{inStock ? 'Mua ngay' : 'Tạm hết hàng'}</span>
          </button>
          <button
            type="button"
            className="product-card-add-cart"
            disabled={!inStock}
            onClick={handleAddToCart}
          >
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M5.5 8h13l-1 12h-11l-1-12Z" />
              <path d="M9 8V6a3 3 0 0 1 6 0v2" />
            </svg>
            <span>{justAdded ? 'Đã thêm ✓' : 'Thêm vào giỏ'}</span>
          </button>
        </div>
      </div>
    </article>
  )
}

function PlaceholderPage({ title }) {
  return (
    <section className="placeholder-page">
      <p className="eyebrow">PHONESTORE</p>
      <h1>{title}</h1>
      <p>Tính năng này sẽ được triển khai ở giai đoạn tiếp theo.</p>
      <NavLink className="text-link" to="/">Quay về trang chủ</NavLink>
    </section>
  )
}

function CatalogPage({ productType }) {
  const [searchParams] = useSearchParams()
  const initialKeyword = searchParams.get('keyword') || ''
  const initialBrandId = searchParams.get('brandId') || ''
  const initialCategoryId = searchParams.get('categoryId') || ''
  const initialSort = searchParams.get('sort') || 'newest'
  const [products, setProducts] = useState([])
  const [brands, setBrands] = useState([])
  const [categories, setCategories] = useState([])
  const [filters, setFilters] = useState(() => ({
    keyword: initialKeyword,
    brandId: initialBrandId,
    categoryId: initialCategoryId,
    minPrice: '',
    maxPrice: '',
    sort: initialSort,
  }))
  const [draftFilters, setDraftFilters] = useState(() => ({
    keyword: initialKeyword,
    brandId: initialBrandId,
    categoryId: initialCategoryId,
    minPrice: '',
    maxPrice: '',
    sort: initialSort,
  }))
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [filterError, setFilterError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      apiClient.get('/brands', { signal: controller.signal }),
      apiClient.get('/categories', { signal: controller.signal }),
    ])
      .then(([brandResult, categoryResult]) => {
        setBrands(brandResult.data)
        setCategories(categoryResult.data)
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setFilterError('Không tải được bộ lọc thương hiệu và danh mục.')
        }
      })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    const params = {
      page,
      size: 12,
      sort: filters.sort,
      productType,
      keyword: filters.keyword || undefined,
      brandId: filters.brandId || undefined,
      categoryId: filters.categoryId || undefined,
      minPrice: filters.minPrice || undefined,
      maxPrice: filters.maxPrice || undefined,
    }

    apiClient.get('/products', { params, signal: controller.signal })
      .then(({ data }) => {
        setProducts(data.content)
        setTotalPages(data.totalPages)
        setTotalElements(data.totalElements ?? data.content.length)
        setError('')
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setProducts([])
          setTotalElements(0)
          setError('Không tải được sản phẩm. Hãy kiểm tra kết nối backend và cơ sở dữ liệu.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })

    return () => controller.abort()
  }, [filters, page, productType])

  function updateDraftFilter(event) {
    setDraftFilters((current) => ({ ...current, [event.target.name]: event.target.value }))
  }

  function updateInstantFilter(event) {
    const { name, value } = event.target
    const nextDraft = { ...draftFilters, [name]: value, keyword: draftFilters.keyword.trim() }
    setDraftFilters(nextDraft)
    setFilters(nextDraft)
    setPage(0)
    setLoading(true)
    setError('')
  }

  function applyFilters(event) {
    event.preventDefault()
    const nextFilters = { ...draftFilters, keyword: draftFilters.keyword.trim() }
    setDraftFilters(nextFilters)
    setFilters(nextFilters)
    setPage(0)
    setLoading(true)
    setError('')
  }

  function resetFilters() {
    const cleared = {
      keyword: '',
      brandId: '',
      categoryId: '',
      minPrice: '',
      maxPrice: '',
      sort: 'newest',
    }
    setDraftFilters(cleared)
    setFilters(cleared)
    setPage(0)
    setLoading(true)
    setError('')
  }

  const hasActiveFilters = Boolean(
    filters.keyword || filters.brandId || filters.categoryId || filters.minPrice || filters.maxPrice || filters.sort !== 'newest'
    || draftFilters.keyword || draftFilters.brandId || draftFilters.categoryId || draftFilters.minPrice || draftFilters.maxPrice || draftFilters.sort !== 'newest',
  )

  function goToPage(nextPage) {
    if (nextPage === page || nextPage < 0 || nextPage >= totalPages || loading) return
    setLoading(true)
    setPage(nextPage)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const pageItems = buildPaginationItems(page, totalPages)

  return (
    <section className="catalog-page">
      <div className="catalog-heading">
        <div>
          <p className="eyebrow">CỬA HÀNG PHONESTORE</p>
          <h1>{productType === 'ACCESSORY' ? 'Phụ kiện' : productType === 'USED_PHONE' ? 'Điện thoại cũ' : 'Điện thoại'}</h1>
          <p>{productType === 'ACCESSORY'
            ? 'Chọn sạc, tai nghe và phụ kiện phù hợp với thiết bị của bạn.'
            : productType === 'USED_PHONE'
              ? 'Chọn điện thoại cũ chất lượng, đã kiểm tra kỹ lưỡng và bảo hành rõ ràng.'
              : 'Chọn thiết bị phù hợp với phong cách và nhu cầu của bạn.'}</p>
        </div>
        {!loading && !error && (
          <p className="catalog-result-count">
            Tìm thấy <strong>{totalElements}</strong> sản phẩm
          </p>
        )}
      </div>

      <div className="catalog-layout">
        <aside className="filter-panel">
          <div className="filter-panel-header">
            <h2>Bộ lọc</h2>
            {hasActiveFilters && (
              <button type="button" className="filter-reset-button" onClick={resetFilters}>
                Xóa bộ lọc
              </button>
            )}
          </div>
          {filterError && <p className="filter-error" role="alert">{filterError}</p>}
          <form className="catalog-filter-form" onSubmit={applyFilters}>
            <label>
              Tìm kiếm
              <input name="keyword" value={draftFilters.keyword} onChange={updateDraftFilter} placeholder="Tên hoặc thương hiệu" />
            </label>
            <label>
              Thương hiệu
              <select name="brandId" value={draftFilters.brandId} onChange={updateInstantFilter}>
                <option value="">Tất cả thương hiệu</option>
                {brands.map((brand) => <option key={brand.id} value={brand.id}>{brand.name}</option>)}
              </select>
            </label>
            <label>
              Danh mục
              <select name="categoryId" value={draftFilters.categoryId} onChange={updateInstantFilter}>
                <option value="">Tất cả danh mục</option>
                {categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
              </select>
            </label>
            <label className="sort-control">
              Sắp xếp
              <select name="sort" value={draftFilters.sort} onChange={updateInstantFilter}>
                <option value="newest">Mới nhất</option>
                <option value="price-asc">Giá tăng dần</option>
                <option value="price-desc">Giá giảm dần</option>
                <option value="name-asc">Tên A–Z</option>
              </select>
            </label>
            <div className="price-filter">
              <span>Khoảng giá (₫)</span>
              <div>
                <input aria-label="Giá thấp nhất" name="minPrice" type="number" min="0" value={draftFilters.minPrice} onChange={updateDraftFilter} placeholder="Từ" />
                <input aria-label="Giá cao nhất" name="maxPrice" type="number" min="0" value={draftFilters.maxPrice} onChange={updateDraftFilter} placeholder="Đến" />
              </div>
            </div>
            <button className="primary-button catalog-search-button" type="submit" disabled={loading}>
              {loading ? 'Đang tìm...' : 'Tìm kiếm'}
            </button>
            <p className="filter-submit-hint">Thương hiệu, danh mục và sắp xếp áp dụng ngay; từ khóa và khoảng giá bấm Tìm kiếm.</p>
          </form>
        </aside>

        <div className="catalog-results">
          {error && <p className="catalog-message catalog-message--error" role="alert">{error}</p>}
          {loading && (
            <p className="catalog-message">
              Đang tải sản phẩm... (lần tải đầu tiên có thể mất khoảng 30–60 giây để khởi động máy chủ)
            </p>
          )}
          {!loading && !error && products.length === 0 && (
            <p className="catalog-message">Chưa có sản phẩm phù hợp. Hãy thử thay đổi bộ lọc.</p>
          )}
          <div className="product-grid">
            {products.map((product) => <ProductCard key={product.id} product={product} />)}
          </div>
          {!loading && !error && products.length > 0 && totalPages >= 1 && (
            <nav className="pagination" aria-label="Phân trang sản phẩm">
              <button
                type="button"
                className="pagination-nav"
                disabled={page === 0 || loading}
                onClick={() => goToPage(page - 1)}
              >
                Trước
              </button>
              <div className="pagination-pages">
                {pageItems.map((item, index) => (
                  item === 'ellipsis' ? (
                    <span key={`ellipsis-${index}`} className="pagination-ellipsis" aria-hidden="true">…</span>
                  ) : (
                    <button
                      key={item}
                      type="button"
                      className={`pagination-page${item === page ? ' is-active' : ''}`}
                      aria-current={item === page ? 'page' : undefined}
                      disabled={loading}
                      onClick={() => goToPage(item)}
                    >
                      {item + 1}
                    </button>
                  )
                ))}
              </div>
              <button
                type="button"
                className="pagination-nav"
                disabled={page + 1 >= totalPages || loading}
                onClick={() => goToPage(page + 1)}
              >
                Sau
              </button>
            </nav>
          )}
        </div>
      </div>
    </section>
  )
}

function buildPaginationItems(currentPage, totalPages) {
  if (totalPages <= 0) return []
  if (totalPages <= 7) {
    return Array.from({ length: totalPages }, (_, index) => index)
  }
  const items = [0]
  const start = Math.max(1, currentPage - 1)
  const end = Math.min(totalPages - 2, currentPage + 1)
  if (start > 1) items.push('ellipsis')
  for (let index = start; index <= end; index += 1) {
    items.push(index)
  }
  if (end < totalPages - 2) items.push('ellipsis')
  items.push(totalPages - 1)
  return items
}

function ProductDetailPage() {
  const { id } = useParams()
  const { addItem, items: cartItems } = useCart()
  const navigate = useNavigate()
  const [product, setProduct] = useState(null)
  const [selectedVariantId, setSelectedVariantId] = useState('')
  const [loadedProductId, setLoadedProductId] = useState(null)
  const [error, setError] = useState('')
  const [addedToCart, setAddedToCart] = useState(false)
  const [quantity, setQuantity] = useState(1)
  const [relatedProducts, setRelatedProducts] = useState([])
  const [reviewSummary, setReviewSummary] = useState({
    averageRating: 0,
    totalReviews: 0,
    ratingCounts: { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 },
    reviews: [],
  })
  const [loadedReviewsProductId, setLoadedReviewsProductId] = useState(null)
  const [reviewsError, setReviewsError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    apiClient.get(`/products/${id}`, { signal: controller.signal })
      .then(({ data }) => {
        setProduct(data)
        setLoadedProductId(id)
        setSelectedVariantId(data.variants[0]?.id ?? '')
        setQuantity(1)
        setAddedToCart(false)
        setError('')
      })
      .catch(() => {
        if (!controller.signal.aborted) setError('Không tải được thông tin sản phẩm.')
      })

    return () => controller.abort()
  }, [id])

  useEffect(() => {
    const controller = new AbortController()
    apiClient.get(`/products/${id}/reviews`, { signal: controller.signal })
      .then(({ data }) => {
        setReviewSummary({
          averageRating: Number(data?.averageRating || 0),
          totalReviews: Number(data?.totalReviews || 0),
          ratingCounts: data?.ratingCounts || { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 },
          reviews: Array.isArray(data?.reviews) ? data.reviews : [],
        })
        setLoadedReviewsProductId(id)
        setReviewsError('')
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setReviewsError('Không tải được đánh giá sản phẩm.')
          setLoadedReviewsProductId(id)
        }
      })

    return () => controller.abort()
  }, [id])

  useEffect(() => {
    if (!product?.id) return
    const controller = new AbortController()
    apiClient.get('/products', {
      params: {
        page: 0,
        size: 4,
        sort: 'newest',
        productType: product.productType,
        brandId: product.brand?.id || undefined,
      },
      signal: controller.signal,
    })
      .then(({ data }) => {
        const filtered = (data.content || []).filter((item) => item.id !== product.id).slice(0, 3)
        setRelatedProducts(filtered)
      })
      .catch(() => {
        if (!controller.signal.aborted) setRelatedProducts([])
      })
    return () => controller.abort()
  }, [product?.id, product?.productType, product?.brand?.id])

  const selectedVariant = product?.variants.find((variant) => variant.id === Number(selectedVariantId))
  const imageUrl = selectedVariant?.imageUrl || product?.imageUrl
  const colorOptionLabel = product?.productType === 'ACCESSORY' ? 'Màu sắc / lựa chọn' : 'Màu sắc'
  const colorOptions = product ? [...new Set(product.variants.map((variant) => variant.color))] : []
  const storageOptions = product?.variants.filter((variant) => variant.color === selectedVariant?.color) ?? []
  const cartQuantity = cartItems.find((item) => item.variantId === selectedVariant?.id)?.quantity ?? 0
  const maxAddQuantity = selectedVariant
    ? Math.max(0, Math.min(99 - cartQuantity, selectedVariant.stock - cartQuantity))
    : 0
  const loading = loadedProductId !== id && !error
  const reviewsLoading = loadedReviewsProductId !== id && !reviewsError

  if (loading) return <p className="catalog-message detail-message">Đang tải sản phẩm...</p>
  if (error || !product) {
    return (
      <section className="placeholder-page">
        <p className="catalog-message catalog-message--error" role="alert">{error || 'Không tìm thấy sản phẩm.'}</p>
        <NavLink className="text-link" to="/products">Quay lại danh sách</NavLink>
      </section>
    )
  }

  const catalogBasePath = product.productType === 'ACCESSORY'
    ? '/accessories'
    : product.productType === 'USED_PHONE'
      ? '/used-phones'
      : '/products'
  const catalogLabel = product.productType === 'ACCESSORY'
    ? 'Phụ kiện'
    : product.productType === 'USED_PHONE'
      ? 'Điện thoại cũ'
      : 'Điện thoại'

  return (
    <section className="product-detail">
      <nav className="breadcrumb" aria-label="Đường dẫn trang">
        <NavLink to="/">Trang chủ</NavLink>
        <span aria-hidden="true">/</span>
        <NavLink to={catalogBasePath}>{catalogLabel}</NavLink>
        {product.brand?.name && (
          <>
            <span aria-hidden="true">/</span>
            <NavLink to={`${catalogBasePath}?brandId=${product.brand.id}`}>{product.brand.name}</NavLink>
          </>
        )}
        <span aria-hidden="true">/</span>
        <span className="breadcrumb-current">{product.name}</span>
      </nav>
      <div className="detail-layout">
        <div className="detail-image">
          {imageUrl
            ? <img src={imageUrl} alt={product.name} />
            : <span className="product-image-placeholder" aria-hidden="true">P</span>}
          <span className="detail-image-caption">PHONESTORE · CHÍNH HÃNG</span>
        </div>
        <div className="detail-copy">
          <div className="detail-labels">
            <span className="detail-brand-label">{product.brand.name}</span>
            <span className="detail-category-label">{product.category.name}</span>
          </div>
          <h1>{product.name}</h1>
          <a className="detail-rating-anchor" href="#product-reviews">
            <StarRatingDisplay rating={reviewSummary.averageRating} />
            <span>
              {reviewSummary.totalReviews > 0
                ? `${reviewSummary.averageRating.toFixed(1)} · ${reviewSummary.totalReviews} đánh giá`
                : 'Chưa có đánh giá'}
            </span>
          </a>
          {product.model && <p className="detail-model">Model: {product.model}</p>}
          <div className={`detail-stock-badge${selectedVariant?.stock > 0 ? '' : ' detail-stock-badge--empty'}`}>
            <span aria-hidden="true" />
            {selectedVariant?.stock > 0 ? `Còn ${selectedVariant.stock} sản phẩm` : 'Tạm hết hàng'}
          </div>

          <div className="detail-price-box">
            <span>Giá bán</span>
            <strong>{formatPrice(selectedVariant?.price ?? product.startingPrice)}</strong>
          </div>

          {colorOptions.length > 0 && (
            <div className="detail-option-group">
              <div className="detail-option-heading">
                <span>Chọn {colorOptionLabel.toLowerCase()}</span>
                <strong>{selectedVariant?.color}</strong>
              </div>
              <div className="detail-option-list" role="group" aria-label={`Chọn ${colorOptionLabel.toLowerCase()}`}>
                {colorOptions.map((color) => (
                  <button
                    className={selectedVariant?.color === color ? 'selected' : ''}
                    key={color}
                    type="button"
                    aria-pressed={selectedVariant?.color === color}
                    onClick={() => {
                      const nextVariant = product.variants.find(
                        (variant) => variant.color === color && variant.storage === selectedVariant?.storage,
                      ) || product.variants.find((variant) => variant.color === color)
                      setSelectedVariantId(nextVariant?.id ?? '')
                      setQuantity(1)
                      setAddedToCart(false)
                    }}
                  >
                    {color}
                  </button>
                ))}
              </div>
            </div>
          )}

          {storageOptions.length > 0 && (
            <div className="detail-option-group">
              <div className="detail-option-heading">
                <span>{product.productType === 'ACCESSORY' ? 'Chọn thông số / kiểu' : 'Chọn dung lượng'}</span>
                <strong>{selectedVariant?.storage}</strong>
              </div>
              <div className="detail-option-list" role="group" aria-label="Chọn dung lượng">
                {storageOptions.map((variant) => (
                  <button
                    className={selectedVariant?.id === variant.id ? 'selected' : ''}
                    key={variant.id}
                    type="button"
                    aria-pressed={selectedVariant?.id === variant.id}
                    onClick={() => {
                      setSelectedVariantId(variant.id)
                      setQuantity(1)
                      setAddedToCart(false)
                    }}
                  >
                    {variant.storage}
                  </button>
                ))}
              </div>
            </div>
          )}

          <div className="detail-purchase">
            <div className="detail-quantity">
              <label htmlFor="detail-quantity">Số lượng</label>
              <input
                id="detail-quantity"
                type="number"
                min="1"
                max={Math.max(1, maxAddQuantity)}
                value={quantity}
                disabled={maxAddQuantity === 0}
                onChange={(event) => {
                  const nextQuantity = Number(event.target.value)
                  if (Number.isInteger(nextQuantity) && nextQuantity >= 1) {
                    setQuantity(Math.min(nextQuantity, maxAddQuantity))
                  }
                }}
              />
            </div>
            {maxAddQuantity > 0 && (
              <span className="detail-quantity-hint">Tối đa {maxAddQuantity} sản phẩm có thể thêm</span>
            )}
          </div>

          <div className="detail-action-row">
            <button
              className="detail-cart-button"
              type="button"
              disabled={!selectedVariant || maxAddQuantity < quantity || maxAddQuantity === 0}
              onClick={() => {
                addItem(product, selectedVariant, quantity)
                setAddedToCart(true)
              }}
            >
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 4h2l2.2 10.1a2 2 0 0 0 2 1.6h8.9a2 2 0 0 0 1.9-1.4L22 8H6" /><circle cx="10" cy="20" r="1" /><circle cx="18" cy="20" r="1" /></svg>
              {addedToCart ? 'Đã thêm vào giỏ' : 'Thêm vào giỏ'}
            </button>
            <button
              className="detail-buy-button"
              type="button"
              disabled={!selectedVariant || maxAddQuantity < quantity || maxAddQuantity === 0}
              onClick={() => {
                addItem(product, selectedVariant, quantity)
                navigate('/checkout')
              }}
            >
              Mua ngay
            </button>
          </div>
        </div>
      </div>
      <section className="detail-extra-section" aria-labelledby="product-information-title">
        <div className="detail-section-heading">
          <p className="eyebrow">THÔNG TIN SẢN PHẨM</p>
          <h2 id="product-information-title">Giới thiệu và chi tiết sản phẩm</h2>
        </div>
        <div className="detail-extra-grid">
          <article className="detail-information-card detail-intro-card">
            <h3>Giới thiệu sản phẩm</h3>
            <p>{product.description?.trim() || 'Thông tin giới thiệu sản phẩm đang được cập nhật.'}</p>
          </article>
          <article className="detail-information-card detail-spec-card">
            <h3>Thông tin chi tiết</h3>
            <dl>
              <div><dt>Tên sản phẩm</dt><dd>{product.name}</dd></div>
              <div><dt>Thương hiệu</dt><dd>{product.brand.name}</dd></div>
              <div><dt>Model</dt><dd>{product.model || 'Chưa cập nhật'}</dd></div>
              <div><dt>Danh mục</dt><dd>{product.category.name}</dd></div>
              <div><dt>{colorOptionLabel}</dt><dd>{selectedVariant?.color || '—'}</dd></div>
              <div><dt>{product.productType === 'ACCESSORY' ? 'Thông số / kiểu' : 'Dung lượng'}</dt><dd>{selectedVariant?.storage || '—'}</dd></div>
              <div><dt>Mã phiên bản</dt><dd>{selectedVariant?.sku || '—'}</dd></div>
              <div><dt>Tình trạng</dt><dd>{selectedVariant?.stock > 0 ? `Còn ${selectedVariant.stock} sản phẩm` : 'Tạm hết hàng'}</dd></div>
            </dl>
            <p className="detail-spec-note">{product.productType === 'ACCESSORY'
              ? 'Thông tin màu sắc, thông số và mã phiên bản thay đổi theo lựa chọn của bạn.'
              : 'Thông tin màu sắc, dung lượng và mã phiên bản thay đổi theo lựa chọn của bạn.'}</p>
          </article>
        </div>
      </section>

      <ProductReviewsSection
        key={product.id}
        productId={product.id}
        summary={reviewSummary}
        loading={reviewsLoading}
        error={reviewsError}
        onReviewsUpdated={setReviewSummary}
      />

      {relatedProducts.length > 0 && (
        <section className="detail-related-section" aria-label="Sản phẩm tương tự">
          <div className="detail-related-header">
            <p className="eyebrow">GỢI Ý CÙNG THƯƠNG HIỆU</p>
            <h2>Sản phẩm tương tự</h2>
          </div>
          <div className="product-grid">
            {relatedProducts.map((item) => <ProductCard key={item.id} product={item} />)}
          </div>
        </section>
      )}
    </section>
  )
}

function StarRatingDisplay({ rating, size = 'sm' }) {
  const rounded = Math.round(Number(rating || 0))
  return (
    <span className={`star-display star-display--${size}`} aria-label={`${Number(rating || 0).toFixed(1)} trên 5 sao`}>
      {[1, 2, 3, 4, 5].map((star) => (
        <span key={star} className={star <= rounded ? 'is-filled' : ''} aria-hidden="true">★</span>
      ))}
    </span>
  )
}

const REVIEWS_PER_PAGE = 3
const REVIEW_LIKES_STORAGE_KEY = 'phonestore.review_likes.v1'

function readReviewLikes() {
  try {
    const raw = window.localStorage.getItem(REVIEW_LIKES_STORAGE_KEY)
    const parsed = raw ? JSON.parse(raw) : {}
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function formatRelativeTime(isoString) {
  if (!isoString) return 'Vừa xong'
  const diffSeconds = Math.max(0, Math.floor((Date.now() - new Date(isoString).getTime()) / 1000))
  if (diffSeconds < 60) return 'Vừa xong'
  const minutes = Math.floor(diffSeconds / 60)
  if (minutes < 60) return `${minutes} phút trước`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} giờ trước`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} ngày trước`
  const months = Math.floor(days / 30)
  if (months < 12) return `${months} tháng trước`
  return `${Math.floor(months / 12)} năm trước`
}

function ProductReviewsSection({ productId, summary, loading, error, onReviewsUpdated }) {
  const { user } = useAuth()
  const [selectedRating, setSelectedRating] = useState(0)
  const [hoveredRating, setHoveredRating] = useState(0)
  const [comment, setComment] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState('')
  const [submitSuccess, setSubmitSuccess] = useState('')
  const [deletingId, setDeletingId] = useState(null)
  const [editingReviewId, setEditingReviewId] = useState(null)
  const [editRating, setEditRating] = useState(5)
  const [editComment, setEditComment] = useState('')
  const [savingReviewId, setSavingReviewId] = useState(null)
  const [replyingToReviewId, setReplyingToReviewId] = useState(null)
  const [replyText, setReplyText] = useState('')
  const [sendingReplyId, setSendingReplyId] = useState(null)
  const [editingReplyId, setEditingReplyId] = useState(null)
  const [editReplyText, setEditReplyText] = useState('')
  const [savingReplyId, setSavingReplyId] = useState(null)
  const [deletingReplyId, setDeletingReplyId] = useState(null)
  const [actionError, setActionError] = useState('')
  const [reviewPage, setReviewPage] = useState(0)
  const [likedReviews, setLikedReviews] = useState(() => readReviewLikes())

  function toggleReviewLike(reviewId) {
    setLikedReviews((current) => {
      const next = { ...current, [reviewId]: !current[reviewId] }
      try {
        window.localStorage.setItem(REVIEW_LIKES_STORAGE_KEY, JSON.stringify(next))
      } catch {
        // Ignore storage errors
      }
      return next
    })
  }

  async function refreshReviews() {
    const { data } = await apiClient.get(`/products/${productId}/reviews`)
    onReviewsUpdated({
      averageRating: Number(data?.averageRating || 0),
      totalReviews: Number(data?.totalReviews || 0),
      ratingCounts: data?.ratingCounts || { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 },
      reviews: Array.isArray(data?.reviews) ? data.reviews : [],
    })
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (selectedRating < 1 || selectedRating > 5) {
      setSubmitError('Vui lòng chọn số sao đánh giá.')
      setSubmitSuccess('')
      return
    }
    const trimmed = comment.trim()
    if (!trimmed) {
      setSubmitError('Vui lòng nhập nội dung bình luận.')
      setSubmitSuccess('')
      return
    }

    setSubmitting(true)
    setSubmitError('')
    setSubmitSuccess('')
    try {
      await apiClient.post(`/products/${productId}/reviews`, {
        rating: selectedRating,
        comment: trimmed,
      })
      setComment('')
      setSelectedRating(0)
      setReviewPage(0)
      setSubmitSuccess('Cảm ơn bạn! Đánh giá của bạn đã được đăng.')
      notifyNotificationsChanged()
      await refreshReviews()
    } catch (err) {
      const apiMessage = err?.response?.data?.message
      setSubmitError(apiMessage || 'Không thể gửi đánh giá. Vui lòng thử lại.')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleDelete(reviewId) {
    setDeletingId(reviewId)
    setActionError('')
    try {
      await apiClient.delete(`/products/${productId}/reviews/${reviewId}`)
      if (editingReviewId === reviewId) setEditingReviewId(null)
      if (replyingToReviewId === reviewId) setReplyingToReviewId(null)
      await refreshReviews()
    } catch {
      setActionError('Không thể xóa bình luận này.')
    } finally {
      setDeletingId(null)
    }
  }

  function startEditReview(review) {
    setEditingReviewId(review.id)
    setEditRating(review.rating)
    setEditComment(review.comment)
    setActionError('')
  }

  async function handleSaveReview(event, reviewId) {
    event.preventDefault()
    const trimmed = editComment.trim()
    if (editRating < 1 || editRating > 5) {
      setActionError('Vui lòng chọn số sao từ 1 đến 5.')
      return
    }
    if (!trimmed) {
      setActionError('Vui lòng nhập nội dung bình luận.')
      return
    }
    setSavingReviewId(reviewId)
    setActionError('')
    try {
      await apiClient.put(`/products/${productId}/reviews/${reviewId}`, {
        rating: editRating,
        comment: trimmed,
      })
      setEditingReviewId(null)
      await refreshReviews()
    } catch (err) {
      setActionError(err?.response?.data?.message || 'Không thể cập nhật bình luận.')
    } finally {
      setSavingReviewId(null)
    }
  }

  function startReply(reviewId) {
    setReplyingToReviewId((current) => current === reviewId ? null : reviewId)
    setReplyText('')
    setActionError('')
  }

  async function handleSendReply(event, reviewId) {
    event.preventDefault()
    const trimmed = replyText.trim()
    if (!trimmed) {
      setActionError('Vui lòng nhập nội dung phản hồi.')
      return
    }
    setSendingReplyId(reviewId)
    setActionError('')
    try {
      await apiClient.post(`/products/${productId}/reviews/${reviewId}/replies`, {
        comment: trimmed,
      })
      setReplyingToReviewId(null)
      setReplyText('')
      notifyNotificationsChanged()
      await refreshReviews()
    } catch (err) {
      setActionError(err?.response?.data?.message || 'Không thể gửi phản hồi.')
    } finally {
      setSendingReplyId(null)
    }
  }

  function startEditReply(reply) {
    setEditingReplyId(reply.id)
    setEditReplyText(reply.comment)
    setActionError('')
  }

  async function handleSaveReply(event, reviewId, replyId) {
    event.preventDefault()
    const trimmed = editReplyText.trim()
    if (!trimmed) {
      setActionError('Vui lòng nhập nội dung phản hồi.')
      return
    }
    setSavingReplyId(replyId)
    setActionError('')
    try {
      await apiClient.put(`/products/${productId}/reviews/${reviewId}/replies/${replyId}`, {
        comment: trimmed,
      })
      setEditingReplyId(null)
      await refreshReviews()
    } catch (err) {
      setActionError(err?.response?.data?.message || 'Không thể cập nhật phản hồi.')
    } finally {
      setSavingReplyId(null)
    }
  }

  async function handleDeleteReply(reviewId, replyId) {
    setDeletingReplyId(replyId)
    setActionError('')
    try {
      await apiClient.delete(`/products/${productId}/reviews/${reviewId}/replies/${replyId}`)
      if (editingReplyId === replyId) setEditingReplyId(null)
      await refreshReviews()
    } catch {
      setActionError('Không thể xóa phản hồi này.')
    } finally {
      setDeletingReplyId(null)
    }
  }

  const activeDisplayRating = hoveredRating || selectedRating
  const total = summary.totalReviews || 0
  const totalReviewPages = Math.max(1, Math.ceil(summary.reviews.length / REVIEWS_PER_PAGE))
  const safeReviewPage = Math.min(reviewPage, totalReviewPages - 1)
  const visibleReviews = summary.reviews.slice(
    safeReviewPage * REVIEWS_PER_PAGE,
    (safeReviewPage + 1) * REVIEWS_PER_PAGE,
  )
  const reviewPageItems = buildPaginationItems(safeReviewPage, totalReviewPages)

  return (
    <section id="product-reviews" className="detail-reviews-section" aria-labelledby="product-reviews-title">
      <div className="detail-section-heading">
        <p className="eyebrow">ĐÁNH GIÁ &amp; BÌNH LUẬN</p>
        <h2 id="product-reviews-title">Nhận xét từ khách hàng</h2>
      </div>

      <div className="reviews-overview-grid">
        <article className="reviews-summary-card">
          <div className="reviews-score-block">
            <strong className="reviews-average">{total > 0 ? summary.averageRating.toFixed(1) : '0.0'}</strong>
            <span className="reviews-out-of">/ 5</span>
            <StarRatingDisplay rating={summary.averageRating} size="lg" />
            <p>{total > 0 ? `${total} lượt đánh giá` : 'Chưa có đánh giá nào'}</p>
          </div>
          <div className="reviews-breakdown">
            {[5, 4, 3, 2, 1].map((star) => {
              const count = Number(summary.ratingCounts?.[star] || 0)
              const percent = total > 0 ? Math.round((count / total) * 100) : 0
              return (
                <div key={star} className="reviews-bar-row">
                  <span className="reviews-bar-label">{star} ★</span>
                  <div className="reviews-bar-track" aria-hidden="true">
                    <div className="reviews-bar-fill" style={{ width: `${percent}%` }} />
                  </div>
                  <span className="reviews-bar-count">{count}</span>
                </div>
              )
            })}
          </div>
        </article>

        <article className="reviews-form-card">
          <h3>Viết đánh giá của bạn</h3>
          {user ? (
            <form className="reviews-form" onSubmit={handleSubmit}>
              <div className="reviews-star-picker-row">
                <span className="reviews-picker-label">Chọn số sao:</span>
                <div className="reviews-star-picker" role="radiogroup" aria-label="Chọn số sao đánh giá">
                  {[1, 2, 3, 4, 5].map((star) => (
                    <button
                      key={star}
                      type="button"
                      className={`star-picker-btn${star <= activeDisplayRating ? ' is-active' : ''}`}
                      aria-label={`${star} sao`}
                      aria-checked={selectedRating === star}
                      role="radio"
                      onMouseEnter={() => setHoveredRating(star)}
                      onMouseLeave={() => setHoveredRating(0)}
                      onClick={() => setSelectedRating(star)}
                    >
                      ★
                    </button>
                  ))}
                </div>
              </div>

              <label className="reviews-textarea-label">
                <span>Nhận xét sản phẩm</span>
                <textarea
                  rows={3}
                  maxLength={1000}
                  value={comment}
                  onChange={(event) => setComment(event.target.value)}
                  placeholder="Chia sẻ trải nghiệm thực tế của bạn về thiết kế, hiệu năng, pin..."
                />
              </label>

              {submitError && <p className="reviews-feedback reviews-feedback--error" role="alert">{submitError}</p>}
              {submitSuccess && <p className="reviews-feedback reviews-feedback--success" role="status">{submitSuccess}</p>}

              <div className="reviews-form-footer">
                <span className="reviews-char-count">{comment.trim().length}/1000</span>
                <button className="primary-button" type="submit" disabled={submitting}>
                  {submitting ? 'Đang gửi...' : 'Gửi đánh giá'}
                </button>
              </div>
            </form>
          ) : (
            <div className="reviews-login-prompt">
              <p>Đăng nhập để chia sẻ cảm nhận và chấm điểm sao cho sản phẩm này.</p>
              <NavLink className="primary-button" to="/login">Đăng nhập để đánh giá</NavLink>
            </div>
          )}
        </article>
      </div>

      <div className="reviews-list-wrap">
        {loading && <p className="catalog-message">Đang tải bình luận...</p>}
        {!loading && error && <p className="catalog-message catalog-message--error" role="alert">{error}</p>}
        {!loading && !error && summary.reviews.length === 0 && (
          <p className="reviews-empty">Chưa có bình luận nào. Hãy là người đầu tiên đánh giá sản phẩm này!</p>
        )}
        {actionError && <p className="reviews-feedback reviews-feedback--error" role="alert">{actionError}</p>}
        {!loading && !error && summary.reviews.length > 0 && (
          <>
            <ul className="reviews-list">
              {visibleReviews.map((review) => {
                const canEdit = Boolean(user && user.id === review.userId)
                const canDelete = Boolean(user && (user.id === review.userId || user.role === 'ADMIN'))
                const isEditing = editingReviewId === review.id
                const isReplying = replyingToReviewId === review.id
                const initial = (review.authorName || 'K').trim().charAt(0).toUpperCase()
                const replies = Array.isArray(review.replies) ? review.replies : []
                const isLiked = Boolean(likedReviews[review.id])
                return (
                  <li key={review.id} className="review-item">
                    <span className="review-avatar" aria-hidden="true">{initial}</span>
                    <div className="review-body">
                      <div className="review-bubble">
                        <div className="review-bubble-header">
                          <div className="review-author-inline">
                            <strong className="review-author-name">{review.authorName}</strong>
                            {!isEditing && <StarRatingDisplay rating={review.rating} />}
                          </div>
                          {(canEdit || canDelete) && (
                            <div className="review-item-actions">
                              {canEdit && !isEditing && (
                                <button
                                  type="button"
                                  className="review-action-btn"
                                  onClick={() => startEditReview(review)}
                                >
                                  Sửa
                                </button>
                              )}
                              {canDelete && (
                                <button
                                  type="button"
                                  className="review-delete-btn"
                                  disabled={deletingId === review.id}
                                  onClick={() => handleDelete(review.id)}
                                >
                                  {deletingId === review.id ? 'Đang xóa...' : 'Xóa'}
                                </button>
                              )}
                            </div>
                          )}
                        </div>

                        {isEditing ? (
                          <form className="review-inline-form" onSubmit={(event) => handleSaveReview(event, review.id)}>
                            <div className="reviews-star-picker" role="radiogroup" aria-label="Chỉnh sửa số sao">
                              {[1, 2, 3, 4, 5].map((star) => (
                                <button
                                  key={star}
                                  type="button"
                                  className={`star-picker-btn${star <= editRating ? ' is-active' : ''}`}
                                  aria-label={`${star} sao`}
                                  aria-checked={editRating === star}
                                  role="radio"
                                  onClick={() => setEditRating(star)}
                                >
                                  ★
                                </button>
                              ))}
                            </div>
                            <textarea
                              rows={2}
                              maxLength={1000}
                              value={editComment}
                              onChange={(event) => setEditComment(event.target.value)}
                              placeholder="Cập nhật nội dung bình luận..."
                            />
                            <div className="review-inline-actions">
                              <button type="button" className="review-action-btn" onClick={() => setEditingReviewId(null)}>
                                Hủy
                              </button>
                              <button type="submit" className="review-save-btn" disabled={savingReviewId === review.id}>
                                {savingReviewId === review.id ? 'Đang lưu...' : 'Lưu thay đổi'}
                              </button>
                            </div>
                          </form>
                        ) : (
                          <p className="review-comment">{review.comment}</p>
                        )}
                      </div>

                      <div className="review-footer-actions">
                        <button
                          type="button"
                          className={`review-meta-btn${isLiked ? ' is-liked' : ''}`}
                          onClick={() => toggleReviewLike(review.id)}
                        >
                          <span aria-hidden="true">👍</span>
                          <span>{isLiked ? 1 : 0}</span>
                        </button>
                        {user && (
                          <button
                            type="button"
                            className="review-meta-btn"
                            onClick={() => startReply(review.id)}
                          >
                            <span aria-hidden="true">💬</span>
                            <span>{isReplying ? 'Đóng' : 'Trả lời'}</span>
                          </button>
                        )}
                        <time className="review-relative-time" dateTime={review.createdAt}>
                          {formatRelativeTime(review.createdAt)}
                          {review.updatedAt ? ' · Đã chỉnh sửa' : ''}
                        </time>
                      </div>

                      {isReplying && (
                        <form className="review-inline-form review-reply-form" onSubmit={(event) => handleSendReply(event, review.id)}>
                          <textarea
                            rows={2}
                            maxLength={1000}
                            value={replyText}
                            onChange={(event) => setReplyText(event.target.value)}
                            placeholder={`Trả lời ${review.authorName}...`}
                          />
                          <div className="review-inline-actions">
                            <button type="button" className="review-action-btn" onClick={() => setReplyingToReviewId(null)}>
                              Hủy
                            </button>
                            <button type="submit" className="review-save-btn" disabled={sendingReplyId === review.id}>
                              {sendingReplyId === review.id ? 'Đang gửi...' : 'Gửi phản hồi'}
                            </button>
                          </div>
                        </form>
                      )}

                      {replies.length > 0 && (
                        <ul className="review-replies-list">
                          {replies.map((reply) => {
                            const canEditReply = Boolean(user && user.id === reply.userId)
                            const canDeleteReply = Boolean(user && (user.id === reply.userId || user.role === 'ADMIN'))
                            const isEditingThisReply = editingReplyId === reply.id
                            const replyInitial = (reply.authorName || 'K').trim().charAt(0).toUpperCase()
                            const roleBadge = reply.authorRole === 'ADMIN'
                              ? 'Quản trị viên'
                              : reply.authorRole === 'EMPLOYEE'
                                ? 'Nhân viên'
                                : ''
                            return (
                              <li key={reply.id} className="review-reply-item">
                                <span className="review-avatar review-avatar--sm" aria-hidden="true">{replyInitial}</span>
                                <div className="review-body">
                                  <div className="review-bubble review-bubble--reply">
                                    <div className="review-bubble-header">
                                      <div className="review-author-inline">
                                        <strong className="review-author-name">{reply.authorName}</strong>
                                        {roleBadge && <span className="review-role-badge">{roleBadge}</span>}
                                      </div>
                                      {(canEditReply || canDeleteReply) && (
                                        <div className="review-item-actions">
                                          {canEditReply && !isEditingThisReply && (
                                            <button
                                              type="button"
                                              className="review-action-btn"
                                              onClick={() => startEditReply(reply)}
                                            >
                                              Sửa
                                            </button>
                                          )}
                                          {canDeleteReply && (
                                            <button
                                              type="button"
                                              className="review-delete-btn"
                                              disabled={deletingReplyId === reply.id}
                                              onClick={() => handleDeleteReply(review.id, reply.id)}
                                            >
                                              {deletingReplyId === reply.id ? 'Đang xóa...' : 'Xóa'}
                                            </button>
                                          )}
                                        </div>
                                      )}
                                    </div>
                                    {isEditingThisReply ? (
                                      <form
                                        className="review-inline-form"
                                        onSubmit={(event) => handleSaveReply(event, review.id, reply.id)}
                                      >
                                        <textarea
                                          rows={2}
                                          maxLength={1000}
                                          value={editReplyText}
                                          onChange={(event) => setEditReplyText(event.target.value)}
                                          placeholder="Cập nhật nội dung phản hồi..."
                                        />
                                        <div className="review-inline-actions">
                                          <button type="button" className="review-action-btn" onClick={() => setEditingReplyId(null)}>
                                            Hủy
                                          </button>
                                          <button type="submit" className="review-save-btn" disabled={savingReplyId === reply.id}>
                                            {savingReplyId === reply.id ? 'Đang lưu...' : 'Lưu'}
                                          </button>
                                        </div>
                                      </form>
                                    ) : (
                                      <p className="review-comment">{reply.comment}</p>
                                    )}
                                  </div>
                                  <div className="review-footer-actions">
                                    <time className="review-relative-time" dateTime={reply.createdAt}>
                                      {formatRelativeTime(reply.createdAt)}
                                      {reply.updatedAt ? ' · Đã chỉnh sửa' : ''}
                                    </time>
                                  </div>
                                </div>
                              </li>
                            )
                          })}
                        </ul>
                      )}
                    </div>
                  </li>
                )
              })}
            </ul>

            {totalReviewPages >= 1 && (
              <nav className="reviews-pagination" aria-label="Phân trang bình luận">
                <button
                  type="button"
                  className="reviews-page-arrow"
                  aria-label="Trang bình luận trước"
                  disabled={safeReviewPage === 0}
                  onClick={() => setReviewPage(safeReviewPage - 1)}
                >
                  ‹
                </button>
                <div className="reviews-page-list">
                  {reviewPageItems.map((item, index) => (
                    item === 'ellipsis' ? (
                      <span key={`review-ellipsis-${index}`} className="reviews-page-ellipsis" aria-hidden="true">…</span>
                    ) : (
                      <button
                        key={item}
                        type="button"
                        className={`reviews-page-num${item === safeReviewPage ? ' is-active' : ''}`}
                        aria-current={item === safeReviewPage ? 'page' : undefined}
                        onClick={() => setReviewPage(item)}
                      >
                        {item + 1}
                      </button>
                    )
                  ))}
                </div>
                <button
                  type="button"
                  className="reviews-page-arrow"
                  aria-label="Trang bình luận sau"
                  disabled={safeReviewPage >= totalReviewPages - 1}
                  onClick={() => setReviewPage(safeReviewPage + 1)}
                >
                  ›
                </button>
                <span className="reviews-page-info">Trang {safeReviewPage + 1}/{totalReviewPages}</span>
              </nav>
            )}
          </>
        )}
      </div>
    </section>
  )
}

function PoliciesPage() {
  return (
    <section className="policies-page">
      <div className="policies-header">
        <p className="eyebrow">PHONESTORE · THÔNG TIN HỖ TRỢ</p>
        <h1>Chính sách &amp; Quy định</h1>
        <p>Tổng hợp chính sách bảo hành, ưu đãi và thanh toán áp dụng tại PhoneStore.</p>
      </div>

      <div className="policies-grid">
        <article id="warranty" className="policy-card">
          <span className="policy-tag">BẢO HÀNH</span>
          <h2>Chính sách bảo hành chính hãng</h2>
          <ul>
            <li>Bảo hành chính hãng 12 tháng đối với điện thoại và từ 6–12 tháng đối với phụ kiện theo tiêu chuẩn nhà sản xuất.</li>
            <li>Hỗ trợ 1 đổi 1 trong 30 ngày đầu nếu phát sinh lỗi phần cứng từ nhà sản xuất (giữ nguyên tem, hộp và phụ kiện đi kèm).</li>
            <li>Kiểm tra ngoại quan và đối chiếu mã phiên bản (SKU) trước khi bàn giao thiết bị.</li>
          </ul>
        </article>

        <article id="promotions" className="policy-card">
          <span className="policy-tag">ƯU ĐÃI</span>
          <h2>Điều khoản sử dụng mã giảm giá</h2>
          <ul>
            <li>Mỗi đơn hàng trực tuyến áp dụng tối đa 1 mã khuyến mãi còn hiệu lực và đạt giá trị đơn tối thiểu.</li>
            <li>Mã giảm giá có giới hạn lượt sử dụng và thời hạn áp dụng cụ thể theo từng chương trình.</li>
            <li>Khi hủy đơn hàng trực tuyến ở trạng thái Chờ xác nhận hoặc Đã xác nhận, lượt dùng mã sẽ được hoàn lại tự động.</li>
          </ul>
        </article>

        <article id="payment" className="policy-card">
          <span className="policy-tag">THANH TOÁN</span>
          <h2>Quy định thanh toán &amp; giao nhận</h2>
          <ul>
            <li><strong>Mua trực tuyến (Online):</strong> Hỗ trợ thanh toán khi nhận hàng (COD), miễn phí giao hàng tiêu chuẩn toàn quốc.</li>
            <li><strong>Mua tại cửa hàng (Tại quầy):</strong> Hỗ trợ thanh toán bằng tiền mặt hoặc chuyển khoản ngân hàng trực tiếp với nhân viên.</li>
            <li>Giá bán và số lượng tồn kho được kiểm tra đồng bộ lại lần cuối ngay tại bước xác nhận đơn hàng.</li>
          </ul>
        </article>
      </div>
    </section>
  )
}

function BackToTopButton() {
  const [visible, setVisible] = useState(false)

  useEffect(() => {
    function handleScroll() {
      setVisible(window.scrollY > 360)
    }
    window.addEventListener('scroll', handleScroll, { passive: true })
    return () => window.removeEventListener('scroll', handleScroll)
  }, [])

  if (!visible) return null

  return (
    <button
      type="button"
      className="back-to-top"
      aria-label="Cuộn lên đầu trang"
      onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
    >
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="m18 15-6-6-6 6" />
      </svg>
    </button>
  )
}

function CartPage() {
  const { items, subtotal, updateQuantity, removeItem } = useCart()

  if (items.length === 0) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">GIỎ HÀNG</p>
        <h1>Chưa có sản phẩm</h1>
        <p>Chọn một phiên bản điện thoại hoặc phụ kiện để thêm vào giỏ hàng.</p>
        <NavLink className="primary-button cart-continue" to="/products">Khám phá sản phẩm</NavLink>
      </section>
    )
  }

  return (
    <section className="cart-page">
      <p className="eyebrow">PHONESTORE</p>
      <h1>Giỏ hàng</h1>
      <div className="cart-layout">
        <div className="cart-items">
          {items.map((item) => (
            <article className="cart-item" key={item.variantId}>
              <div className="cart-item-image">
                {item.imageUrl
                  ? <img src={item.imageUrl} alt={item.productName} />
                  : <span className="product-image-placeholder" aria-hidden="true">P</span>}
              </div>
              <div className="cart-item-info">
                <span className="product-card-brand">{item.brandName}</span>
                <h2>{item.productName}</h2>
                <p>{item.color} · {item.storage}</p>
                <strong>{formatPrice(item.price)}</strong>
              </div>
              <div className="cart-item-controls">
                <div className="quantity-control" aria-label={`Số lượng ${item.productName}`}>
                  <button type="button" aria-label="Giảm số lượng" disabled={item.quantity <= 1} onClick={() => updateQuantity(item.variantId, item.quantity - 1)}>−</button>
                  <span>{item.quantity}</span>
                  <button type="button" aria-label="Tăng số lượng" disabled={item.quantity >= 99} onClick={() => updateQuantity(item.variantId, item.quantity + 1)}>+</button>
                </div>
                <button className="remove-item" type="button" onClick={() => removeItem(item.variantId)}>
                  <svg viewBox="0 0 24 24" aria-hidden="true">
                    <path d="M4 7h16M10 11v6m4-6v6M6 7l1 13h10l1-13M9 7V4h6v3" />
                  </svg>
                  Xóa
                </button>
              </div>
            </article>
          ))}
        </div>
        <aside className="cart-summary">
          <h2>Tóm tắt đơn hàng</h2>
          <div><span>Tạm tính</span><strong>{formatPrice(subtotal)}</strong></div>
          <div><span>Phí giao hàng</span><strong>Miễn phí</strong></div>
          <div><span>Thanh toán</span><strong>COD</strong></div>
          <p>Giá và tồn kho mới nhất sẽ được kiểm tra ở bước xác nhận đơn.</p>
          <NavLink className="primary-button checkout-button" to="/checkout">Tiến hành đặt hàng</NavLink>
        </aside>
      </div>
    </section>
  )
}

function CheckoutPage() {
  const { user } = useAuth()
  const { items, clearCart, updateItemDetails } = useCart()
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams] = useSearchParams()
  const [step, setStep] = useState(1)
  const [useAccountAddress, setUseAccountAddress] = useState(Boolean(user?.defaultShippingAddress))
  const [form, setForm] = useState({
    recipientName: user?.fullName ?? '',
    phone: user?.phone ?? '',
    shippingAddress: user?.defaultShippingAddress ?? '',
    customerNote: '',
  })
  const [couponCode, setCouponCode] = useState(searchParams.get('coupon') || '')
  const [couponQuote, setCouponQuote] = useState(null)
  const [couponLoading, setCouponLoading] = useState(false)
  const [couponMessage, setCouponMessage] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [quoting, setQuoting] = useState(false)
  const [error, setError] = useState('')
  const [paymentMethod, setPaymentMethod] = useState('COD')
  const [paymentSettings, setPaymentSettings] = useState({
    bankName: 'MB Bank',
    accountNumber: '0987654321',
    accountHolder: 'PHONESTORE',
    qrImageUrl: '',
  })
  const [checkoutQuote, setCheckoutQuote] = useState(null)

  useEffect(() => {
    const controller = new AbortController()
    apiClient.get('/payment-settings', { signal: controller.signal })
      .then(({ data }) => {
        if (data) {
          setPaymentSettings({
            bankName: data.bankName || 'MB Bank',
            accountNumber: data.accountNumber || '0987654321',
            accountHolder: data.accountHolder || 'PHONESTORE',
            qrImageUrl: data.qrImageUrl || '',
          })
        }
      })
      .catch(() => {})
    return () => controller.abort()
  }, [])
  const [savedPromotionCodes] = useState(() => readSavedPromotionCodes(user?.id))
  const cartSignature = items.map((item) => `${item.variantId}:${item.quantity}`).join('|')
  const activeCouponQuote = couponQuote?.cartSignature === cartSignature ? couponQuote : null
  const activeCheckoutQuote = checkoutQuote?.cartSignature === cartSignature ? checkoutQuote : null
  const subtotal = items.reduce((total, item) => total + item.price * item.quantity, 0)
  const orderAddress = useAccountAddress ? user?.defaultShippingAddress || '' : form.shippingAddress
  const displayedCouponMessage = couponQuote && !activeCouponQuote
    ? 'Giỏ hàng đã thay đổi. Hãy áp dụng lại mã giảm giá.'
    : couponMessage
  const summaryQuote = activeCheckoutQuote || activeCouponQuote

  async function loadCurrentQuote(couponCodeToValidate = null) {
    const productIds = [...new Set(items.map((item) => item.productId))]
    const productResults = await Promise.all(
      productIds.map((productId) => apiClient.get(`/products/${productId}`)),
    )
    const currentCart = buildCheckoutQuote(items, productResults.map(({ data }) => data))

    currentCart.lines.forEach((line) => {
      if (line.variantFound) {
        updateItemDetails(line.variantId, {
          productName: line.productName,
          brandName: line.brandName,
          color: line.color,
          storage: line.storage,
          price: line.price,
          imageUrl: line.imageUrl,
        })
      }
    })

    let promotionQuote = null
    if (couponCodeToValidate && currentCart.available) {
      const { data } = await apiClient.post('/promotions/validate', {
        code: couponCodeToValidate,
        items: items.map((item) => ({ variantId: item.variantId, quantity: item.quantity })),
      })
      promotionQuote = data
      setCouponQuote({ ...data, cartSignature })
      setCouponCode(data.code)
      setCouponMessage('Mã giảm giá đã được kiểm tra lại.')
    }

    return {
      cartSignature,
      lines: currentCart.lines,
      available: currentCart.available,
      pricesChanged: currentCart.pricesChanged,
      orderSubtotal: promotionQuote?.orderSubtotal ?? currentCart.subtotal,
      discountAmount: promotionQuote?.discountAmount ?? 0,
      totalAmount: promotionQuote?.totalAmount ?? currentCart.subtotal,
      couponCode: promotionQuote?.code ?? null,
    }
  }

  function getUnavailableItemsMessage(quote) {
    const unavailableItems = quote.lines.filter((item) => !item.available)
    const item = unavailableItems[0]
    if (!item) return ''
    if (!item.variantFound) {
      return `${item.productName} không còn được bán. Hãy quay lại giỏ hàng để xóa phiên bản này.`
    }
    return item.currentStock === 0
      ? `${item.productName} (${item.color} · ${item.storage}) đã hết hàng. Hãy cập nhật giỏ hàng.`
      : `${item.productName} chỉ còn ${item.currentStock} sản phẩm, ít hơn số lượng trong giỏ. Hãy cập nhật giỏ hàng.`
  }

  function updateField(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }))
  }

  async function applyCoupon() {
    setCouponLoading(true)
    setCouponQuote(null)
    setCouponMessage('')
    try {
      const { data } = await apiClient.post('/promotions/validate', {
        code: couponCode.trim(),
        items: items.map((item) => ({ variantId: item.variantId, quantity: item.quantity })),
      })
      setCouponQuote({ ...data, cartSignature })
      setCouponCode(data.code)
      setCouponMessage('Mã giảm giá đã được áp dụng.')
    } catch (requestError) {
      setCouponMessage(requestError.response?.data?.detail || 'Không thể áp dụng mã giảm giá.')
    } finally {
      setCouponLoading(false)
    }
  }

  async function continueToConfirmation(event) {
    event.preventDefault()
    setError('')
    if (!orderAddress.trim()) {
      setError('Vui lòng nhập địa chỉ giao hàng.')
      return
    }
    if (useAccountAddress && !user?.phone) {
      setError('Hồ sơ chưa có số điện thoại. Hãy cập nhật hồ sơ hoặc nhập địa chỉ khác cho đơn này.')
      return
    }
    setQuoting(true)
    try {
      const quote = await loadCurrentQuote(activeCouponQuote?.code)
      setCheckoutQuote(quote)
      const unavailableMessage = getUnavailableItemsMessage(quote)
      if (unavailableMessage) {
        setError(unavailableMessage)
        return
      }
      setStep(2)
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } catch (requestError) {
      const message = requestError.response?.data?.detail || 'Không thể kiểm tra giá và tồn kho mới nhất.'
      if (activeCouponQuote) {
        setCouponQuote(null)
        setCouponMessage(message)
      }
      setError(message)
    } finally {
      setQuoting(false)
    }
  }

  async function submitOrder() {
    if (!activeCheckoutQuote) {
      setError('Vui lòng kiểm tra lại giá và tồn kho trước khi đặt hàng.')
      setStep(1)
      return
    }

    setSubmitting(true)
    setError('')
    let orderSubmissionStarted = false

    try {
      const latestQuote = await loadCurrentQuote(activeCheckoutQuote.couponCode)
      setCheckoutQuote(latestQuote)
      const unavailableMessage = getUnavailableItemsMessage(latestQuote)
      if (unavailableMessage) {
        setError(unavailableMessage)
        return
      }
      if (quoteAmountsChanged(activeCheckoutQuote, latestQuote)) {
        setError('Giá hoặc ưu đãi vừa thay đổi. Vui lòng kiểm tra lại tổng tiền rồi xác nhận lần nữa.')
        return
      }

      orderSubmissionStarted = true
      const { data: createdOrder } = await apiClient.post('/orders', {
        recipientName: useAccountAddress ? user.fullName : form.recipientName,
        phone: useAccountAddress ? user.phone : form.phone,
        shippingAddress: orderAddress,
        customerNote: form.customerNote.trim() || null,
        items: items.map((item) => ({ variantId: item.variantId, quantity: item.quantity })),
        couponCode: latestQuote.couponCode,
        expectedTotalAmount: normalizeOrderAmount(latestQuote.totalAmount),
        paymentMethod,
      })
      notifyNotificationsChanged()
      clearCart()
      navigate('/orders', paymentMethod === 'BANK_TRANSFER' ? { state: { bankSlipOrder: createdOrder } } : undefined)
    } catch (requestError) {
      const message = requestError.response?.data?.detail || 'Không thể đặt hàng. Vui lòng kiểm tra tồn kho và thử lại.'
      if (!orderSubmissionStarted && activeCheckoutQuote.couponCode) {
        setCouponQuote(null)
        setCouponMessage(message)
        try {
          const quoteWithoutCoupon = await loadCurrentQuote()
          setCheckoutQuote(quoteWithoutCoupon)
          setError('Mã ưu đãi không còn áp dụng được. Tổng tiền đã được cập nhật; vui lòng kiểm tra trước khi xác nhận.')
        } catch (quoteError) {
          setError(quoteError.response?.data?.detail || message)
        }
      } else if (orderSubmissionStarted && requestError.response?.status === 409) {
        try {
          const latestQuote = await loadCurrentQuote(activeCheckoutQuote.couponCode)
          setCheckoutQuote(latestQuote)
          setError(getUnavailableItemsMessage(latestQuote)
            || 'Giá, tồn kho hoặc ưu đãi vừa thay đổi. Tổng tiền đã được cập nhật; vui lòng kiểm tra và xác nhận lại.')
        } catch (quoteError) {
          setError(quoteError.response?.data?.detail || message)
        }
      } else {
        setError(message)
      }
    } finally {
      setSubmitting(false)
    }
  }

  if (!user) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">THANH TOÁN</p>
        <h1>Đăng nhập để đặt hàng</h1>
        <p>Đăng nhập tài khoản khách hàng trước khi xác nhận đơn COD.</p>
        <NavLink
          className="primary-button cart-continue"
          to="/login"
          state={{ returnTo: `${location.pathname}${location.search}` }}
        >
          Đăng nhập
        </NavLink>
      </section>
    )
  }

  if (user.role !== 'CUSTOMER') {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">THANH TOÁN</p>
        <h1>Chỉ tài khoản khách hàng mới đặt hàng trực tuyến</h1>
        <NavLink className="text-link" to={user.role === 'ADMIN' ? '/admin' : '/staff'}>
          Quay lại khu vực làm việc
        </NavLink>
      </section>
    )
  }

  if (items.length === 0) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">THANH TOÁN</p>
        <h1>Giỏ hàng đang trống</h1>
        <NavLink className="text-link" to="/products">Chọn sản phẩm</NavLink>
      </section>
    )
  }

  return (
    <section className="checkout-page checkout-page--wide">
      <p className="eyebrow">THANH TOÁN</p>
      <h1>Thanh toán</h1>
      <div className="checkout-progress" aria-label="Tiến trình thanh toán">
        <span className={step === 1 ? 'active' : 'complete'}>1. Giao hàng và thanh toán</span>
        <span className={step === 2 ? 'active' : ''}>2. Xác nhận đơn</span>
      </div>
      <div className="checkout-columns">
        <div className="checkout-main-column">
          {step === 1 ? (
            <form className="checkout-form checkout-step-form" onSubmit={continueToConfirmation}>
              <section className="checkout-section">
                <h2><span aria-hidden="true">📍</span> Thông tin nhận hàng</h2>
                {user.defaultShippingAddress && (
                  <>
                    <div className="checkout-saved-address">
                      <p>Địa chỉ đã lưu trong tài khoản</p>
                      <strong>{user.fullName} · {user.phone || 'Chưa có số điện thoại'}</strong>
                      <span>{user.defaultShippingAddress}</span>
                    </div>
                    <div className="checkout-address-options">
                      <label>
                        <input type="radio" name="addressChoice" checked={useAccountAddress} onChange={() => setUseAccountAddress(true)} />
                        Không, dùng thông tin đã lưu
                      </label>
                      <label>
                        <input type="radio" name="addressChoice" checked={!useAccountAddress} onChange={() => setUseAccountAddress(false)} />
                        Có, đổi địa chỉ cho đơn này
                      </label>
                    </div>
                  </>
                )}
                {(!useAccountAddress || !user.defaultShippingAddress) && (
                  <div className="checkout-fields">
                    <label>
                      Người nhận
                      <input name="recipientName" autoComplete="name" required maxLength={120} value={form.recipientName} onChange={updateField} />
                    </label>
                    <label>
                      Số điện thoại
                      <input name="phone" type="tel" autoComplete="tel" required minLength={8} maxLength={30} pattern="[0-9+\x28\x29 \x2D]{8,30}" value={form.phone} onChange={updateField} />
                    </label>
                    <label className="checkout-fields-wide">
                      Địa chỉ giao hàng
                      <textarea name="shippingAddress" autoComplete="street-address" required maxLength={500} rows={3} value={form.shippingAddress} onChange={updateField} />
                    </label>
                  </div>
                )}
                <label className="checkout-note-field">
                  Ghi chú giao hàng
                  <textarea name="customerNote" maxLength={500} rows={2} value={form.customerNote} onChange={updateField} placeholder="Ví dụ: giao giờ hành chính" />
                </label>
              </section>
              <section className="checkout-section checkout-payment-section">
                <h2><span aria-hidden="true">▤</span> Phương thức thanh toán</h2>
                <label className="checkout-payment-option">
                  <input
                    type="radio"
                    name="payment"
                    value="COD"
                    checked={paymentMethod === 'COD'}
                    onChange={() => setPaymentMethod('COD')}
                  />
                  Thanh toán khi nhận hàng (COD)
                </label>
                <label className="checkout-payment-option">
                  <input
                    type="radio"
                    name="payment"
                    value="BANK_TRANSFER"
                    checked={paymentMethod === 'BANK_TRANSFER'}
                    onChange={() => setPaymentMethod('BANK_TRANSFER')}
                  />
                  Chuyển khoản ngân hàng (VietQR)
                </label>
                {paymentMethod === 'BANK_TRANSFER' && (
                  <p>Ở bước xác nhận tiếp theo sẽ hiện mã QR chuyển khoản. Sau khi đặt hàng xong, bạn có thể chụp/chọn ảnh bill và nộp trực tiếp cho Admin trong chat.</p>
                )}
              </section>
              {error && <p className="auth-error" role="alert">{error}</p>}
              <button className="primary-button auth-submit" type="submit" disabled={quoting || couponLoading}>
                {quoting ? 'Đang kiểm tra giá và tồn kho...' : 'Tiếp tục xác nhận'}
              </button>
            </form>
          ) : (
            <section className="checkout-confirmation">
              <h2>✓ Xác nhận đơn hàng</h2>
              <div className="checkout-confirm-address">
                <strong>{useAccountAddress ? user.fullName : form.recipientName} · {useAccountAddress ? user.phone : form.phone}</strong>
                <span>{orderAddress}</span>
                {form.customerNote.trim() && <small>Ghi chú: {form.customerNote}</small>}
                <small>
                  Thanh toán: {paymentMethod === 'BANK_TRANSFER' ? 'Chuyển khoản ngân hàng (VietQR)' : 'Thanh toán khi nhận hàng (COD)'}
                </small>
              </div>
              {paymentMethod === 'BANK_TRANSFER' && activeCheckoutQuote && (
                <div className="checkout-bank-card">
                  <img
                    className="checkout-bank-qr"
                    src={
                      paymentSettings.qrImageUrl
                        || `https://img.vietqr.io/image/MB-${encodeURIComponent(paymentSettings.accountNumber)}-compact2.png?amount=${Math.round(Number(activeCheckoutQuote.totalAmount || 0))}&addInfo=${encodeURIComponent(`PHONESTORE ${useAccountAddress ? user.phone : form.phone}`)}&accountName=${encodeURIComponent(paymentSettings.accountHolder)}`
                    }
                    alt="Mã QR chuyển khoản ngân hàng PhoneStore"
                  />
                  <div className="checkout-bank-info">
                    <strong>Thông tin chuyển khoản ngân hàng</strong>
                    <span>Ngân hàng: <b>{paymentSettings.bankName}</b></span>
                    <span>Số tài khoản: <b>{paymentSettings.accountNumber}</b></span>
                    <span>Chủ tài khoản: <b>{paymentSettings.accountHolder}</b></span>
                    <span>Số tiền: <b>{formatPrice(activeCheckoutQuote.totalAmount)}</b></span>
                    <span>Nội dung CK: <b>PHONESTORE {useAccountAddress ? user.phone : form.phone}</b></span>
                    <small>Sau khi bấm Đặt hàng, bạn có thể chụp/chọn ảnh bill và điền phiếu gửi trực tiếp cho Admin trong chat.</small>
                  </div>
                </div>
              )}
              <div className="checkout-confirm-items">
                {(activeCheckoutQuote?.lines || items).map((item) => (
                  <article className="checkout-confirm-item" key={item.variantId}>
                    <div className="checkout-confirm-image">
                      {item.imageUrl && <img src={item.imageUrl} alt="" />}
                    </div>
                    <div>
                      <strong>{item.productName}</strong>
                      <span>{item.color} · {item.storage} · Số lượng: {item.quantity}</span>
                    </div>
                    <b>{formatPrice(item.price * item.quantity)}</b>
                  </article>
                ))}
              </div>
              {error && <p className="auth-error" role="alert">{error}</p>}
              <div className="checkout-confirm-actions">
                <button className="checkout-back-button" type="button" onClick={() => setStep(1)}>Sửa thông tin</button>
                <button className="primary-button" type="button" disabled={submitting} onClick={submitOrder}>
                  {submitting ? 'Đang đặt hàng...' : 'Đặt hàng'}
                </button>
              </div>
            </section>
          )}
        </div>
        <aside className="checkout-sidebar">
          <section className="checkout-side-card checkout-promotion-panel">
            <h2>♥ Ưu đãi</h2>
            {savedPromotionCodes.length > 0 && (
              <label className="checkout-saved-code">
                Mã của tôi
                <select
                  disabled={step === 2}
                  value={couponCode}
                  onChange={(event) => {
                    setCouponCode(event.target.value)
                    setCouponQuote(null)
                    setCouponMessage('')
                  }}
                >
                  <option value="">Chọn mã đã lưu</option>
                  {savedPromotionCodes.map((code) => <option key={code} value={code}>{code}</option>)}
                </select>
              </label>
            )}
            <div className="coupon-form">
              <label htmlFor="checkout-coupon">Nhập mã của tôi</label>
              <div>
                <input
                  id="checkout-coupon"
                  maxLength={40}
                  disabled={step === 2}
                  value={couponCode}
                  onChange={(event) => {
                    setCouponCode(event.target.value.toUpperCase())
                    setCouponQuote(null)
                    setCouponMessage('')
                  }}
                  placeholder="Mã ưu đãi"
                />
                <button type="button" onClick={applyCoupon} disabled={step === 2 || couponLoading || !couponCode.trim()}>
                  {couponLoading ? 'Đang kiểm tra...' : 'Áp dụng'}
                </button>
              </div>
              {step === 2 && <p className="coupon-message">Quay lại bước trước để thay đổi mã ưu đãi.</p>}
              {displayedCouponMessage && (
                <p className={activeCouponQuote ? 'coupon-message coupon-message--success' : 'coupon-message'} role="status">
                  {displayedCouponMessage}
                </p>
              )}
            </div>
            <NavLink className="checkout-promotion-link" to="/promotions">Chọn từ kho ưu đãi →</NavLink>
          </section>
          <section className="checkout-side-card checkout-summary-card">
            <h2>Tóm tắt đơn hàng</h2>
            <div><span>Tạm tính</span><strong>{formatPrice(summaryQuote?.orderSubtotal ?? subtotal)}</strong></div>
            <div><span>Phí giao hàng</span><strong>Miễn phí</strong></div>
            {summaryQuote?.couponCode && (
              <div className="checkout-summary-discount">
                <span>Ưu đãi · {summaryQuote.couponCode}</span>
                <strong>−{formatPrice(summaryQuote.discountAmount)}</strong>
              </div>
            )}
            <div className="checkout-summary-total">
              <span>Tổng</span>
              <strong>{formatPrice(summaryQuote?.totalAmount ?? subtotal)}</strong>
            </div>
            <p>Miễn phí giao hàng · {paymentMethod === 'BANK_TRANSFER' ? 'Chuyển khoản ngân hàng' : 'Thanh toán khi nhận hàng (COD)'}</p>
          </section>
        </aside>
      </div>
    </section>
  )
}

const orderStatusLabels = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  SHIPPED: 'Đang giao',
  DELIVERED: 'Đã giao',
  COMPLETED: 'Hoàn tất tại quầy',
  CANCELLED: 'Đã hủy',
}
const paymentMethodLabels = {
  COD: 'Thanh toán khi nhận hàng',
  CASH: 'Tiền mặt',
  BANK_TRANSFER: 'Chuyển khoản',
}

const ORDERS_PER_PAGE = 2

function OrderHistoryPage() {
  const { user } = useAuth()
  const location = useLocation()
  const [orders, setOrders] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [cancellingOrderId, setCancellingOrderId] = useState(null)
  const [confirmingDeliveryOrderId, setConfirmingDeliveryOrderId] = useState(null)
  const [orderSearch, setOrderSearch] = useState('')
  const [orderPage, setOrderPage] = useState(0)
  const [bankSlipOrder, setBankSlipOrder] = useState(() => location.state?.bankSlipOrder || null)
  const [bankSlipForm, setBankSlipForm] = useState({ bankName: '', transactionRef: '', note: '' })
  const [submittingSlip, setSubmittingSlip] = useState(false)

  useEffect(() => {
    if (!user || user.role !== 'CUSTOMER') return undefined

    const controller = new AbortController()
    apiClient.get('/orders', { signal: controller.signal })
      .then(({ data }) => setOrders(data))
      .catch(() => {
        if (!controller.signal.aborted) setError('Không tải được lịch sử đơn hàng. Vui lòng đăng nhập lại.')
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [user])

  async function cancelOrder(orderId) {
    if (!window.confirm('Bạn muốn hủy đơn hàng này?')) {
      return
    }

    setCancellingOrderId(orderId)
    setError('')
    setNotice('')
    try {
      const { data } = await apiClient.post(`/orders/${orderId}/cancel`)
      setOrders((current) => current.map((order) => order.id === orderId ? data : order))
      setNotice('Đơn hàng đã được hủy.')
      notifyNotificationsChanged()
    } catch (requestError) {
      setError(requestError.response?.data?.detail || 'Không thể hủy đơn hàng. Vui lòng tải lại trang và thử lại.')
    } finally {
      setCancellingOrderId(null)
    }
  }

  async function confirmDelivery(orderId) {
    if (!window.confirm('Bạn xác nhận đã nhận được đơn hàng này?')) {
      return
    }

    setConfirmingDeliveryOrderId(orderId)
    setError('')
    setNotice('')
    try {
      const { data } = await apiClient.post(`/orders/${orderId}/confirm-delivery`)
      setOrders((current) => current.map((order) => order.id === orderId ? data : order))
      setNotice('Đã xác nhận nhận hàng. Trạng thái đơn hàng đã được cập nhật.')
      notifyNotificationsChanged()
    } catch (requestError) {
      setError(requestError.response?.data?.detail || 'Không thể xác nhận đã nhận hàng. Vui lòng tải lại trang và thử lại.')
    } finally {
      setConfirmingDeliveryOrderId(null)
    }
  }

  if (!user) {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">ĐƠN HÀNG CỦA TÔI</p>
        <h1>Đăng nhập để xem đơn hàng</h1>
        <NavLink className="primary-button cart-continue" to="/login">Đăng nhập</NavLink>
      </section>
    )
  }

  if (user.role !== 'CUSTOMER') {
    return (
      <section className="placeholder-page">
        <p className="eyebrow">ĐƠN HÀNG CỦA TÔI</p>
        <h1>Lịch sử mua hàng chỉ dành cho khách hàng</h1>
        <NavLink className="text-link" to={user.role === 'ADMIN' ? '/admin' : '/staff'}>
          Quay lại khu vực làm việc
        </NavLink>
      </section>
    )
  }

  const normalizedQuery = orderSearch.trim().toLowerCase()
  const filteredOrders = normalizedQuery
    ? orders.filter((order) => {
        const statusText = (orderStatusLabels[order.status] || order.status || '').toLowerCase()
        const matchesHeader = [order.orderNumber, order.recipientName, order.phone, statusText]
          .some((field) => String(field || '').toLowerCase().includes(normalizedQuery))
        if (matchesHeader) return true
        return (order.items || []).some((item) =>
          String(item.productName || '').toLowerCase().includes(normalizedQuery))
      })
    : orders

  const totalOrderPages = Math.max(1, Math.ceil(filteredOrders.length / ORDERS_PER_PAGE))
  const safeOrderPage = Math.min(orderPage, totalOrderPages - 1)
  const visibleOrders = filteredOrders.slice(
    safeOrderPage * ORDERS_PER_PAGE,
    (safeOrderPage + 1) * ORDERS_PER_PAGE,
  )
  const orderPageItems = buildPaginationItems(safeOrderPage, totalOrderPages)

  async function submitBankSlip(event) {
    event.preventDefault()
    if (!bankSlipOrder) return
    const bankName = bankSlipForm.bankName.trim()
    const transactionRef = bankSlipForm.transactionRef.trim()
    if (!bankName || !transactionRef) {
      setError('Vui lòng nhập tên ngân hàng chuyển và mã giao dịch / thời gian chuyển.')
      return
    }
    setSubmittingSlip(true)
    setError('')
    setNotice('')
    try {
      const slipLines = [
        '[PHIẾU XÁC NHẬN CHUYỂN KHOẢN]',
        `• Mã đơn hàng: ${bankSlipOrder.orderNumber}`,
        `• Số tiền đã chuyển: ${formatPrice(bankSlipOrder.totalAmount)}`,
        `• Ngân hàng chuyển: ${bankName}`,
        `• Mã GD / Thời gian: ${transactionRef}`,
      ]
      if (bankSlipForm.note.trim()) {
        slipLines.push(`• Ghi chú: ${bankSlipForm.note.trim()}`)
      }
      await apiClient.post('/support/messages', { content: slipLines.join('\n') })
      notifyNotificationsChanged()
      setBankSlipOrder(null)
      setBankSlipForm({ bankName: '', transactionRef: '', note: '' })
      setNotice('Đã nộp phiếu thanh toán cho Admin trong khung chat Hỗ trợ!')
      openSupportChat()
    } catch (requestError) {
      setError(requestError?.response?.data?.message || 'Không gửi được phiếu thanh toán cho Admin.')
    } finally {
      setSubmittingSlip(false)
    }
  }

  function goToOrderPage(nextPage) {
    setOrderPage(nextPage)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <section className="orders-page">
      <div className="orders-page-header">
        <div>
          <p className="eyebrow">TÀI KHOẢN CỦA BẠN</p>
          <h1>Lịch sử đơn hàng</h1>
        </div>
        {!loading && !error && orders.length > 0 && (
          <div className="orders-search-bar">
            <input
              type="search"
              aria-label="Tìm kiếm đơn hàng"
              value={orderSearch}
              onChange={(event) => {
                setOrderSearch(event.target.value)
                setOrderPage(0)
              }}
              placeholder="Tìm mã đơn, tên sản phẩm, SĐT..."
            />
            {orderSearch && (
              <button
                type="button"
                className="orders-search-clear"
                onClick={() => {
                  setOrderSearch('')
                  setOrderPage(0)
                }}
              >
                Xóa
              </button>
            )}
          </div>
        )}
      </div>
      {loading && <p className="catalog-message">Đang tải đơn hàng...</p>}
      {error && <p className="catalog-message catalog-message--error" role="alert">{error}</p>}
      {notice && <p className="profile-notice" role="status">{notice}</p>}
      {bankSlipOrder && (
        <form className="order-bank-slip-card" onSubmit={submitBankSlip}>
          <div className="order-bank-slip-head">
            <div>
              <strong>Phiếu xác nhận chuyển khoản · {bankSlipOrder.orderNumber}</strong>
              <p>Điền thông tin giao dịch để nộp trực tiếp cho Admin qua khung chat Hỗ trợ.</p>
            </div>
            <button type="button" className="review-action-btn" onClick={() => setBankSlipOrder(null)}>Đóng</button>
          </div>
          <div className="order-bank-slip-grid">
            <label>
              Số tiền đã chuyển
              <input readOnly value={formatPrice(bankSlipOrder.totalAmount)} />
            </label>
            <label>
              Ngân hàng / Tài khoản chuyển
              <input
                required
                maxLength={120}
                value={bankSlipForm.bankName}
                onChange={(event) => setBankSlipForm((current) => ({ ...current, bankName: event.target.value }))}
                placeholder="VD: Vietcombank - 0123456789"
              />
            </label>
            <label>
              Mã giao dịch / Thời gian chuyển
              <input
                required
                maxLength={120}
                value={bankSlipForm.transactionRef}
                onChange={(event) => setBankSlipForm((current) => ({ ...current, transactionRef: event.target.value }))}
                placeholder="VD: FT261207... - 11:35"
              />
            </label>
            <label>
              Ghi chú thêm (tùy chọn)
              <input
                maxLength={200}
                value={bankSlipForm.note}
                onChange={(event) => setBankSlipForm((current) => ({ ...current, note: event.target.value }))}
                placeholder="VD: Đã chuyển đủ tiền đơn hàng"
              />
            </label>
          </div>
          <div className="order-bank-slip-actions">
            <button type="submit" className="primary-button" disabled={submittingSlip}>
              {submittingSlip ? 'Đang gửi...' : 'Nộp phiếu cho Admin trong chat'}
            </button>
          </div>
        </form>
      )}
      {!loading && !error && orders.length === 0 && (
        <div className="orders-empty">
          <p>Bạn chưa có đơn hàng nào.</p>
          <NavLink className="text-link" to="/products">Khám phá điện thoại</NavLink>
        </div>
      )}
      {!loading && !error && orders.length > 0 && filteredOrders.length === 0 && (
        <div className="orders-empty">
          <p>Không tìm thấy đơn hàng nào khớp với "{orderSearch.trim()}".</p>
          <button
            type="button"
            className="text-link orders-search-reset"
            onClick={() => {
              setOrderSearch('')
              setOrderPage(0)
            }}
          >
            Xem tất cả đơn hàng
          </button>
        </div>
      )}
      <div className="orders-list">
        {visibleOrders.map((order) => {
          const itemSubtotal = order.items.reduce((total, item) => total + item.lineTotal, 0)
          return (
            <article className="order-card" key={order.id}>
              <div className="order-heading">
                <div>
                  <span className="product-card-brand">MÃ ĐƠN HÀNG · {order.orderNumber}</span>
                  <p className="order-meta">
                    {new Date(order.createdAt).toLocaleString('vi-VN')} · {order.channel === 'COUNTER' ? 'Bán tại quầy' : 'Đặt online'}
                  </p>
                </div>
                <div className="order-heading-total">
                  <span>Tổng tiền</span>
                  <strong>{formatPrice(order.totalAmount)}</strong>
                  <span className={`order-status order-status--${order.status.toLowerCase()}`}>
                    {orderStatusLabels[order.status] || order.status}
                  </span>
                  {order.channel === 'ONLINE' && order.paymentMethod === 'BANK_TRANSFER' && order.status !== 'CANCELLED' && (
                    <button
                      className="order-slip-button"
                      type="button"
                      onClick={() => {
                        setBankSlipOrder(order)
                        setError('')
                        window.scrollTo({ top: 0, behavior: 'smooth' })
                      }}
                    >
                      Ghi phiếu gửi Admin
                    </button>
                  )}
                  {order.channel === 'ONLINE' && ['PENDING', 'CONFIRMED'].includes(order.status) && (
                    <button
                      className="order-cancel-button"
                      type="button"
                      disabled={cancellingOrderId !== null || confirmingDeliveryOrderId !== null}
                      onClick={() => cancelOrder(order.id)}
                    >
                      {cancellingOrderId === order.id ? 'Đang hủy...' : 'Hủy đơn'}
                    </button>
                  )}
                  {order.channel === 'ONLINE' && order.status === 'SHIPPED' && (
                    <button
                      className="order-confirm-delivery-button"
                      type="button"
                      disabled={cancellingOrderId !== null || confirmingDeliveryOrderId !== null}
                      onClick={() => confirmDelivery(order.id)}
                    >
                      {confirmingDeliveryOrderId === order.id ? 'Đang xác nhận...' : 'Xác nhận đã nhận hàng'}
                    </button>
                  )}
                </div>
              </div>
              <section className="order-status-history" aria-label="Lịch sử trạng thái đơn hàng">
                <h3>Tiến trình đơn hàng</h3>
                {order.statusHistory?.length > 0
                  ? (
                    <ol>
                      {order.statusHistory.map((entry, index) => (
                        <li className={index === order.statusHistory.length - 1 ? 'current' : ''} key={`${entry.status}-${entry.changedAt}`}>
                          <span className="order-history-marker" aria-hidden="true" />
                          <div>
                            <strong>{orderStatusLabels[entry.status] || entry.status}</strong>
                            <time dateTime={entry.changedAt}>{new Date(entry.changedAt).toLocaleString('vi-VN')}</time>
                          </div>
                        </li>
                      ))}
                    </ol>
                  )
                  : <p>Đơn cũ chưa có dữ liệu lịch sử chi tiết. Các thay đổi trạng thái tiếp theo sẽ được ghi lại.</p>}
              </section>
              <h3 className="order-section-title">▣ Sản phẩm đã đặt</h3>
              <div className="order-product-list">
                {order.items.map((item) => (
                  <article className="order-product" key={`${order.id}-${item.variantId}`}>
                    <div className="order-product-image">
                      {item.imageUrl && <img src={item.imageUrl} alt="" loading="lazy" />}
                    </div>
                    <div className="order-product-info">
                      <strong>{item.productName}</strong>
                      <span>Màu: {item.color} · Phiên bản: {item.storage}</span>
                      <span>Số lượng: {item.quantity}</span>
                    </div>
                    <strong className="order-product-price">{formatPrice(item.lineTotal)}</strong>
                  </article>
                ))}
              </div>
              <div className="order-information-grid">
                <section className="order-information-card">
                  <h3>⌖ Địa chỉ giao hàng</h3>
                  <strong>{order.recipientName}</strong>
                  <span>{order.channel === 'COUNTER' ? 'Khách mua tại quầy' : order.shippingAddress}</span>
                </section>
                <section className="order-information-card">
                  <h3>☎ Số điện thoại</h3>
                  <span>{order.phone}</span>
                </section>
              </div>
              {order.customerNote && <p className="order-customer-note">Ghi chú giao hàng: {order.customerNote}</p>}
              <section className="order-payment-information">
                <div>
                  <strong>Phương thức thanh toán:</strong> {paymentMethodLabels[order.paymentMethod] || order.paymentMethod}
                </div>
                {order.paymentMethod === 'COD' && <span>Thanh toán khi nhận hàng</span>}
              </section>
              <div className="order-price-breakdown">
                <div><span>Tiền hàng</span><strong>{formatPrice(itemSubtotal)}</strong></div>
                {order.channel === 'ONLINE' && <div><span>Phí giao hàng</span><strong>Miễn phí</strong></div>}
                {order.couponCode && (
                  <div className="order-discount">
                    <span>Voucher · {order.couponCode}</span>
                    <strong>−{formatPrice(order.discountAmount)}</strong>
                  </div>
                )}
                <div className="order-total"><span>Tổng tiền</span><strong>{formatPrice(order.totalAmount)}</strong></div>
              </div>
            </article>
          )
        })}
      </div>
      {!loading && !error && filteredOrders.length > 0 && totalOrderPages >= 1 && (
        <nav className="reviews-pagination" aria-label="Phân trang lịch sử đơn hàng">
          <button
            type="button"
            className="reviews-page-arrow"
            aria-label="Trang đơn hàng trước"
            disabled={safeOrderPage === 0}
            onClick={() => goToOrderPage(safeOrderPage - 1)}
          >
            ‹
          </button>
          <div className="reviews-page-list">
            {orderPageItems.map((item, index) => (
              item === 'ellipsis' ? (
                <span key={`order-ellipsis-${index}`} className="reviews-page-ellipsis" aria-hidden="true">…</span>
              ) : (
                <button
                  key={item}
                  type="button"
                  className={`reviews-page-num${item === safeOrderPage ? ' is-active' : ''}`}
                  aria-current={item === safeOrderPage ? 'page' : undefined}
                  onClick={() => goToOrderPage(item)}
                >
                  {item + 1}
                </button>
              )
            ))}
          </div>
          <button
            type="button"
            className="reviews-page-arrow"
            aria-label="Trang đơn hàng sau"
            disabled={safeOrderPage >= totalOrderPages - 1}
            onClick={() => goToOrderPage(safeOrderPage + 1)}
          >
            ›
          </button>
          <span className="reviews-page-info">Trang {safeOrderPage + 1}/{totalOrderPages}</span>
        </nav>
      )}
    </section>
  )
}

function AuthPage({ mode }) {
  const isRegister = mode === 'register'
  const navigate = useNavigate()
  const location = useLocation()
  const { login, register } = useAuth()
  const [form, setForm] = useState({ fullName: '', email: '', password: '', confirmPassword: '' })
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  function updateField(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }))
  }

  async function submit(event) {
    event.preventDefault()
    setError('')

    if (isRegister && form.password !== form.confirmPassword) {
      setError('Mật khẩu nhập lại không khớp.')
      return
    }

    setSubmitting(true)

    try {
      if (isRegister) {
        await register({
          fullName: form.fullName,
          email: form.email,
          password: form.password,
        })
      } else {
        await login({ email: form.email, password: form.password })
      }
      const returnTo = location.state?.returnTo
      const destination = typeof returnTo === 'string'
        && returnTo.startsWith('/')
        && !returnTo.startsWith('//')
        ? returnTo
        : '/'
      navigate(destination, { replace: true })
    } catch (requestError) {
      const status = requestError.response?.status
      if (status === 401) {
        setError(isRegister
          ? 'Phiên xác thực không hợp lệ. Vui lòng tải lại trang và thử đăng ký lại.'
          : 'Email hoặc mật khẩu không chính xác.')
      } else if (status === 409) {
        setError('Email này đã được đăng ký.')
      } else {
        setError(requestError.response?.data?.detail || 'Không thể xử lý yêu cầu. Vui lòng thử lại.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="auth-page">
      <div className="auth-card">
        <p className="eyebrow">TÀI KHOẢN PHONESTORE</p>
        <h1>{isRegister ? 'Tạo tài khoản' : 'Chào mừng trở lại'}</h1>
        <p className="auth-intro">
          {isRegister ? 'Đăng ký để lưu lại trải nghiệm mua sắm của bạn.' : 'Đăng nhập để tiếp tục mua sắm.'}
        </p>
        <form className="auth-form" onSubmit={submit}>
          {isRegister && (
            <label>
              Họ và tên
              <input
                autoComplete="name"
                name="fullName"
                required
                maxLength={120}
                value={form.fullName}
                onChange={updateField}
              />
            </label>
          )}
          <label>
            Email
            <input
              autoComplete="email"
              name="email"
              type="email"
              required
              maxLength={254}
              value={form.email}
              onChange={updateField}
            />
          </label>
          <label>
            Mật khẩu
            <input
              autoComplete={isRegister ? 'new-password' : 'current-password'}
              name="password"
              type="password"
              required
              minLength={isRegister ? 8 : undefined}
              maxLength={72}
              value={form.password}
              onChange={updateField}
            />
            {isRegister && <span className="field-hint">Tối thiểu 8 ký tự.</span>}
          </label>
          {!isRegister && (
            <div className="forgot-password-row">
              <NavLink to="/forgot-password">Quên mật khẩu?</NavLink>
            </div>
          )}
          {isRegister && (
            <label>
              Nhập lại mật khẩu
              <input
                autoComplete="new-password"
                name="confirmPassword"
                type="password"
                required
                minLength={8}
                maxLength={72}
                value={form.confirmPassword}
                onChange={updateField}
              />
            </label>
          )}
          {error && <p className="auth-error" role="alert">{error}</p>}
          <button className="primary-button auth-submit" type="submit" disabled={submitting}>
            {submitting ? 'Đang xử lý...' : isRegister ? 'Đăng ký' : 'Đăng nhập'}
          </button>
        </form>
        <p className="auth-switch">
          {isRegister ? 'Đã có tài khoản?' : 'Chưa có tài khoản?'}
          {' '}
          <NavLink to={isRegister ? '/login' : '/register'} state={location.state}>
            {isRegister ? 'Đăng nhập' : 'Đăng ký'}
          </NavLink>
        </p>
      </div>
    </section>
  )
}

function App() {
  const [apiStatus, setApiStatus] = useState({
    state: 'checking',
    label: 'đang kiểm tra',
    detail: 'Đang kết nối máy chủ (lần đầu có thể mất 30–60 giây)...',
  })

  useEffect(() => {
    let active = true
    let retryTimer = null
    const maxAttempts = 10

    function checkHealth(attempt) {
      apiClient.get('/health', { timeout: 12000 })
        .then(({ data }) => {
          if (active) {
            setApiStatus({
              state: 'connected',
              label: 'đã kết nối',
              detail: `${data.service} ${data.status}`,
            })
          }
        })
        .catch(() => {
          if (!active) return
          if (attempt < maxAttempts) {
            retryTimer = window.setTimeout(() => checkHealth(attempt + 1), 4000)
          } else {
            setApiStatus({
              state: 'disconnected',
              label: 'chưa kết nối',
              detail: 'Không thể kết nối tới máy chủ. Vui lòng thử tải lại trang.',
            })
          }
        })
    }

    checkHealth(1)

    return () => {
      active = false
      if (retryTimer) window.clearTimeout(retryTimer)
    }
  }, [])

  return (
    <BrowserRouter>
      <AuthProvider>
        <CartProvider>
          <StoreLayout apiStatus={apiStatus} />
        </CartProvider>
      </AuthProvider>
    </BrowserRouter>
  )
}

export default App
