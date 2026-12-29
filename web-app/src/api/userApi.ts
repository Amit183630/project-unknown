import { apiRequest } from './client';
import type {
  GatewayHealth,
  MessageResponse,
  OtpChannel,
  PageResponse,
  UserResponse,
  UserStatus,
} from '../types/api';

export const userApi = {
  getMe() {
    return apiRequest<UserResponse>('/api/v1/users/me');
  },

  updateMe(payload: {
    displayName?: string;
    phoneNumber?: string;
    preferredOtpChannel?: OtpChannel;
    mfaEnabled?: boolean;
  }) {
    return apiRequest<UserResponse>('/api/v1/users/me', {
      method: 'PATCH',
      body: payload,
    });
  },

  sendPhoneOtp(channel?: OtpChannel) {
    return apiRequest<MessageResponse>('/api/v1/users/me/phone/send-otp', {
      method: 'POST',
      body: channel ? { channel } : {},
    });
  },

  verifyPhoneOtp(otp: string) {
    return apiRequest<UserResponse>('/api/v1/users/me/phone/verify', {
      method: 'POST',
      body: { otp },
    });
  },

  changePassword(payload: { currentPassword: string; newPassword: string }) {
    return apiRequest<void>('/api/v1/users/me/password', {
      method: 'PUT',
      body: payload,
    });
  },

  deleteMe() {
    return apiRequest<void>('/api/v1/users/me', {
      method: 'DELETE',
    });
  },

  // Admin RBAC endpoints
  listUsers(params: { q?: string; status?: UserStatus | ''; page?: number; size?: number }) {
    const query = new URLSearchParams();
    if (params.q?.trim()) query.set('q', params.q.trim());
    if (params.status) query.set('status', params.status);
    query.set('page', String(params.page ?? 0));
    query.set('size', String(params.size ?? 10));
    return apiRequest<PageResponse<UserResponse>>(`/api/v1/users?${query.toString()}`);
  },

  updateUserStatus(id: string, status: UserStatus) {
    return apiRequest<UserResponse>(`/api/v1/users/${id}/status`, {
      method: 'PATCH',
      body: { status },
    });
  },

  updateUserRoles(id: string, roles: string[]) {
    return apiRequest<UserResponse>(`/api/v1/users/${id}/roles`, {
      method: 'PUT',
      body: { roles },
    });
  },

  deleteUser(id: string) {
    return apiRequest<void>(`/api/v1/users/${id}`, {
      method: 'DELETE',
    });
  },

  getGatewayHealth() {
    return apiRequest<GatewayHealth>('/actuator/health', {
      auth: false,
      retryOnUnauthorized: false,
    });
  },
};
