import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { ApiClientError, adminApi, type AdminAuditLogResponse, type AdminInvoiceDetailResponse, type AdminInvoiceListResponse, type AdminOwnerResponse, type AdminPropertyDetailResponse, type AdminPropertyResponse, type AdminRoomResponse, type AdminUserResponse, type InvoiceResponse, type PageResponse, type PropertyRole, type Role, type RoomStatus } from './api'
import type { AdminPlatformRoleRequest, AdminPropertyRoleRequest, AdminUserStatusRequest, AdminUserUpdateRequest } from './api/types'

function PageIntro({ eyebrow, title, description }: { eyebrow: string; title: string; description: string }) {
  return <div className="page-intro"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{description}</p></div></div>
}

function Loading() {
  return <div className="page-loading" role="status">Đang tải dữ liệu...</div>
}

function ErrorState({ error, onRetry }: { error: ApiClientError | string; onRetry?: () => void }) {
  return <section className="state-card"><h2>Không thể tải dữ liệu</h2><p>{typeof error === 'string' ? error : error.message}</p>{onRetry && <button className="button button--primary" onClick={onRetry} type="button">Thử lại</button>}</section>
}

function EmptyState({ title, description }: { title: string; description: string }) {
  return <section className="state-card"><h2>{title}</h2><p>{description}</p></section>
}

function Pagination<T>({ page, onChange }: { page: PageResponse<T>; onChange: (page: number) => void }) {
  return <nav className="page-navigation" aria-label="Phân trang">
    <span className="page-navigation__summary">Trang {page.page + 1} / {Math.max(page.totalPages, 1)} · {page.totalItems} bản ghi</span>
    <button className="button" disabled={page.page === 0} onClick={() => onChange(page.page - 1)} type="button">Trước</button>
    <button className="button" disabled={!page.hasNext} onClick={() => onChange(page.page + 1)} type="button">Tiếp</button>
  </nav>
}

function DataTable({ headers, children }: { headers: string[]; children: ReactNode }) {
  return <section className="room-table-card"><div className="room-table-wrap"><table className="room-table"><thead><tr>{headers.map((header) => <th key={header}>{header}</th>)}</tr></thead><tbody>{children}</tbody></table></div></section>
}

function StatusPill({ label, tone }: { label: string; tone: 'success' | 'danger' | 'info' | 'warning' | 'neutral' }) {
  return <span className={`status-pill status-pill--${tone}`}>{label}</span>
}

function Modal({ title, eyebrow = 'Quản trị hệ thống', children, onClose, wide = false }: { title: string; eyebrow?: string; children: ReactNode; onClose: () => void; wide?: boolean }) {
  return <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose() }}>
    <section aria-label={title} aria-modal="true" className="modal-card" role="dialog" style={wide ? { width: 'min(100%, 880px)' } : undefined}>
      <header className="modal-heading"><div><span className="eyebrow">{eyebrow}</span><h2>{title}</h2></div><button aria-label="Đóng" className="text-button" onClick={onClose} type="button">Đóng</button></header>
      {children}
    </section>
  </div>
}

function formatCurrency(value: number) {
  return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(value)
}

function errorMessage(error: unknown, fallback: string) {
  return error instanceof ApiClientError ? error.message : fallback
}

function confirmWithReason(action: string) {
  const reason = window.prompt(`Nhập lý do ${action} (bắt buộc):`)
  if (reason === null) return null
  if (!reason.trim()) {
    window.alert('Lý do không được để trống.')
    return null
  }
  if (!window.confirm(`Xác nhận ${action}? Lý do này sẽ được ghi vào nhật ký quản trị.`)) return null
  return { reason: reason.trim() }
}

function useAllProperties() {
  const [properties, setProperties] = useState<AdminPropertyResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<ApiClientError | null>(null)
  useEffect(() => {
    let active = true
    const load = async () => {
      try {
        const first = await adminApi.properties({ page: 0, size: 100 })
        const all = [...first.items]
        for (let page = 1; page < first.totalPages; page += 1) {
          all.push(...(await adminApi.properties({ page, size: 100 })).items)
        }
        if (active) setProperties(all)
      } catch (reason) {
        if (active) setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải danh sách nhà trọ.', 'unknown'))
      } finally {
        if (active) setLoading(false)
      }
    }
    void load()
    return () => { active = false }
  }, [])
  return { properties, loading, error }
}

type UserDialogKind = 'profile' | 'platform-role' | 'property-role'

function UserDialog({ user, kind, onClose, onSaved }: { user: AdminUserResponse; kind: UserDialogKind; onClose: () => void; onSaved: (user: AdminUserResponse) => void }) {
  const { properties, loading: propertiesLoading, error: propertiesError } = useAllProperties()
  const [fullName, setFullName] = useState(user.fullName)
  const [email, setEmail] = useState(user.email ?? '')
  const [phone, setPhone] = useState(user.phone ?? '')
  const [role, setRole] = useState<Role>(user.role)
  const [propertyId, setPropertyId] = useState(user.propertyRoles[0]?.propertyId ?? '')
  const [propertyRole, setPropertyRole] = useState<PropertyRole>(user.propertyRoles[0]?.role ?? 'MANAGER')
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (!reason.trim()) { setError('Vui lòng nhập lý do để ghi nhật ký quản trị.'); return }
    setSaving(true); setError('')
    try {
      let updated = user
      if (kind === 'profile') {
        const request: AdminUserUpdateRequest = { fullName: fullName.trim(), email: email.trim() || undefined, phone: phone.trim() || undefined, reason: reason.trim() }
        updated = await adminApi.updateUser(user.id, request)
      } else if (kind === 'platform-role') {
        const request: AdminPlatformRoleRequest = { role, reason: reason.trim() }
        updated = await adminApi.updatePlatformRole(user.id, request)
      } else {
        if (!propertyId) { setError('Vui lòng chọn nhà trọ.'); setSaving(false); return }
        const request: AdminPropertyRoleRequest = { role: propertyRole, reason: reason.trim() }
        const membership = await adminApi.updatePropertyRole(user.id, propertyId, request)
        updated = {
          ...user,
          propertyRoles: [
            ...user.propertyRoles.filter((item) => item.propertyId !== membership.propertyId),
            membership,
          ],
        }
      }
      onSaved(updated)
    } catch (reasonError) {
      setError(errorMessage(reasonError, 'Không thể lưu thay đổi.'))
    } finally { setSaving(false) }
  }

  const title = kind === 'profile' ? 'Chỉnh sửa thông tin người dùng' : kind === 'platform-role' ? 'Thay đổi system role' : 'Gán role theo nhà trọ'
  return <Modal title={title} onClose={onClose}>
    <form className="room-form" onSubmit={(event) => void submit(event)}>
      {kind === 'profile' && <>
        <label>Họ tên<input maxLength={100} onChange={(event) => setFullName(event.target.value)} required value={fullName} /></label>
        <label>Email<input maxLength={150} onChange={(event) => setEmail(event.target.value)} type="email" value={email} /></label>
        <label>Số điện thoại<input maxLength={20} onChange={(event) => setPhone(event.target.value)} value={phone} /></label>
      </>}
      {kind === 'platform-role' && <label>System role<select onChange={(event) => setRole(event.target.value as Role)} value={role}><option value="USER">USER</option><option value="ADMIN">ADMIN</option></select><small>ADMIN là quyền quản trị toàn hệ thống; OWNER/MANAGER là membership riêng.</small></label>}
      {kind === 'property-role' && <>
        <label>Nhà trọ<select disabled={propertiesLoading} onChange={(event) => {
          const nextPropertyId = event.target.value
          setPropertyId(nextPropertyId)
          setPropertyRole(user.propertyRoles.find((item) => item.propertyId === nextPropertyId)?.role ?? 'MANAGER')
        }} value={propertyId}><option value="">Chọn nhà trọ</option>{properties.map((property) => <option key={property.id} value={property.id}>{property.name}</option>)}</select></label>
        {propertiesError && <p className="form-message form-message--error">{propertiesError.message}</p>}
        <label>Property role<select onChange={(event) => setPropertyRole(event.target.value as PropertyRole)} value={propertyRole}><option value="OWNER">OWNER</option><option value="MANAGER">MANAGER</option></select><small>Quyền này chỉ áp dụng cho nhà trọ đã chọn, không thay đổi system role.</small></label>
      </>}
      <label>Lý do<textarea maxLength={500} onChange={(event) => setReason(event.target.value)} required value={reason} /></label>
      {error && <div className="form-message form-message--error" role="alert">{error}</div>}
      <div className="modal-actions"><button className="button" onClick={onClose} type="button">Hủy</button><button className="button button--primary" disabled={saving || (kind === 'property-role' && propertiesLoading)} type="submit">{saving ? 'Đang lưu...' : 'Lưu thay đổi'}</button></div>
    </form>
  </Modal>
}

export function UsersPage() {
  const [data, setData] = useState<PageResponse<AdminUserResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [role, setRole] = useState<Role | ''>('')
  const [enabled, setEnabled] = useState<'all' | 'active' | 'locked'>('all')
  const [error, setError] = useState<ApiClientError | null>(null)
  const [message, setMessage] = useState('')
  const [dialog, setDialog] = useState<{ user: AdminUserResponse; kind: UserDialogKind } | null>(null)
  const load = useCallback(async () => {
    setError(null)
    try { setData(await adminApi.users({ search, role: role || undefined, enabled: enabled === 'all' ? undefined : enabled === 'active', page, size: 20 })) }
    catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải người dùng.', 'unknown')) }
  }, [enabled, page, role, search])
  useEffect(() => { void load() }, [load])

  const setStatus = async (user: AdminUserResponse, next: boolean) => {
    const action = next ? 'mở khóa tài khoản' : 'khóa tài khoản'
    const request = confirmWithReason(action)
    if (!request) return
    try {
      const body: AdminUserStatusRequest = { ...request, enabled: next }
      await adminApi.setUserEnabled(user.id, body)
      setMessage(next ? 'Đã mở khóa tài khoản.' : 'Đã khóa tài khoản.')
      await load()
    } catch (reason) { setMessage(errorMessage(reason, 'Không thể cập nhật tài khoản.')) }
  }

  const remove = async (user: AdminUserResponse) => {
    const request = confirmWithReason(`soft-delete tài khoản ${user.username}`)
    if (!request) return
    try { await adminApi.deleteUser(user.id, request); setMessage('Đã soft-delete tài khoản.'); await load() }
    catch (reason) { setMessage(errorMessage(reason, 'Không thể xóa tài khoản.')) }
  }

  return <>
    <PageIntro eyebrow="User management" title="Người dùng" description="Chỉnh sửa hồ sơ, system role và vai trò OWNER/MANAGER theo từng nhà trọ. Các thay đổi nhạy cảm cần lý do và được ghi audit." />
    {message && <div className="form-message form-message--info" role="status">{message}</div>}
    <div className="resource-toolbar">
      <input className="toolbar-input" onChange={(event) => { setSearch(event.target.value); setPage(0) }} placeholder="Tìm tên, username, email, số điện thoại..." value={search} />
      <select className="toolbar-select" onChange={(event) => { setRole(event.target.value as Role | ''); setPage(0) }} value={role}><option value="">Tất cả system role</option><option value="ADMIN">ADMIN</option><option value="USER">USER</option></select>
      <select className="toolbar-select" onChange={(event) => { setEnabled(event.target.value as 'all' | 'active' | 'locked'); setPage(0) }} value={enabled}><option value="all">Tất cả trạng thái</option><option value="active">Đang hoạt động</option><option value="locked">Đã khóa</option></select>
    </div>
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Không có tài khoản phù hợp" description="Thử thay đổi bộ lọc hoặc từ khóa tìm kiếm." /> : <DataTable headers={['Tài khoản / hồ sơ', 'System role', 'Membership nhà trọ', 'Trạng thái', 'Thao tác']}>
      {data.items.map((user) => <tr key={user.id}>
        <td><strong>{user.username}</strong><small>{user.fullName}</small><small>{user.email || 'Không có email'}{user.phone ? ` · ${user.phone}` : ''}</small></td>
        <td><StatusPill label={user.role} tone={user.role === 'ADMIN' ? 'info' : 'neutral'} /></td>
        <td>{user.propertyRoles.length ? user.propertyRoles.map((item) => <small key={item.propertyId}>{item.propertyName}: <strong>{item.role}</strong></small>) : <small>Chưa có membership</small>}</td>
        <td><StatusPill label={user.enabled ? 'Hoạt động' : 'Đã khóa'} tone={user.enabled ? 'success' : 'danger'} /></td>
        <td><div className="table-actions"><button className="text-button" onClick={() => setDialog({ user, kind: 'profile' })} type="button">Hồ sơ</button><button className="text-button" onClick={() => setDialog({ user, kind: 'platform-role' })} type="button">System role</button><button className="text-button" onClick={() => setDialog({ user, kind: 'property-role' })} type="button">Property role</button>{user.role !== 'ADMIN' && <><button className="text-button" onClick={() => void setStatus(user, !user.enabled)} type="button">{user.enabled ? 'Khóa' : 'Mở khóa'}</button><button className="danger-button" onClick={() => void remove(user)} type="button">Xóa</button></>}</div></td>
      </tr>)}
    </DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
    {dialog && <UserDialog key={`${dialog.user.id}-${dialog.kind}`} kind={dialog.kind} onClose={() => setDialog(null)} onSaved={(updated) => { setDialog(null); setMessage('Đã lưu thay đổi.'); setData((current) => current && ({ ...current, items: current.items.map((item) => item.id === updated.id ? updated : item) })); void load() }} user={dialog.user} />}
  </>
}

export function OwnersPage() {
  const [data, setData] = useState<PageResponse<AdminOwnerResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [error, setError] = useState<ApiClientError | null>(null)
  const load = useCallback(async () => {
    setError(null)
    try { setData(await adminApi.owners({ search, page, size: 20 })) }
    catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải chủ trọ.', 'unknown')) }
  }, [page, search])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Owner management" title="Chủ trọ" description="Danh sách OWNER thực tế theo membership của các nhà trọ đang hoạt động." />
    <div className="resource-toolbar"><input className="toolbar-input" onChange={(event) => { setSearch(event.target.value); setPage(0) }} placeholder="Tìm chủ trọ..." value={search} /></div>
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Chưa có chủ trọ" description="Chưa có tài khoản nào giữ role OWNER trong property membership." /> : <DataTable headers={['Chủ trọ', 'Liên hệ', 'Nhà trọ', 'Phòng', 'Trạng thái']}>{data.items.map((owner) => <tr key={owner.id}><td><strong>{owner.fullName}</strong><small>{owner.username}</small></td><td>{owner.phone || owner.email || '—'}</td><td>{owner.propertyCount}</td><td>{owner.roomCount}</td><td><StatusPill label={owner.enabled ? 'Hoạt động' : 'Đã khóa'} tone={owner.enabled ? 'success' : 'danger'} /></td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
  </>
}

function PropertyDetails({ propertyId, onClose, onRoomSelected }: { propertyId: string; onClose: () => void; onRoomSelected: (room: AdminRoomResponse) => void }) {
  const [property, setProperty] = useState<AdminPropertyDetailResponse | null>(null)
  const [rooms, setRooms] = useState<PageResponse<AdminRoomResponse> | null>(null)
  const [roomPage, setRoomPage] = useState(0)
  const [error, setError] = useState<ApiClientError | null>(null)
  const [loading, setLoading] = useState(true)
  const load = useCallback(async () => {
    setError(null); setLoading(true)
    try {
      const [propertyResult, roomResult] = await Promise.all([
        adminApi.property(propertyId),
        adminApi.rooms({ propertyId, page: roomPage, size: 20 }),
      ])
      setProperty(propertyResult); setRooms(roomResult)
    } catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải thông tin nhà trọ.', 'unknown')) }
    finally { setLoading(false) }
  }, [propertyId, roomPage])
  useEffect(() => { void load() }, [load])
  const removeRoom = async (room: AdminRoomResponse) => {
    const reason = confirmWithReason(`soft-delete phòng ${room.code}`)
    if (!reason) return
    try { await adminApi.deleteRoom(room.id, reason); await load() }
    catch (failure) { setError(new ApiClientError(errorMessage(failure, 'Không thể xóa phòng.'), failure instanceof ApiClientError ? failure.kind : 'unknown')) }
  }
  return <Modal title={property?.name ?? 'Chi tiết nhà trọ'} onClose={onClose} wide>
    {loading ? <Loading /> : error ? <ErrorState error={error} onRetry={() => void load()} /> : property && <>
      <div className="form-grid"><p><strong>Địa chỉ</strong><br />{property.address || '—'}</p><p><strong>Chủ trọ</strong><br />{property.ownerFullName || property.ownerUsername || 'Chưa xác định'}</p><p><strong>Email chủ trọ</strong><br />{property.ownerEmail || '—'}</p><p><strong>Điện thoại chủ trọ</strong><br />{property.ownerPhone || '—'}</p><p><strong>Trạng thái</strong><br />{property.active ? 'Đang hoạt động' : 'Đã xóa mềm'}</p><p><strong>Mô tả</strong><br />{property.description || '—'}</p></div>
      <div className="section-panel"><div className="section-heading"><h2>Phòng ({rooms?.totalItems ?? 0})</h2></div>
        {!rooms || rooms.items.length === 0 ? <EmptyState title="Chưa có phòng" description="Nhà trọ này chưa có phòng hoạt động." /> : <DataTable headers={['Phòng', 'Giá', 'Trạng thái', 'Hợp đồng đang hiệu lực', 'Thao tác']}>{rooms.items.map((room) => <tr key={room.id}><td><button className="link-button" onClick={() => onRoomSelected(room)} type="button">{room.code}</button><small>{room.block ? `Block ${room.block}` : '—'}</small></td><td>{formatCurrency(room.price)}</td><td>{room.status}</td><td>{room.activeTenantName ? `${room.activeTenantName} · ${room.activeContractStartDate ?? ''}` : 'Không có'}</td><td><div className="table-actions"><button className="text-button" onClick={() => onRoomSelected(room)} type="button">Chi tiết</button><button className="danger-button" onClick={() => void removeRoom(room)} type="button">Xóa</button></div></td></tr>)}</DataTable>}
        {rooms && <Pagination page={rooms} onChange={setRoomPage} />}
      </div>
    </>}
  </Modal>
}

function RoomDetails({ room, onClose }: { room: AdminRoomResponse; onClose: () => void }) {
  return <Modal title={`Phòng ${room.code}`} onClose={onClose}>
    <div className="room-form">
      <p><strong>Nhà trọ:</strong> {room.propertyName}</p><p><strong>Trạng thái:</strong> {room.status}</p><p><strong>Giá thuê:</strong> {formatCurrency(room.price)}</p><p><strong>Diện tích:</strong> {room.areaM2 ?? '—'} m²</p><p><strong>Mô tả:</strong> {room.description || '—'}</p>
      <div className="section-panel"><h3>Hợp đồng ACTIVE</h3>{room.activeContractId ? <><p><strong>Người thuê:</strong> {room.activeTenantName || '—'}</p><p><strong>Ngày bắt đầu:</strong> {room.activeContractStartDate || '—'}</p><p><strong>Ngày kết thúc:</strong> {room.activeContractEndDate || 'Chưa xác định'}</p></> : <p>Không có hợp đồng đang hiệu lực.</p>}</div>
    </div>
  </Modal>
}

export function PropertiesAndRoomsPage() {
  const [properties, setProperties] = useState<PageResponse<AdminPropertyResponse> | null>(null)
  const [rooms, setRooms] = useState<PageResponse<AdminRoomResponse> | null>(null)
  const [propertySearch, setPropertySearch] = useState('')
  const [roomSearch, setRoomSearch] = useState('')
  const [propertyPage, setPropertyPage] = useState(0)
  const [roomPage, setRoomPage] = useState(0)
  const [status, setStatus] = useState<RoomStatus | ''>('')
  const [error, setError] = useState<ApiClientError | null>(null)
  const [message, setMessage] = useState('')
  const [selectedPropertyId, setSelectedPropertyId] = useState<string | null>(null)
  const [selectedRoom, setSelectedRoom] = useState<AdminRoomResponse | null>(null)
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
  const removeProperty = async (property: AdminPropertyResponse) => {
    const reason = confirmWithReason(`soft-delete nhà trọ ${property.name}`)
    if (!reason) return
    try { await adminApi.deleteProperty(property.id, reason); setMessage('Đã soft-delete nhà trọ; dữ liệu lịch sử được giữ lại.'); await load() }
    catch (failure) { setMessage(errorMessage(failure, 'Không thể xóa nhà trọ.')) }
  }
  const removeRoom = async (room: AdminRoomResponse) => {
    const reason = confirmWithReason(`soft-delete phòng ${room.code}`)
    if (!reason) return
    try { await adminApi.deleteRoom(room.id, reason); setMessage('Đã soft-delete phòng.'); await load() }
    catch (failure) { setMessage(errorMessage(failure, 'Không thể xóa phòng.')) }
  }
  return <>
    <PageIntro eyebrow="Platform content" title="Nhà trọ & phòng" description="Xem chi tiết nhà trọ/phòng và thực hiện soft-delete an toàn. Backend từ chối xóa khi còn hợp đồng hiệu lực hoặc dữ liệu chưa thanh toán." />
    {message && <div className="form-message form-message--info" role="status">{message}</div>}
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : <>
      <section className="section-panel"><div className="section-heading"><h2>Nhà trọ</h2><input className="toolbar-input" onChange={(event) => { setPropertySearch(event.target.value); setPropertyPage(0) }} placeholder="Tìm nhà trọ..." value={propertySearch} /></div>{!properties ? <Loading /> : properties.items.length ? <DataTable headers={['Nhà trọ', 'Địa chỉ', 'Chủ trọ', 'Phòng', 'Thao tác']}>{properties.items.map((property) => <tr key={property.id}><td><strong>{property.name}</strong><small>{property.id}</small></td><td>{property.address || '—'}</td><td>{property.ownerFullName || property.ownerUsername || 'Chưa xác định'}</td><td>{property.roomCount}</td><td><div className="table-actions"><button className="text-button" onClick={() => setSelectedPropertyId(property.id)} type="button">Chi tiết</button><button className="danger-button" onClick={() => void removeProperty(property)} type="button">Xóa</button></div></td></tr>)}</DataTable> : <EmptyState title="Không có nhà trọ" description="Không có dữ liệu nhà trọ phù hợp." />}{properties && <Pagination page={properties} onChange={setPropertyPage} />}</section>
      <section className="section-panel"><div className="section-heading"><h2>Phòng</h2><div className="toolbar-inline"><input className="toolbar-input" onChange={(event) => { setRoomSearch(event.target.value); setRoomPage(0) }} placeholder="Tìm phòng..." value={roomSearch} /><select className="toolbar-select" onChange={(event) => { setStatus(event.target.value as RoomStatus | ''); setRoomPage(0) }} value={status}><option value="">Tất cả trạng thái</option><option value="AVAILABLE">AVAILABLE</option><option value="OCCUPIED">OCCUPIED</option><option value="MAINTENANCE">MAINTENANCE</option></select></div></div>{!rooms ? <Loading /> : rooms.items.length ? <DataTable headers={['Phòng', 'Nhà trọ', 'Giá', 'Trạng thái', 'Thao tác']}>{rooms.items.map((room) => <tr key={room.id}><td><strong>{room.code}</strong><small>{room.block ? `Block ${room.block}` : 'Không có block'}</small></td><td>{room.propertyName}</td><td>{formatCurrency(room.price)}</td><td><StatusPill label={room.status} tone={room.status === 'AVAILABLE' ? 'success' : room.status === 'OCCUPIED' ? 'info' : 'warning'} /></td><td><div className="table-actions"><button className="text-button" onClick={() => setSelectedRoom(room)} type="button">Chi tiết</button><button className="danger-button" onClick={() => void removeRoom(room)} type="button">Xóa</button></div></td></tr>)}</DataTable> : <EmptyState title="Không có phòng" description="Không có dữ liệu phòng phù hợp." />}{rooms && <Pagination page={rooms} onChange={setRoomPage} />}</section>
    </>}
    {selectedPropertyId && <PropertyDetails propertyId={selectedPropertyId} onClose={() => setSelectedPropertyId(null)} onRoomSelected={setSelectedRoom} />}
    {selectedRoom && <RoomDetails onClose={() => setSelectedRoom(null)} room={selectedRoom} />}
  </>
}

function InvoiceDetails({ invoiceId, onClose, onCancelled }: { invoiceId: string; onClose: () => void; onCancelled: () => void }) {
  const [detail, setDetail] = useState<AdminInvoiceDetailResponse | null>(null)
  const [error, setError] = useState<ApiClientError | null>(null)
  const [loading, setLoading] = useState(true)
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { setDetail(await adminApi.invoice(invoiceId)) }
    catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải chi tiết hóa đơn.', 'unknown')) }
    finally { setLoading(false) }
  }, [invoiceId])
  useEffect(() => { void load() }, [load])
  const cancel = async () => {
    if (!detail) return
    const reason = confirmWithReason(`hủy hóa đơn ${detail.invoice.id}`)
    if (!reason) return
    try { await adminApi.cancelInvoice(invoiceId, reason); onCancelled() }
    catch (failure) { setError(new ApiClientError(errorMessage(failure, 'Không thể hủy hóa đơn.'), failure instanceof ApiClientError ? failure.kind : 'unknown')) }
  }
  return <Modal title="Chi tiết hóa đơn" onClose={onClose} wide>
    {loading ? <Loading /> : error ? <ErrorState error={error} onRetry={() => void load()} /> : detail && <>
      <div className="form-grid"><p><strong>Mã hóa đơn</strong><br />{detail.invoice.id}</p><p><strong>Nhà trọ / phòng</strong><br />{detail.propertyName} · {detail.invoice.roomCode}</p><p><strong>Chủ trọ</strong><br />{detail.ownerName || '—'} · {detail.ownerEmail || detail.ownerPhone || '—'}</p><p><strong>Người thuê</strong><br />{detail.tenantName || '—'}</p><p><strong>Kỳ / hạn thanh toán</strong><br />{detail.invoice.period} · {detail.invoice.dueDate || '—'}</p><p><strong>Trạng thái</strong><br />{detail.invoice.status}{detail.invoice.overdue ? ' · Quá hạn' : ''}</p><p><strong>Tổng / đã thu / còn lại</strong><br />{formatCurrency(detail.invoice.totalAmount)} / {formatCurrency(detail.invoice.paidAmount)} / {formatCurrency(detail.invoice.remainingAmount)}</p><p><strong>Ghi chú</strong><br />{detail.invoice.note || '—'}</p></div>
      <section className="section-panel"><h3>Khoản trên hóa đơn</h3>{detail.invoice.items?.length ? <DataTable headers={['Khoản mục', 'Mô tả', 'Số lượng', 'Đơn giá', 'Thành tiền']}>{detail.invoice.items.map((item) => <tr key={item.id}><td>{item.itemType}</td><td>{item.description}</td><td>{item.quantity}</td><td>{formatCurrency(item.unitPrice)}</td><td>{formatCurrency(item.amount)}</td></tr>)}</DataTable> : <p>Không có chi tiết khoản mục.</p>}</section>
      <section className="section-panel"><h3>Thanh toán đã ghi nhận</h3>{detail.payments.length ? <DataTable headers={['Thời gian', 'Phương thức', 'Số tiền', 'Ghi chú']}>{detail.payments.map((payment) => <tr key={payment.id}><td>{new Date(payment.paidAt).toLocaleString('vi-VN')}</td><td>{payment.method}</td><td>{formatCurrency(payment.amount)}</td><td>{payment.note || '—'}</td></tr>)}</DataTable> : <p>Chưa có khoản thanh toán.</p>}</section>
      <section className="section-panel"><h3>Giao dịch thanh toán online</h3>{detail.paymentTransactions.length ? <DataTable headers={['Thời gian', 'Cổng', 'Mã giao dịch', 'Trạng thái', 'Số tiền']}>{detail.paymentTransactions.map((transaction) => <tr key={transaction.id}><td>{new Date(transaction.createdAt).toLocaleString('vi-VN')}</td><td>{transaction.provider}</td><td>{transaction.txnRef}</td><td>{transaction.status}</td><td>{formatCurrency(transaction.amount)}</td></tr>)}</DataTable> : <p>Không có giao dịch online.</p>}</section>
      <div className="modal-actions">{detail.invoice.status !== 'CANCELLED' && detail.invoice.status !== 'PAID' && detail.invoice.paidAmount === 0 && <button className="danger-button" onClick={() => void cancel()} type="button">Hủy hóa đơn</button>}<button className="button" onClick={onClose} type="button">Đóng</button></div>
    </>}
  </Modal>
}

export function InvoicesPage() {
  const [data, setData] = useState<PageResponse<AdminInvoiceListResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<InvoiceResponse['status'] | ''>('')
  const [propertyId, setPropertyId] = useState('')
  const [period, setPeriod] = useState('')
  const [error, setError] = useState<ApiClientError | null>(null)
  const [selectedInvoiceId, setSelectedInvoiceId] = useState<string | null>(null)
  const { properties, loading: propertiesLoading, error: propertiesError } = useAllProperties()
  const load = useCallback(async () => {
    setError(null)
    try { setData(await adminApi.invoices({ search, status: status || undefined, propertyId: propertyId || undefined, period: period || undefined, page, size: 20 })) }
    catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải hóa đơn.', 'unknown')) }
  }, [page, period, propertyId, search, status])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Invoice management" title="Hóa đơn toàn hệ thống" description="Lọc hóa đơn theo nhà trọ, tháng, trạng thái và nội dung tìm kiếm; chi tiết không trả về payload IPN nhạy cảm." />
    <div className="resource-toolbar"><input className="toolbar-input" onChange={(event) => { setSearch(event.target.value); setPage(0) }} placeholder="Tìm theo ID, nhà trọ, phòng, chủ trọ, người thuê..." value={search} /><select className="toolbar-select" onChange={(event) => { setPropertyId(event.target.value); setPage(0) }} value={propertyId}><option value="">Tất cả nhà trọ</option>{properties.map((property) => <option key={property.id} value={property.id}>{property.name}</option>)}</select><input aria-label="Lọc theo tháng" className="toolbar-select" onChange={(event) => { setPeriod(event.target.value); setPage(0) }} type="month" value={period} /><select className="toolbar-select" onChange={(event) => { setStatus(event.target.value as InvoiceResponse['status'] | ''); setPage(0) }} value={status}><option value="">Tất cả trạng thái</option><option value="DRAFT">DRAFT</option><option value="ISSUED">ISSUED</option><option value="PARTIALLY_PAID">PARTIALLY_PAID</option><option value="PAID">PAID</option><option value="CANCELLED">CANCELLED</option></select></div>
    {propertiesError && <div className="form-message form-message--error" role="alert">{propertiesError.message}</div>}
    {propertiesLoading && <div className="page-loading" role="status">Đang tải bộ lọc nhà trọ...</div>}
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Chưa có hóa đơn" description="Không có hóa đơn phù hợp bộ lọc." /> : <DataTable headers={['Mã hóa đơn', 'Nhà trọ / phòng', 'Người thuê', 'Kỳ', 'Tổng / còn lại', 'Trạng thái', 'Thao tác']}>{data.items.map((invoice) => <tr key={invoice.id}><td><strong>{invoice.id}</strong></td><td>{invoice.propertyName}<small>{invoice.roomCode}</small></td><td>{invoice.tenantName || '—'}</td><td>{invoice.period}</td><td>{formatCurrency(invoice.totalAmount)}<small>Còn {formatCurrency(invoice.remainingAmount)}</small></td><td><StatusPill label={`${invoice.status}${invoice.overdue ? ' · Quá hạn' : ''}`} tone={invoice.status === 'PAID' ? 'success' : invoice.status === 'CANCELLED' ? 'danger' : invoice.overdue ? 'warning' : 'info'} /></td><td><button className="text-button" onClick={() => setSelectedInvoiceId(invoice.id)} type="button">Chi tiết</button></td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
    {selectedInvoiceId && <InvoiceDetails invoiceId={selectedInvoiceId} onCancelled={() => { setSelectedInvoiceId(null); void load() }} onClose={() => setSelectedInvoiceId(null)} />}
  </>
}

export function ActivityPage() {
  const [data, setData] = useState<PageResponse<AdminAuditLogResponse> | null>(null)
  const [page, setPage] = useState(0)
  const [error, setError] = useState<ApiClientError | null>(null)
  const [selected, setSelected] = useState<AdminAuditLogResponse | null>(null)
  const load = useCallback(async () => {
    setError(null)
    try { setData(await adminApi.activity({ page, size: 20 })) }
    catch (reason) { setError(reason instanceof ApiClientError ? reason : new ApiClientError('Không thể tải nhật ký.', 'unknown')) }
  }, [page])
  useEffect(() => { void load() }, [load])
  return <>
    <PageIntro eyebrow="Audit log" title="Nhật ký hoạt động" description="Chọn một bản ghi để xem lý do và dữ liệu trước/sau; danh sách không phơi bày chi tiết." />
    {error ? <ErrorState error={error} onRetry={() => void load()} /> : !data ? <Loading /> : data.items.length === 0 ? <EmptyState title="Chưa có nhật ký" description="Các thao tác ADMIN có audit sẽ xuất hiện tại đây." /> : <DataTable headers={['Thời gian', 'Người thực hiện', 'Hành động', 'Đối tượng', 'Chi tiết']}>{data.items.map((log) => <tr key={log.id}><td>{new Date(log.createdAt).toLocaleString('vi-VN')}</td><td>{log.actorUsername || '—'}</td><td>{log.action}</td><td><strong>{log.targetType}</strong><small>{log.targetId || '—'}</small></td><td><button className="text-button" onClick={() => setSelected(log)} type="button">Xem lý do / thay đổi</button></td></tr>)}</DataTable>}
    {data && <Pagination page={data} onChange={setPage} />}
    {selected && <Modal title="Chi tiết audit" onClose={() => setSelected(null)}><div className="room-form"><p><strong>Người thực hiện:</strong> {selected.actorUsername || '—'}</p><p><strong>Hành động:</strong> {selected.action}</p><p><strong>Đối tượng:</strong> {selected.targetType} · {selected.targetId || '—'}</p><p><strong>Lý do:</strong> {selected.reason || 'Không có lý do được ghi nhận.'}</p><label>Dữ liệu trước<textarea readOnly value={selected.beforeData || '—'} /></label><label>Dữ liệu sau<textarea readOnly value={selected.afterData || '—'} /></label><p><strong>Thời gian:</strong> {new Date(selected.createdAt).toLocaleString('vi-VN')}</p></div></Modal>}
  </>
}
