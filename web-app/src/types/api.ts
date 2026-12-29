export type UserStatus = 'PENDING_VERIFICATION' | 'ACTIVE' | 'LOCKED' | 'DISABLED';

export type OtpPurpose = 'EMAIL_VERIFICATION' | 'PHONE_VERIFICATION' | 'LOGIN_MFA' | 'PASSWORD_RESET';

export type OtpChannel = 'EMAIL' | 'WHATSAPP' | 'SMS';

export interface UserResponse {
  id: string;
  email: string;
  displayName: string;
  phoneNumber: string | null;
  phoneVerified: boolean;
  preferredOtpChannel: OtpChannel;
  status: UserStatus;
  emailVerified: boolean;
  mfaEnabled: boolean;
  roles: string[];
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface AuthTokensResponse {
  tokenType: string;
  accessToken: string;
  expiresInSeconds: number;
  expiresAt: string;
  refreshToken: string;
  refreshExpiresAt: string;
  user: UserResponse;
}

export interface OtpChallengeResponse {
  otpRequired: true;
  challengeId: string;
  expiresInSeconds: number;
  channel: OtpChannel;
  maskedDestination: string;
  message: string;
}

export interface MessageResponse {
  message: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  timestamp?: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

export interface GatewayHealth {
  status: 'UP' | 'DOWN' | 'OUT_OF_SERVICE' | 'UNKNOWN';
  components?: Record<string, { status: string }>;
}
