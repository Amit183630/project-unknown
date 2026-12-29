import { apiRequest, parseApiError } from './client';
import type {
  AuthTokensResponse,
  MessageResponse,
  OtpChallengeResponse,
  OtpChannel,
  OtpPurpose,
  UserResponse,
} from '../types/api';

export type LoginApiResult =
  | { kind: 'tokens'; data: AuthTokensResponse }
  | { kind: 'otp_required'; data: OtpChallengeResponse };

const BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '');

export const authApi = {
  register(payload: {
    email: string;
    displayName: string;
    password: string;
    phoneNumber?: string;
    verificationChannel?: OtpChannel;
  }) {
    return apiRequest<UserResponse>('/api/v1/auth/register', {
      method: 'POST',
      body: payload,
      auth: false,
    });
  },

  verifyEmail(payload: { email: string; otp: string }) {
    return apiRequest<UserResponse>('/api/v1/auth/verify-email', {
      method: 'POST',
      body: payload,
      auth: false,
    });
  },

  resendOtp(payload: { email: string; purpose: OtpPurpose; channel?: OtpChannel }) {
    return apiRequest<MessageResponse>('/api/v1/auth/otp/resend', {
      method: 'POST',
      body: payload,
      auth: false,
    });
  },

  async login(payload: { email: string; password: string }): Promise<LoginApiResult> {
    const response = await fetch(`${BASE_URL}/api/v1/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });

    if (response.status === 202) {
      const data = (await response.json()) as OtpChallengeResponse;
      return { kind: 'otp_required', data };
    }

    if (response.ok) {
      const data = (await response.json()) as AuthTokensResponse;
      return { kind: 'tokens', data };
    }

    throw await parseApiError(response);
  },

  verifyLoginOtp(payload: { challengeId: string; otp: string }) {
    return apiRequest<AuthTokensResponse>('/api/v1/auth/login/verify-otp', {
      method: 'POST',
      body: payload,
      auth: false,
    });
  },

  logout(refreshToken: string) {
    return apiRequest<void>('/api/v1/auth/logout', {
      method: 'POST',
      body: { refreshToken },
      auth: false,
      retryOnUnauthorized: false,
    });
  },

  forgotPassword(payload: { email: string }) {
    return apiRequest<MessageResponse>('/api/v1/auth/forgot-password', {
      method: 'POST',
      body: payload,
      auth: false,
    });
  },

  resetPassword(payload: { email: string; otp: string; newPassword: string }) {
    return apiRequest<MessageResponse>('/api/v1/auth/reset-password', {
      method: 'POST',
      body: payload,
      auth: false,
    });
  },
};
