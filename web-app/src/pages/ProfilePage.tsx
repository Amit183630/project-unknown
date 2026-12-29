import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { Calendar, ShieldCheck, Smartphone } from 'lucide-react';
import { ApiError } from '../api/client';
import { userApi } from '../api/userApi';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { ChannelSelector } from '../components/ChannelSelector';
import { ConfirmModal } from '../components/ConfirmModal';
import { OtpInput } from '../components/OtpInput';
import { RoleBadge, StatusBadge, VerifiedBadge } from '../components/StatusBadge';
import { Button, Card, Input, PasswordInput, Switch } from '../components/ui/Primitives';
import type { OtpChannel } from '../types/api';

function getInitials(name: string): string {
  return (
    name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part[0]?.toUpperCase() ?? '')
      .join('') || 'U'
  );
}

function formatMonthYear(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleDateString('en-US', { month: 'short', year: 'numeric' });
}

export function ProfilePage() {
  const { user, setUser, refreshUser, clearLocalSession } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  const [displayName, setDisplayName] = useState(user?.displayName ?? '');
  const [phoneNumber, setPhoneNumber] = useState(user?.phoneNumber ?? '');
  const [preferredChannel, setPreferredChannel] = useState<OtpChannel>(
    user?.preferredOtpChannel ?? 'EMAIL',
  );
  const [mfaEnabled, setMfaEnabled] = useState(user?.mfaEnabled ?? false);
  const [savingProfile, setSavingProfile] = useState(false);

  const [phoneOtpStep, setPhoneOtpStep] = useState(false);
  const [phoneOtp, setPhoneOtp] = useState('');
  const [phoneBusy, setPhoneBusy] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [savingPassword, setSavingPassword] = useState(false);
  const [passwordError, setPasswordError] = useState<string | null>(null);

  const [deleteOpen, setDeleteOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    refreshUser();
  }, [refreshUser]);

  useEffect(() => {
    if (user) {
      setDisplayName(user.displayName);
      setPhoneNumber(user.phoneNumber ?? '');
      setPreferredChannel(user.preferredOtpChannel ?? 'EMAIL');
      setMfaEnabled(user.mfaEnabled);
    }
  }, [user]);

  if (!user) return null;

  const handleSaveProfile = async (event: FormEvent) => {
    event.preventDefault();
    setSavingProfile(true);
    try {
      const updated = await userApi.updateMe({
        displayName: displayName.trim(),
        phoneNumber: phoneNumber.trim(),
        preferredOtpChannel: preferredChannel,
        mfaEnabled,
      });
      setUser(updated);
      setPhoneOtpStep(false);
      toast.success('Profile updated.');
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Failed to update profile.');
    } finally {
      setSavingProfile(false);
    }
  };

  const handleChangePassword = async (event: FormEvent) => {
    event.preventDefault();
    setPasswordError(null);
    setSavingPassword(true);
    try {
      await userApi.changePassword({ currentPassword, newPassword });
      clearLocalSession();
      toast.success('Password updated. Please sign in again with your new password.');
      navigate('/login');
    } catch (err) {
      setPasswordError(err instanceof ApiError ? err.message : 'Failed to change password.');
    } finally {
      setSavingPassword(false);
    }
  };

  const handleSendPhoneOtp = async () => {
    setPhoneBusy(true);
    try {
      const ch = preferredChannel === 'EMAIL' ? 'WHATSAPP' : preferredChannel;
      await userApi.sendPhoneOtp(ch);
      setPhoneOtpStep(true);
      setPhoneOtp('');
      toast.info(`Verification code sent via ${ch}.`);
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Failed to send phone OTP.');
    } finally {
      setPhoneBusy(false);
    }
  };

  const handleVerifyPhone = async () => {
    if (phoneOtp.length !== 6) return;
    setPhoneBusy(true);
    try {
      const updated = await userApi.verifyPhoneOtp(phoneOtp);
      setUser(updated);
      setPhoneOtpStep(false);
      setPhoneOtp('');
      toast.success('Phone number verified!');
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Invalid verification code.');
    } finally {
      setPhoneBusy(false);
    }
  };

  const handleDeleteAccount = async () => {
    setDeleting(true);
    try {
      await userApi.deleteMe();
      clearLocalSession();
      toast.info('Your account has been deleted.');
      navigate('/');
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Failed to delete account.');
      setDeleting(false);
    }
  };

  return (
    <div className="mx-auto max-w-5xl px-4 py-10 sm:px-6 sm:py-12">
      <div className="grid items-start gap-6 lg:grid-cols-12">
        {/* Left Summary Card */}
        <Card className="lg:col-span-4">
          <div className="flex flex-col items-center text-center">
            <div className="flex h-20 w-20 items-center justify-center rounded-full bg-indigo-100 text-2xl font-bold text-indigo-700">
              {getInitials(user.displayName)}
            </div>
            <h1 className="mt-4 text-lg font-bold text-slate-900">{user.displayName}</h1>
            <p className="mt-0.5 text-sm text-slate-500">{user.email}</p>

            <div className="mt-4 flex flex-wrap justify-center gap-2">
              <VerifiedBadge verified={user.emailVerified} />
              {user.roles.map((role) => (
                <RoleBadge key={role} role={role} />
              ))}
            </div>
            {user.status !== 'ACTIVE' && (
              <div className="mt-2">
                <StatusBadge status={user.status} />
              </div>
            )}
          </div>

          <div className="mt-6 space-y-2.5 border-t border-slate-100 pt-5 text-xs text-slate-600">
            <div className="flex items-center gap-2.5">
              <Calendar className="h-4 w-4 text-slate-400" />
              <span>Member since {formatMonthYear(user.createdAt)}</span>
            </div>
            <div className="flex items-center gap-2.5">
              <ShieldCheck
                className={`h-4 w-4 ${user.mfaEnabled ? 'text-emerald-500' : 'text-slate-400'}`}
              />
              <span>
                MFA: {user.mfaEnabled ? `Enabled (${user.preferredOtpChannel})` : 'Disabled'}
              </span>
            </div>
            <div className="flex items-center gap-2.5">
              <Smartphone
                className={`h-4 w-4 ${user.phoneVerified ? 'text-emerald-500' : 'text-slate-400'}`}
              />
              <span>
                {user.phoneNumber
                  ? `${user.phoneNumber} (${user.phoneVerified ? 'Verified' : 'Unverified'})`
                  : 'No phone added'}
              </span>
            </div>
          </div>
        </Card>

        {/* Right Stacked Cards */}
        <div className="space-y-6 lg:col-span-8">
          {/* Profile Details */}
          <Card>
            <h2 className="text-base font-semibold text-slate-900">Profile Details</h2>
            <p className="mt-0.5 text-sm text-slate-500">
              Manage your public profile information and sign-in security.
            </p>

            <form onSubmit={handleSaveProfile} className="mt-5 space-y-5">
              <Input
                label="Display Name"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                minLength={2}
                maxLength={120}
                required
              />

              <div className="space-y-2">
                <div className="flex items-end gap-2">
                  <div className="flex-1">
                    <Input
                      label="Phone Number (E.164)"
                      type="tel"
                      placeholder="+919876543210"
                      value={phoneNumber}
                      onChange={(e) => setPhoneNumber(e.target.value)}
                      helperText="Used for WhatsApp / SMS OTP delivery (e.g. +919876543210)."
                    />
                  </div>
                  {user.phoneNumber && !user.phoneVerified && phoneNumber.trim() === user.phoneNumber && (
                    <Button
                      type="button"
                      variant="secondary"
                      loading={phoneBusy}
                      onClick={handleSendPhoneOtp}
                      className="mb-5"
                    >
                      Verify Phone
                    </Button>
                  )}
                </div>

                {phoneOtpStep && (
                  <div className="space-y-3 rounded-lg border border-indigo-200 bg-indigo-50/40 p-4">
                    <p className="text-center text-xs text-slate-600">
                      Enter the 6-digit code sent to <strong>{user.phoneNumber}</strong>
                    </p>
                    <OtpInput value={phoneOtp} onChange={setPhoneOtp} disabled={phoneBusy} />
                    <div className="flex justify-center gap-2">
                      <Button
                        type="button"
                        size="sm"
                        disabled={phoneOtp.length !== 6}
                        loading={phoneBusy}
                        onClick={handleVerifyPhone}
                      >
                        Confirm Phone
                      </Button>
                      <Button
                        type="button"
                        size="sm"
                        variant="ghost"
                        onClick={() => setPhoneOtpStep(false)}
                      >
                        Cancel
                      </Button>
                    </div>
                  </div>
                )}
              </div>

              <div className="space-y-1.5">
                <span className="block text-sm font-medium text-slate-700">
                  Preferred OTP Channel
                </span>
                <ChannelSelector value={preferredChannel} onChange={setPreferredChannel} />
              </div>

              <div className="flex items-center justify-between gap-4 rounded-lg border border-slate-100 bg-slate-50/70 px-4 py-3.5">
                <div>
                  <p className="text-sm font-medium text-slate-900">OTP on Login (MFA)</p>
                  <p className="text-xs text-slate-500">
                    Require a 6-digit verification code via {preferredChannel} when you sign in.
                  </p>
                </div>
                <Switch
                  checked={mfaEnabled}
                  onChange={setMfaEnabled}
                  label="Toggle Email OTP on Login"
                />
              </div>

              <div>
                <Button type="submit" loading={savingProfile}>
                  Save Changes
                </Button>
              </div>
            </form>
          </Card>

          {/* Change Password */}
          <Card>
            <h2 className="text-base font-semibold text-slate-900">Change Password</h2>
            <p className="mt-0.5 text-sm text-slate-500">
              Updating your password revokes all active refresh tokens and asks you to sign in
              again.
            </p>

            {passwordError && (
              <div className="mt-4 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
                {passwordError}
              </div>
            )}

            <form onSubmit={handleChangePassword} className="mt-5 space-y-4">
              <PasswordInput
                label="Current Password"
                autoComplete="current-password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                required
              />
              <PasswordInput
                label="New Password"
                autoComplete="new-password"
                placeholder="At least 8 characters"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                minLength={8}
                required
              />
              <div>
                <Button type="submit" variant="secondary" loading={savingPassword}>
                  Update Password
                </Button>
              </div>
            </form>
          </Card>

          {/* Danger Zone */}
          <div className="rounded-xl border border-red-200 bg-red-50/50 p-6">
            <h2 className="text-base font-semibold text-red-700">Danger Zone</h2>
            <p className="mt-1 text-sm text-red-600/90">
              Permanently deactivate your account and revoke all active sessions.
            </p>
            <div className="mt-4">
              <Button variant="danger" onClick={() => setDeleteOpen(true)}>
                Delete Account
              </Button>
            </div>
          </div>
        </div>
      </div>

      <ConfirmModal
        open={deleteOpen}
        title="Delete your account?"
        description="This action soft-deletes your account, disables login, and immediately revokes all refresh tokens."
        confirmLabel="Delete Account"
        requireText="DELETE"
        loading={deleting}
        onConfirm={handleDeleteAccount}
        onClose={() => setDeleteOpen(false)}
      />
    </div>
  );
}
