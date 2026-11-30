import { Navigate, Outlet, Route, Routes, Link, useLocation } from 'react-router-dom'
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { ApiClientError, adminApi } from './api'
import type { AdminOverviewResponse } from './api/types'
import { useSession } from './auth/useSession'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { ActivityPage, InvoicesPage, OwnersPage, PropertiesAndRoomsPage, UsersPage } from './AdminPages'

const navItems = [
  { label: 'Tổng quan', path: '/app', icon: 'grid' },
  { label: 'Người dùng', path: '/app/users', icon: 'users' },
  { label: 'Chủ trọ', path: '/app/owners', icon: 'owner' },
  { label: 'Nhà trọ & phòng', path: '/app/properties', icon: 'building' },
  { label: 'Hóa đơn', path: '/app/invoices', icon: 'file' },
  { label: 'Nhật ký hoạt động', path: '/app/activity', icon: 'clock' },
] as const

function Icon({ name }: { name: (typeof navItems)[number]['icon'] | 'menu' | 'logout' }) {
  const icons: Record<string, string> = {
    grid: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
    users: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75',
    owner: 'M12 12a5 5 0 1 0 0-10 5 5 0 0 0 0 10ZM3 22a9 9 0 0 1 18 0',
    building: 'M4 21V4l8-2 8 2v17M8 8h.01M12 8h.01M16 8h.01M8 12h.01M12 12h.01M16 12h.01M9 21v-5h6v5',
    file: 'M6 2h8l4 4v16H6zM14 2v5h5M9 13h6M9 17h6',
    clock: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20ZM12 6v6l4 2',
    menu: 'M4 6h16M4 12h16M4 18h16',
    logout: 'M10 17l5-5-5-5M15 12H3M15 3h5v18h-5',
  }
  return <svg aria-hidden="true" className="icon" fill="none" height="20" viewBox="0 0 24 24" width="20"><path d={icons[name]} stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" /></svg>
}

function AppLayout() {
  const { user, logout } = useSession()
  const location = useLocation()
  const [menuOpen, setMenuOpen] = useState(false)
  const pageTitle = navItems.find((item) => item.path === location.pathname)?.label ?? 'Dashboard'
  const displayName = user?.fullName || user?.username || 'A'
  return <div className="dashboard-shell">
    {menuOpen && <button aria-label="Đóng menu" className="sidebar-backdrop" onClick={() => setMenuOpen(false)} type="button" />}
    <aside className={`sidebar ${menuOpen ? 'sidebar--open' : ''}`}>
      <div className="brand"><div className="brand-mark">T</div><div><strong>TroHub</strong><span>Quản trị hệ thống</span></div></div>
      <nav className="sidebar-nav" aria-label="Điều hướng quản trị">
        {navItems.map((item) => <Link key={item.path} className={`nav-item ${location.pathname === item.path ? 'nav-item--active' : ''}`} onClick={() => setMenuOpen(false)} to={item.path}><Icon name={item.icon} /><span>{item.label}</span></Link>)}
      </nav>
      <div className="sidebar-footer"><div className="user-avatar">{displayName.charAt(0).toUpperCase()}</div><div className="user-summary"><strong>{user?.fullName ?? user?.username}</strong><span>System ADMIN</span></div><button aria-label="Đăng xuất" className="logout-button" onClick={() => void logout()} type="button"><Icon name="logout" /></button></div>
    </aside>
    <div className="main-area">
      <header className="topbar"><button aria-label="Mở menu" className="mobile-menu-button" onClick={() => setMenuOpen(true)} type="button"><Icon name="menu" /></button><div className="breadcrumb"><strong>{pageTitle}</strong></div><span className="role-badge">System ADMIN</span></header>
      <main className="content"><Outlet /></main>
    </div>
  </div>
}

function OverviewPage() {
  const [data, setData] = useState<AdminOverviewResponse | null>(null)
  const [error, setError] = useState<ApiClientError | null>(null)
  const [loading, setLoading] = useState(true)
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { setData(await adminApi.overview()) }
    catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải tổng quan.', 'unknown')) }
    finally { setLoading(false) }
  }, [])
  useEffect(() => { void load() }, [load])
  return <>
    <div className="page-intro"><div><span className="eyebrow">System overview</span><h1>Tổng quan nền tảng</h1><p>Số liệu hệ thống từ backend: phòng đang thuê được tính theo phòng có hợp đồng ACTIVE; doanh thu theo khoản thanh toán đã ghi nhận.</p></div></div>
    {loading ? <div className="page-loading" role="status">Đang tải dữ liệu...</div> : error ? <section className="state-card"><h2>Không thể tải dữ liệu</h2><p>{error.message}</p><button className="button button--primary" onClick={() => void load()} type="button">Thử lại</button></section> : data && <section className="overview-grid">
      <Metric label="Tài khoản" value={data.totalUsers} />
      <Metric label="Chủ trọ" value={data.totalOwners} />
      <Metric label="Nhà trọ" value={data.totalProperties} />
      <Metric label="Phòng" value={data.totalRooms} />
      <Metric label="Phòng có hợp đồng ACTIVE" value={data.activeRooms} />
      <Metric label="Hóa đơn" value={data.totalInvoices} />
      <Metric label="Khoản thanh toán" value={data.totalPayments} />
      <Metric label="Tiền đã ghi nhận" value={formatCurrency(data.recordedPaymentAmount)} />
    </section>}
  </>
}

function Metric({ label, value }: { label: string; value: number | string }) {
  return <div className="metric-card"><span>{label}</span><strong>{typeof value === 'number' ? value.toLocaleString('vi-VN') : value}</strong></div>
}

function LoginPage() {
  const { user, isSubmitting, error, login, clearError } = useSession()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [validationError, setValidationError] = useState('')
  const location = useLocation()
  if (user?.role === 'ADMIN') return <Navigate replace to="/app" />
  const submit = async (event: FormEvent) => {
    event.preventDefault(); clearError()
    if (!username.trim() || !password) { setValidationError('Vui lòng nhập tài khoản và mật khẩu.'); return }
    setValidationError('')
    try { await login({ username: username.trim(), password }) } catch { /* SessionContext exposes the error. */ }
  }
  const message = validationError || (error?.kind === 'rate-limited' || error?.code === 1005
    ? 'Bạn đã đăng nhập sai quá nhiều lần. Vui lòng chờ 15 phút rồi thử lại.'
    : error?.kind === 'unauthenticated' ? 'Tên đăng nhập hoặc mật khẩu không đúng.'
      : error?.kind === 'network' ? 'Không thể kết nối đến máy chủ API.'
        : error ? error.message : '')
  const expired = (location.state as { reason?: string } | null)?.reason === 'session-expired'
  const adminOnly = (location.state as { reason?: string } | null)?.reason === 'admin-only'
  return <main className="auth-page"><section className="auth-panel"><div className="brand brand--auth"><div className="brand-mark">T</div><div><strong>TroHub</strong><span>Quản trị hệ thống</span></div></div><span className="eyebrow">Khu vực quản trị</span><h1>Đăng nhập ADMIN</h1><p className="auth-description">Chỉ tài khoản hệ thống có role ADMIN mới được truy cập Dashboard.</p>{expired && <div className="form-message form-message--info">Phiên đăng nhập đã hết hạn.</div>}{adminOnly && <div className="form-message form-message--error" role="alert">Tài khoản hiện tại không có role ADMIN.</div>}{message && <div className="form-message form-message--error" role="alert">{message}</div>}<form className="auth-form" onSubmit={submit}><label htmlFor="username">Tên đăng nhập</label><input autoComplete="username" disabled={isSubmitting} id="username" onChange={(event) => setUsername(event.target.value)} value={username} /><label htmlFor="password">Mật khẩu</label><input autoComplete="current-password" disabled={isSubmitting} id="password" onChange={(event) => setPassword(event.target.value)} type="password" value={password} /><button className="button button--primary button--full" disabled={isSubmitting} type="submit">{isSubmitting ? 'Đang đăng nhập...' : 'Đăng nhập'}</button></form></section></main>
}

function formatCurrency(value: number) {
  return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(value)
}

export default function App() {
  return <Routes>
    <Route element={<LoginPage />} path="/login" />
    <Route element={<ProtectedRoute />} path="/app">
      <Route element={<AppLayout />}>
        <Route element={<OverviewPage />} index />
        <Route element={<UsersPage />} path="users" />
        <Route element={<OwnersPage />} path="owners" />
        <Route element={<PropertiesAndRoomsPage />} path="properties" />
        <Route element={<InvoicesPage />} path="invoices" />
        <Route element={<ActivityPage />} path="activity" />
      </Route>
    </Route>
    <Route element={<Navigate replace to="/login" />} path="/" />
  </Routes>
}
