import { Navigate, Outlet, Route, Routes, Link, useLocation, useNavigate } from 'react-router-dom'
import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react'
import {
  ApiClientError,
  adminApi,
  type AdminOwnerResponse,
  type AdminPropertyResponse,
  type AdminRoomResponse,
  type AdminUserResponse,
  type InvoiceResponse,
  type AdminAuditLogResponse,
  type ModerationFlagResponse,
  type PageResponse,
  type Role,
  type RoomStatus,
} from './api'
import { useSession } from './auth/useSession'
import { ProtectedRoute } from './auth/ProtectedRoute'

const navItems = [
  { label: 'Tổng quan', path: '/app', icon: 'grid' },
  { label: 'Người dùng', path: '/app/users', icon: 'users' },
  { label: 'Chủ trọ', path: '/app/owners', icon: 'owner' },
  { label: 'Nhà trọ & phòng', path: '/app/properties', icon: 'building' },
  { label: 'Hóa đơn', path: '/app/invoices', icon: 'file' },
  { label: 'Kiểm soát dữ liệu', path: '/app/moderation', icon: 'shield' },
  { label: 'Nhật ký hoạt động', path: '/app/activity', icon: 'clock' },
  { label: 'Cài đặt hệ thống', path: '/app/settings', icon: 'settings' },
] as const

function Icon({ name }: { name: (typeof navItems)[number]['icon'] | 'menu' | 'logout' }) {
  const icons: Record<string, string> = {
    grid: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
    users: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75',
    owner: 'M12 12a5 5 0 1 0 0-10 5 5 0 0 0 0 10ZM3 22a9 9 0 0 1 18 0',
    building: 'M4 21V4l8-2 8 2v17M8 8h.01M12 8h.01M16 8h.01M8 12h.01M12 12h.01M16 12h.01M9 21v-5h6v5',
    file: 'M6 2h8l4 4v16H6zM14 2v5h5M9 13h6M9 17h6',
    shield: 'M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z',
    clock: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20ZM12 6v6l4 2',
    settings: 'M12 15.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7ZM19.4 15a2 2 0 0 0 .34 2l.06.06-1.42 1.42-.06-.06A2 2 0 0 0 16 18.08V20h-2v-1.92a2 2 0 0 0-2.32-.66l-.06.06-1.42-1.42.06-.06A2 2 0 0 0 10.6 14H8v-2h2.6a2 2 0 0 0 .66-2.32l-.06-.06 1.42-1.42.06.06A2 2 0 0 0 14 8.92V7h2v1.92a2 2 0 0 0 2.32.66l.06-.06 1.42 1.42-.06.06A2 2 0 0 0 19.4 12H22v2h-2.6Z',
    menu: 'M4 6h16M4 12h16M4 18h16',
    logout: 'M10 17l5-5-5-5M15 12H3M15 3h5v18h-5',
  }
  return <svg aria-hidden="true" className="icon" fill="none" height="20" viewBox="0 0 24 24" width="20"><path d={icons[name]} stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" /></svg>
}

function PageIntro({ eyebrow, title, description }: { eyebrow: string; title: string; description: string }) {
  return <div className="page-intro"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{description}</p></div></div>
}

function Loading({ label = 'Đang tải dữ liệu...' }: { label?: string }) {
  return <div className="page-loading" role="status">{label}</div>
}

function ErrorState({ error, onRetry }: { error: ApiClientError | string; onRetry?: () => void }) {
  const message = typeof error === 'string' ? error : error.message
  return <section className="state-card"><h2>Không thể tải dữ liệu</h2><p>{message}</p>{onRetry && <button className="button button--primary" onClick={onRetry} type="button">Thử lại</button>}</section>
}

function EmptyState({ title, description }: { title: string; description: string }) {
  return <section className="state-card"><h2>{title}</h2><p>{description}</p></section>
}

function Pagination<T>({ page, onChange }: { page: PageResponse<T>; onChange: (page: number) => void }) {
  return <nav className="page-navigation" aria-label="Phân trang">
    <span>Trang {page.page + 1} / {Math.max(page.totalPages, 1)} · {page.totalItems} bản ghi</span>
    <button className="button" disabled={page.page === 0} onClick={() => onChange(page.page - 1)} type="button">Trước</button>
    <button className="button" disabled={!page.hasNext} onClick={() => onChange(page.page + 1)} type="button">Tiếp</button>
  </nav>
}

function AppLayout() {
  const { user, logout } = useSession()
  const location = useLocation()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const pageTitle = navItems.find((item) => item.path === location.pathname)?.label ?? 'Dashboard'
  return <div className="dashboard-shell">
    {menuOpen && <button aria-label="Đóng menu" className="sidebar-backdrop" onClick={() => setMenuOpen(false)} type="button" />}
    <aside className={`sidebar ${menuOpen ? 'sidebar--open' : ''}`}>
      <div className="brand"><div className="brand-mark">T</div><div><strong>TroHub</strong><span>Quản trị hệ thống</span></div></div>
      <nav className="sidebar-nav" aria-label="Điều hướng quản trị">
        {navItems.map((item) => <Link key={item.path} className={`nav-item ${location.pathname === item.path ? 'nav-item--active' : ''}`} onClick={() => setMenuOpen(false)} to={item.path}><Icon name={item.icon as never} /><span>{item.label}</span></Link>)}
      </nav>
      <div className="sidebar-footer"><div className="user-avatar">{user?.fullName.charAt(0).toUpperCase() ?? 'A'}</div><div className="user-summary"><strong>{user?.fullName ?? user?.username}</strong><span>System ADMIN</span></div><button aria-label="Đăng xuất" className="logout-button" onClick={() => void logout()} type="button"><Icon name="logout" /></button></div>
    </aside>
    <div className="main-area">
      <header className="topbar"><button aria-label="Mở menu" className="mobile-menu-button" onClick={() => setMenuOpen(true)} type="button"><Icon name="menu" /></button><div className="breadcrumb"><strong>{pageTitle}</strong></div><button className="role-badge" onClick={() => navigate('/app/settings')} type="button">System ADMIN</button></header>
      <main className="content"><Outlet /></main>
    </div>
  </div>
}

function OverviewPage() {
  const [data, setData] = useState<Awaited<ReturnType<typeof adminApi.overview>> | null>(null)
  const [error, setError] = useState<ApiClientError | null>(null)
  const [loading, setLoading] = useState(true)
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { setData(await adminApi.overview()) } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải tổng quan.', 'unknown')) } finally { setLoading(false) }
  }, [])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="System overview" title="Tổng quan nền tảng" description="Số liệu quản trị được lấy trực tiếp từ Backend." />
    {loading ? <Loading /> : error ? <ErrorState error={error} onRetry={() => void load()} /> : data && <section className="overview-grid">
      <Metric label="Tài khoản" value={data.totalUsers} />
      <Metric label="Chủ trọ" value={data.totalOwners} />
      <Metric label="Tài khoản bị khóa" value={data.lockedUsers} />
      <Metric label="Khách thuê" value={data.totalTenants} />
      <Metric label="Nhà trọ" value={data.totalProperties} />
      <Metric label="Phòng" value={data.totalRooms} />
      <Metric label="Phòng đang thuê" value={data.activeRooms} />
      <Metric label="Hợp đồng" value={data.totalContracts} />
      <Metric label="Hợp đồng ACTIVE" value={data.activeContracts} />
      <Metric label="Hóa đơn" value={data.totalInvoices} />
      <Metric label="Doanh thu ghi nhận" value={formatCurrency(data.recordedRevenue)} />
      <Metric label="Cờ kiểm soát mở" value={data.openModerationFlags} />
    </section>}
  </>
}

function Metric({ label, value }: { label: string; value: number | string }) {
  return <div className="metric-card"><span>{label}</span><strong>{typeof value === 'number' ? value.toLocaleString('vi-VN') : value}</strong></div>
}

function UsersPage() {
  const [data, setData] = useState<PageResponse<AdminUserResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [role, setRole] = useState<Role | ''>('')
  const [enabled, setEnabled] = useState<'all' | 'active' | 'locked'>('all')
  const [error, setError] = useState<ApiClientError | null>(null)
  const [message, setMessage] = useState('')
  const load = useCallback(async () => {
    setError(null)
    try { setData(await adminApi.users({ search, role: role || undefined, enabled: enabled === 'all' ? undefined : enabled === 'active', page, size: 20 })) } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải người dùng.', 'unknown')) }
  }, [enabled, page, role, search])
  useEffect(() => { void load() }, [load])
  const setStatus = async (user: AdminUserResponse, next: boolean) => {
    if (!window.confirm(`${next ? 'Mở khóa' : 'Khóa'} tài khoản ${user.username}?`)) return
    try { await adminApi.setUserEnabled(user.id, next); setMessage(next ? 'Đã mở khóa tài khoản.' : 'Đã khóa tài khoản.'); await load() } catch (reason) { setMessage(reason instanceof ApiClientError ? reason.message : 'Không thể cập nhật tài khoản.') }
  }
  const remove = async (user: AdminUserResponse) => {
    if (!window.confirm(`Xóa tài khoản ${user.username}? Thao tác này chỉ soft-delete tài khoản.`)) return
    try { await adminApi.deleteUser(user.id); setMessage('Đã soft-delete tài khoản.'); await load() } catch (reason) { setMessage(reason instanceof ApiClientError ? reason.message : 'Không thể xóa tài khoản.') }
  }
  return <>
    <PageIntro eyebrow="User management" title="Người dùng" description="Quản lý tài khoản, trạng thái kích hoạt và phân loại vai trò." />
    {message && <div className="form-message form-message--info" role="status">{message}</div>}
    <div className="resource-toolbar">
      <input className="toolbar-input" onChange={(event) => { setSearch(event.target.value); setPage(0) }} placeholder="Tìm tên, username, email, số điện thoại..." value={search} />
      <select className="toolbar-select" onChange={(event) => { setRole(event.target.value as Role | ''); setPage(0) }} value={role}><option value="">Tất cả role</option><option value="ADMIN">ADMIN</option><option value="USER">USER</option></select>
      <select className="toolbar-select" onChange={(event) => { setEnabled(event.target.value as 'all' | 'active' | 'locked'); setPage(0) }} value={enabled}><option value="all">Tất cả trạng thái</option><option value="active">Đang hoạt động</option><option value="locked">Đã khóa</option></select>
    </div>
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Không có tài khoản phù hợp" description="Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm." /> : <DataTable headers={['Tài khoản', 'Họ tên', 'Role', 'Trạng thái', 'Thao tác']}>
      {data.items.map((user) => <tr key={user.id}><td><strong>{user.username}</strong><small>{user.email || 'Không có email'}</small></td><td>{user.fullName}</td><td><StatusPill label={user.role} tone={user.role === 'ADMIN' ? 'info' : 'neutral'} /></td><td><StatusPill label={user.enabled ? 'Hoạt động' : 'Đã khóa'} tone={user.enabled ? 'success' : 'danger'} /></td><td>{user.role !== 'ADMIN' && <div className="table-actions"><button className="text-button" onClick={() => void setStatus(user, !user.enabled)} type="button">{user.enabled ? 'Khóa' : 'Mở khóa'}</button><button className="danger-button" onClick={() => void remove(user)} type="button">Xóa</button></div>}</td></tr>)}
    </DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
  </>
}

function OwnersPage() {
  const [data, setData] = useState<PageResponse<AdminOwnerResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [error, setError] = useState<ApiClientError | null>(null)
  const load = useCallback(async () => { setError(null); try { setData(await adminApi.owners({ search, page, size: 20 })) } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải chủ trọ.', 'unknown')) } }, [page, search])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Owner management" title="Chủ trọ" description="Danh sách OWNER thực tế theo membership và dữ liệu sở hữu." />
    <div className="resource-toolbar"><input className="toolbar-input" onChange={(event) => { setSearch(event.target.value); setPage(0) }} placeholder="Tìm chủ trọ..." value={search} /></div>
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Chưa có chủ trọ" description="Chưa có tài khoản nào giữ role OWNER trong property membership." /> : <DataTable headers={['Chủ trọ', 'Liên hệ', 'Nhà trọ', 'Phòng', 'Trạng thái']}>{data.items.map((owner) => <tr key={owner.id}><td><strong>{owner.fullName}</strong><small>{owner.username}</small></td><td>{owner.phone || owner.email || '—'}</td><td>{owner.propertyCount}</td><td>{owner.roomCount}</td><td><StatusPill label={owner.enabled ? 'Hoạt động' : 'Đã khóa'} tone={owner.enabled ? 'success' : 'danger'} /></td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
  </>
}

function PropertiesAndRoomsPage() {
  const [properties, setProperties] = useState<PageResponse<AdminPropertyResponse> | null>(null)
  const [rooms, setRooms] = useState<PageResponse<AdminRoomResponse> | null>(null)
  const [propertySearch, setPropertySearch] = useState('')
  const [roomSearch, setRoomSearch] = useState('')
  const [propertyPage, setPropertyPage] = useState(0)
  const [roomPage, setRoomPage] = useState(0)
  const [status, setStatus] = useState<RoomStatus | ''>('')
  const [error, setError] = useState<ApiClientError | null>(null)
  const load = useCallback(async () => {
    setError(null)
    try {
      const [propertyResult, roomResult] = await Promise.all([
        adminApi.properties({ search: propertySearch, page: propertyPage, size: 20 }),
        adminApi.rooms({ search: roomSearch, status: status || undefined, page: roomPage, size: 20 }),
      ])
      setProperties(propertyResult); setRooms(roomResult)
    } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải nhà trọ và phòng.', 'unknown')) }
  }, [propertyPage, propertySearch, roomPage, roomSearch, status])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Platform content" title="Nhà trọ & phòng" description="Giám sát dữ liệu của toàn bộ OWNER." />
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : <>
      <section className="section-panel"><div className="section-heading"><h2>Nhà trọ</h2><input className="toolbar-input" onChange={(event) => { setPropertySearch(event.target.value); setPropertyPage(0) }} placeholder="Tìm nhà trọ..." value={propertySearch} /></div>{properties && (properties.items.length ? <DataTable headers={['Nhà trọ', 'Địa chỉ', 'Chủ trọ', 'Phòng']} >{properties.items.map((property) => <tr key={property.id}><td><strong>{property.name}</strong><small>{property.id}</small></td><td>{property.address || '—'}</td><td>{property.ownerFullName || property.ownerUsername || 'Chưa xác định'}</td><td>{property.roomCount}</td></tr>)}</DataTable> : <EmptyState title="Không có nhà trọ" description="Không có dữ liệu nhà trọ phù hợp." />)}{properties && <Pagination page={properties} onChange={setPropertyPage} />}</section>
      <section className="section-panel"><div className="section-heading"><h2>Phòng</h2><div className="toolbar-inline"><input className="toolbar-input" onChange={(event) => { setRoomSearch(event.target.value); setRoomPage(0) }} placeholder="Tìm phòng..." value={roomSearch} /><select className="toolbar-select" onChange={(event) => { setStatus(event.target.value as RoomStatus | ''); setRoomPage(0) }} value={status}><option value="">Tất cả trạng thái</option><option value="AVAILABLE">AVAILABLE</option><option value="OCCUPIED">OCCUPIED</option><option value="MAINTENANCE">MAINTENANCE</option></select></div></div>{rooms && (rooms.items.length ? <DataTable headers={['Phòng', 'Nhà trọ', 'Giá', 'Trạng thái']} >{rooms.items.map((room) => <tr key={room.id}><td><strong>{room.code}</strong><small>{room.block ? `Block ${room.block}` : 'Không có block'}</small></td><td>{room.propertyName}</td><td>{formatCurrency(room.price)}</td><td><StatusPill label={room.status} tone={room.status === 'AVAILABLE' ? 'success' : room.status === 'OCCUPIED' ? 'info' : 'warning'} /></td></tr>)}</DataTable> : <EmptyState title="Không có phòng" description="Không có dữ liệu phòng phù hợp." />)}{rooms && <Pagination page={rooms} onChange={setRoomPage} />}</section>
    </>}
  </>
}

function InvoicesPage() {
  const [data, setData] = useState<PageResponse<InvoiceResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<InvoiceResponse['status'] | ''>('')
  const [error, setError] = useState<ApiClientError | null>(null)
  const load = useCallback(async () => { setError(null); try { setData(await adminApi.invoices({ search, status: status || undefined, page, size: 20 })) } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải hóa đơn.', 'unknown')) } }, [page, search, status])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Invoice management" title="Hóa đơn toàn hệ thống" description="Xem dữ liệu hóa đơn và trạng thái thanh toán trên mọi nhà trọ." />
    <div className="resource-toolbar"><input className="toolbar-input" onChange={(event) => { setSearch(event.target.value); setPage(0) }} placeholder="Tìm theo nhà trọ, phòng hoặc ghi chú..." value={search} /><select className="toolbar-select" onChange={(event) => { setStatus(event.target.value as InvoiceResponse['status'] | ''); setPage(0) }} value={status}><option value="">Tất cả trạng thái</option><option value="DRAFT">DRAFT</option><option value="ISSUED">ISSUED</option><option value="PARTIALLY_PAID">PARTIALLY_PAID</option><option value="PAID">PAID</option><option value="CANCELLED">CANCELLED</option></select></div>
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Chưa có hóa đơn" description="Không có hóa đơn phù hợp bộ lọc." /> : <DataTable headers={['Mã hóa đơn', 'Nhà trọ / phòng', 'Kỳ', 'Tổng tiền', 'Còn lại', 'Trạng thái']}>{data.items.map((invoice) => <tr key={invoice.id}><td><strong>{invoice.id}</strong></td><td>{invoice.propertyId}<small>{invoice.roomCode}</small></td><td>{invoice.period}</td><td>{formatCurrency(invoice.totalAmount)}</td><td>{formatCurrency(invoice.remainingAmount)}</td><td><StatusPill label={invoice.status} tone={invoice.status === 'PAID' ? 'success' : invoice.status === 'CANCELLED' ? 'danger' : 'info'} /></td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
  </>
}

function UnavailablePage({ title, description }: { title: string; description: string }) {
  return <><PageIntro eyebrow="Chưa triển khai" title={title} description={description} /><EmptyState title="Backend chưa cung cấp API" description="Chức năng này không được hardcode hoặc giả lập dữ liệu." /></>
}

function ModerationPage() {
  const [data, setData] = useState<PageResponse<ModerationFlagResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [error, setError] = useState<ApiClientError | null>(null)
  const [message, setMessage] = useState('')
  const load = useCallback(async () => {
    setError(null)
    try { setData(await adminApi.moderation({ page, size: 20 })) } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải danh sách kiểm soát.', 'unknown')) }
  }, [page])
  useEffect(() => { void load() }, [load])
  const resolve = async (flag: ModerationFlagResponse) => {
    const reason = window.prompt('Nhập lý do xử lý cờ kiểm soát:')
    if (reason === null) return
    try { await adminApi.resolveModeration(flag.id, reason); setMessage('Đã xử lý cờ kiểm soát.'); await load() } catch (reasonError) { setMessage(reasonError instanceof ApiClientError ? reasonError.message : 'Không thể xử lý cờ kiểm soát.') }
  }
  return <>
    <PageIntro eyebrow="Moderation" title="Kiểm soát dữ liệu" description="Danh sách cờ kiểm soát do hệ thống hoặc quản trị viên ghi nhận; không sử dụng AI hoặc dữ liệu giả." />
    {message && <div className="form-message form-message--info" role="status">{message}</div>}
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Không có cờ kiểm soát" description="Chưa có dữ liệu moderation cần xử lý." /> : <DataTable headers={['Đối tượng', 'Mức độ', 'Lý do', 'Trạng thái', 'Thao tác']}>{data.items.map((flag) => <tr key={flag.id}><td><strong>{flag.targetType}</strong><small>{flag.targetId || flag.userId || '—'}</small></td><td>{flag.severity}</td><td>{flag.reason}</td><td><StatusPill label={flag.status} tone={flag.status === 'RESOLVED' ? 'success' : 'warning'} /></td><td>{flag.status !== 'RESOLVED' && <button className="text-button" onClick={() => void resolve(flag)} type="button">Xử lý</button>}</td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
  </>
}

function ActivityPage() {
  const [data, setData] = useState<PageResponse<AdminAuditLogResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [error, setError] = useState<ApiClientError | null>(null)
  const load = useCallback(async () => { setError(null); try { setData(await adminApi.activity({ page, size: 20 })) } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải nhật ký.', 'unknown')) } }, [page])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Audit log" title="Nhật ký hoạt động" description="Ghi nhận các thao tác quản trị nhạy cảm." />
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Chưa có nhật ký" description="Các thao tác ADMIN sẽ được ghi sau khi thực hiện." /> : <DataTable headers={['Thời gian', 'Người thực hiện', 'Hành động', 'Đối tượng', 'Lý do']}>{data.items.map((log) => <tr key={log.id}><td>{new Date(log.createdAt).toLocaleString('vi-VN')}</td><td>{log.actorUsername || '—'}</td><td>{log.action}</td><td><strong>{log.targetType}</strong><small>{log.targetId || '—'}</small></td><td>{log.reason || '—'}</td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
  </>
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

function DataTable({ headers, children }: { headers: string[]; children: ReactNode }) {
  return <section className="room-table-card"><div className="room-table-wrap"><table className="room-table"><thead><tr>{headers.map((header) => <th key={header}>{header}</th>)}</tr></thead><tbody>{children}</tbody></table></div></section>
}

function StatusPill({ label, tone }: { label: string; tone: 'success' | 'danger' | 'info' | 'warning' | 'neutral' }) {
  return <span className={`status-pill status-pill--${tone}`}>{label}</span>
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
        <Route element={<ModerationPage />} path="moderation" />
        <Route element={<ActivityPage />} path="activity" />
        <Route element={<UnavailablePage title="Cài đặt hệ thống" description="Không hiển thị secret hoặc cấu hình nhạy cảm trên Dashboard." />} path="settings" />
      </Route>
    </Route>
    <Route element={<Navigate replace to="/login" />} path="/" />
  </Routes>
}
