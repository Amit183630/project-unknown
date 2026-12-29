import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { MailCheck, MessageCircle, Smartphone } from 'lucide-react';
import { authApi } from '../api/authApi';
import { ApiError } from '../api/client';
import { useToast } from '../context/ToastContext';
import { AuthShell } from '../components/AuthShell';
import { ChannelSelector } from '../components/ChannelSelector';
import { OtpInput } from '../components/OtpInput';
import { Button, Card, Input, PasswordInput } from '../components/ui/Primitives';
import type { OtpChannel } from '../types/api';

export function RegisterPage() {
  const toast = useToast();
  const navigate = useNavigate();

  const [step, setStep] = useState<'form' | 'otp'>('form');
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [channel, setChannel] = useState<OtpChannel>('EMAIL');
  const [password, setPassword] = useState('');
  const [otp, setOtp] = useState('');
  const [cooldown, setCooldown] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = window.setInterval(() => {
      setCooldown((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [cooldown]);

  const handleRegister = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setLoading(true);
    try {
      await authApi.register({
        displayName: displayName.trim(),
        email: email.trim(),
        password,
        phoneNumber: phoneNumber.trim() || undefined,
        verificationChannel: channel,
      });
      setStep('otp');
      setCooldown(60);
      toast.success(
        channel === 'EMAIL'
          ? 'Account created! Check your email for the 6-digit verification code.'
          : `Account created! Check your ${channel === 'WHATSAPP' ? 'WhatsApp' : 'SMS'} for the 6-digit code.`,
      );
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        setFieldErrors(err.fieldErrors);
      } else {
        setError('Unable to create your account. Please try again.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleVerify = async (event: FormEvent) => {
    event.preventDefault();
    if (otp.length !== 6) {
      setError('Enter the 6-digit code sent to your email.');
      return;
    }
    setError(null);
    setLoading(true);
    try {
      await authApi.verifyEmail({ email: email.trim(), otp });
      toast.success('Email verified! You can now sign in.');
      navigate('/login');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Verification failed.');
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    if (cooldown > 0) return;
    setError(null);
    try {
      await authApi.resendOtp({
        email: email.trim(),
        purpose: channel === 'EMAIL' ? 'EMAIL_VERIFICATION' : 'PHONE_VERIFICATION',
        channel,
      });
      setCooldown(60);
      toast.info('A new verification code has been sent if your account is eligible.');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not resend verification code.');
    }
  };

  return (
    <AuthShell>
      <Card className="p-7 shadow-sm">
        {step === 'form' ? (
          <>
            <div className="text-center">
              <h2 className="text-2xl font-bold tracking-tight text-slate-900">
                Create your account
              </h2>
              <p className="mt-1.5 text-sm text-slate-500">
                We&apos;ll send a 6-digit code to verify your email
              </p>
            </div>

            {error && (
              <div className="mt-5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
                {error}
              </div>
            )}

            <form onSubmit={handleRegister} className="mt-6 space-y-4">
              <Input
                label="Display Name"
                name="displayName"
                autoComplete="name"
                placeholder="Alice Smith"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                error={fieldErrors.displayName}
                required
              />
              <Input
                label="Email"
                name="email"
                type="email"
                autoComplete="email"
                placeholder="alice@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                error={fieldErrors.email}
                required
              />
              <div className="space-y-1.5">
                <span className="block text-sm font-medium text-slate-700">
                  Verify account via
                </span>
                <ChannelSelector value={channel} onChange={setChannel} disabled={loading} />
              </div>

              {(channel === 'WHATSAPP' || channel === 'SMS') && (
                <Input
                  label="Phone Number (E.164)"
                  name="phoneNumber"
                  type="tel"
                  placeholder="+919876543210"
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value)}
                  error={fieldErrors.phoneNumber}
                  helperText="Include country code, e.g. +919876543210."
                  required
                />
              )}

              <PasswordInput
                label="Password"
                name="password"
                autoComplete="new-password"
                placeholder="At least 8 characters"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                error={fieldErrors.password}
                helperText="Minimum 8 characters."
                required
              />

              <Button type="submit" fullWidth size="lg" loading={loading}>
                Create Account
              </Button>
            </form>

            <p className="mt-6 text-center text-sm text-slate-500">
              Already have an account?{' '}
              <Link
                to="/login"
                className="font-semibold text-indigo-600 transition hover:text-indigo-700"
              >
                Sign in
              </Link>
            </p>
          </>
        ) : (
          <>
            <div className="text-center">
              <div className="mx-auto mb-3 inline-flex h-11 w-11 items-center justify-center rounded-full bg-indigo-50 text-indigo-600">
                {channel === 'EMAIL' && <MailCheck className="h-5 w-5" />}
                {channel === 'WHATSAPP' && <MessageCircle className="h-5 w-5" />}
                {channel === 'SMS' && <Smartphone className="h-5 w-5" />}
              </div>
              <h2 className="text-xl font-bold tracking-tight text-slate-900">
                {channel === 'EMAIL'
                  ? 'Verify your email'
                  : channel === 'WHATSAPP'
                    ? 'Verify via WhatsApp'
                    : 'Verify via SMS'}
              </h2>
              <p className="mt-1.5 text-sm text-slate-500">
                We sent a 6-digit code to{' '}
                <span className="font-medium text-slate-700">
                  {channel === 'EMAIL' ? email : phoneNumber}
                </span>
              </p>
              {channel === 'EMAIL' ? (
                <p className="mt-1 text-xs text-slate-400">
                  Local dev? Inspect the email at{' '}
                  <a
                    href="http://localhost:8025"
                    target="_blank"
                    rel="noreferrer"
                    className="text-indigo-600 underline"
                  >
                    Mailpit (:8025)
                  </a>
                </p>
              ) : (
                <p className="mt-1 text-xs text-slate-400">
                  Local dev? Check the <span className="font-medium">user-service</span> console log
                  for the OTP code (or enable Twilio env vars for real delivery).
                </p>
              )}
            </div>

            {error && (
              <div className="mt-5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
                {error}
              </div>
            )}

            <form onSubmit={handleVerify} className="mt-6 space-y-5">
              <OtpInput value={otp} onChange={setOtp} disabled={loading} />
              <Button type="submit" fullWidth size="lg" loading={loading} disabled={otp.length !== 6}>
                {channel === 'EMAIL'
                  ? 'Verify Email'
                  : channel === 'WHATSAPP'
                    ? 'Verify WhatsApp'
                    : 'Verify SMS'}
              </Button>
            </form>

            <div className="mt-5 flex items-center justify-between text-xs">
              <button
                type="button"
                onClick={() => {
                  setStep('form');
                  setError(null);
                }}
                className="font-medium text-slate-500 hover:text-slate-700"
              >
                {channel === 'EMAIL' ? '← Edit email' : '← Edit details'}
              </button>
              <button
                type="button"
                disabled={cooldown > 0}
                onClick={handleResend}
                className="font-medium text-indigo-600 hover:text-indigo-700 disabled:text-slate-400"
              >
                {cooldown > 0 ? `Resend code in ${cooldown}s` : 'Resend code'}
              </button>
            </div>
          </>
        )}
      </Card>
    </AuthShell>
  );
}
