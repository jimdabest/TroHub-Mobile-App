export type ApiResponse<T> = {
  code: number
  message?: string
  result?: T
}

export type PageResponse<T> = {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
  hasNext: boolean
}

export type Role = 'ADMIN' | 'USER'
export type PropertyRole = 'OWNER' | 'MANAGER'
export type RoomStatus = 'AVAILABLE' | 'OCCUPIED' | 'MAINTENANCE'
export type ContractStatus = 'ACTIVE' | 'ENDED'
export type ServiceType = 'ELECTRIC' | 'WATER' | 'FIXED' | 'PER_PERSON'

export type AuthenticationRequest = {
  username: string
  password: string
}

export type AuthenticationResponse = {
  token: string
  authenticated: boolean
}

export type IntrospectRequest = {
  token: string
}

export type IntrospectResponse = {
  valid: boolean
}

export type RefreshRequest = {
  token: string
}

export type LogoutRequest = {
  token: string
}

export type UserCreationRequest = {
  username: string
  password: string
  fullName: string
  phone?: string
  email?: string
}

export type UserUpdateRequest = {
  fullName: string
  phone?: string
  email?: string
}

export type UserResponse = {
  id: string
  username: string
  fullName: string
  phone?: string
  email?: string
  role: Role
}

export type PropertyRequest = {
  name: string
  address?: string
  description?: string
}

export type PropertyResponse = {
  id: string
  name: string
  address?: string
  description?: string
  myRole: PropertyRole
  createdAt: string
  updatedAt: string
}

export type MemberRequest = {
  username: string
  role: PropertyRole
}

export type MemberResponse = {
  userId: string
  username: string
  fullName: string
  role: PropertyRole
}

export type RoomRequest = {
  code: string
  block?: string
  floor?: number
  areaM2?: number
  price: number
  description?: string
}

export type RoomStatusRequest = {
  status: RoomStatus
}

export type RoomResponse = {
  id: string
  propertyId: string
  code: string
  block?: string
  floor?: number
  areaM2?: number
  price: number
  status: RoomStatus
  description?: string
  createdAt: string
  updatedAt: string
}

export type TenantRequest = {
  fullName: string
  phone?: string
  idNumber?: string
  note?: string
}

export type TenantResponse = {
  id: string
  propertyId: string
  fullName: string
  phone?: string
  idNumber?: string
  note?: string
  linked: boolean
  createdAt: string
  updatedAt: string
}

export type ContractCreationRequest = {
  roomId: string
  tenantId: string
  startDate: string
  endDate?: string
  monthlyRent?: number
  deposit?: number
  occupants?: number
  note?: string
}

export type ContractResponse = {
  id: string
  propertyId: string
  roomId: string
  roomCode: string
  tenantId: string
  tenantName: string
  startDate: string
  endDate?: string
  monthlyRent: number
  deposit: number
  occupants: number
  depositSettled: boolean
  depositRefunded?: number
  depositDeducted?: number
  depositNote?: string
  status: ContractStatus
  expired: boolean
  daysUntilEnd?: number
  note?: string
  createdAt: string
  updatedAt: string
}

export type ContractTerminationResponse = {
  contract: ContractResponse
  outstandingInvoiceCount: number
  outstandingAmount: number
  finalInvoicePending: boolean
}

export type ServicePriceRequest = {
  name: string
  type: ServiceType
  unit: string
  unitPrice: number
  active?: boolean
}

export type ServicePriceResponse = {
  id: string
  propertyId: string
  name: string
  type: ServiceType
  unit: string
  unitPrice: number
  active: boolean
  createdAt: string
  updatedAt: string
}

export type AdminOverviewResponse = {
  totalUsers: number
  totalOwners: number
  totalProperties: number
  totalRooms: number
  activeRooms: number
  totalInvoices: number
  totalPayments: number
  recordedPaymentAmount: number
}

export type AdminUserResponse = {
  id: string
  username: string
  fullName: string
  phone?: string
  email?: string
  role: Role
  enabled: boolean
  createdAt: string
  updatedAt: string
  propertyRoles: AdminPropertyRoleResponse[]
}

export type AdminPropertyRoleResponse = {
  propertyId: string
  propertyName: string
  role: PropertyRole
}

export type AdminUserUpdateRequest = {
  fullName: string
  email?: string
  phone?: string
  reason?: string
}

export type AdminPlatformRoleRequest = {
  role: Role
  reason: string
}

export type AdminPropertyRoleRequest = {
  role: PropertyRole
  reason: string
}

export type AdminActionReasonRequest = {
  reason: string
}

export type AdminUserStatusRequest = AdminActionReasonRequest & {
  enabled: boolean
}

export type AdminOwnerResponse = {
  id: string
  username: string
  fullName: string
  phone?: string
  email?: string
  enabled: boolean
  propertyCount: number
  roomCount: number
  createdAt: string
}

export type AdminPropertyResponse = {
  id: string
  name: string
  address?: string
  description?: string
  ownerUsername?: string
  ownerFullName?: string
  ownerEmail?: string
  ownerPhone?: string
  roomCount: number
  active: boolean
  createdAt: string
  updatedAt: string
}

export type AdminPropertyDetailResponse = AdminPropertyResponse

export type AdminRoomResponse = {
  id: string
  propertyId: string
  propertyName: string
  code: string
  block?: string
  floor?: number
  areaM2?: number
  price: number
  status: RoomStatus
  description?: string
  activeContractId?: string
  activeTenantName?: string
  activeContractStartDate?: string
  activeContractEndDate?: string
  createdAt: string
  updatedAt: string
}

export type PaymentResponse = {
  id: string
  invoiceId: string
  amount: number
  method: 'CASH' | 'BANK_TRANSFER' | 'VNPAY' | 'MOMO'
  paidAt: string
  note?: string
  createdAt: string
}

export type PaymentTransactionResponse = {
  id: string
  invoiceId: string
  roomCode: string
  provider: string
  txnRef: string
  amount: number
  status: string
  providerTxnNo?: string
  createdAt: string
  updatedAt: string
}

export type AdminInvoiceListResponse = {
  id: string
  propertyId: string
  propertyName: string
  ownerName?: string
  roomId: string
  roomCode: string
  tenantName?: string
  period: string
  issueDate: string
  dueDate?: string
  totalAmount: number
  paidAmount: number
  remainingAmount: number
  status: InvoiceResponse['status']
  overdue: boolean
}

export type AdminInvoiceDetailResponse = {
  invoice: InvoiceResponse
  propertyName: string
  ownerName?: string
  ownerEmail?: string
  ownerPhone?: string
  tenantName?: string
  payments: PaymentResponse[]
  paymentTransactions: PaymentTransactionResponse[]
}

export type InvoiceResponse = {
  id: string
  propertyId: string
  roomId: string
  roomCode: string
  contractId?: string
  period: string
  issueDate: string
  dueDate?: string
  totalAmount: number
  paidAmount: number
  remainingAmount: number
  status: 'DRAFT' | 'ISSUED' | 'PARTIALLY_PAID' | 'PAID' | 'CANCELLED'
  overdue: boolean
  daysOverdue: number
  note?: string
  items: InvoiceItemResponse[]
  createdAt: string
  updatedAt: string
}

export type InvoiceItemResponse = {
  id: string
  itemType: string
  description: string
  quantity: number
  unitPrice: number
  amount: number
}

export type AdminAuditLogResponse = {
  id: string
  actorId?: string
  actorUsername?: string
  action: string
  targetType: string
  targetId?: string
  reason?: string
  beforeData?: string
  afterData?: string
  createdAt: string
}

export type HttpErrorKind =
  | 'validation'
  | 'unauthenticated'
  | 'forbidden'
  | 'not-found'
  | 'server'
  | 'network'
  | 'rate-limited'
  | 'unknown'

export class ApiClientError extends Error {
  readonly kind: HttpErrorKind
  readonly status?: number
  readonly code?: number

  constructor(message: string, kind: HttpErrorKind, status?: number, code?: number) {
    super(message)
    this.name = 'ApiClientError'
    this.kind = kind
    this.status = status
    this.code = code
  }
}
