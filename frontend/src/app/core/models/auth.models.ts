export type UserRole = 'USER' | 'SUPER_ADMIN';

export interface AuthUser {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  mainSkills?: string[];
  professionalTitle?: string | null;
  professionalSummary?: string | null;
  emailVerified: boolean;
  role?: UserRole;
  suspended?: boolean;
  emailVerifiedAt?: string | null;
  lastLoginAt?: string | null;
  lastSeenAt?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CurrentUser extends AuthUser {
  createdAt: string;
  updatedAt: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
}

export interface ForgotPasswordRequest {
  email: string;
}

export interface ResetPasswordRequest {
  token: string;
  newPassword: string;
  confirmPassword: string;
}

export interface UpdateCurrentUserRequest {
  firstName: string;
  lastName: string;
  email: string;
  mainSkills: string[];
  professionalTitle?: string | null;
  professionalSummary?: string | null;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  user: AuthUser;
}

export interface AuthOperationResponse {
  success: boolean;
  message: string;
}

export function isSuperAdmin(user: Pick<AuthUser, 'role'> | null | undefined): boolean {
  return user?.role === 'SUPER_ADMIN';
}
