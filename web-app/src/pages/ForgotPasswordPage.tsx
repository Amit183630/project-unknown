import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { KeyRound } from 'lucide-react';
import { authApi } from '../api/authApi';
import { ApiError } from '../api/client';
import { useToast } from '../context/ToastContext';
import { AuthShell } from '../components/AuthShell';
import { OtpInput } from '../components/OtpInput';
import { Button, Card, Input, PasswordInput } from '../components/ui/Primitives';

export function ForgotPasswordPage() {
  const toast = useToast();
  const navigate = useNavigate();

  const [step, setStep] = useState<'email' | 'reset'>('email');
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const handleRequestOtp = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await authApi.forgotPassword({ email: email.trim() });
      toast.info(res.message);
      setStep('reset');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to send reset code.');
    } finally {
      setLoading(false);
    }
  };

  const handleReset = async (event: FormEvent) => {
    event.preventDefault();
    if (otp.length !== 6) {
      setError('Enter the 6-digit reset code from your email.');
      return;
    }
    setError(null);
    setLoading(true);
    try {
      const res = await authApi.resetPassword({ email: email.trim(), otp, newPassword });
      toast.success(res.message);
      navigate('/login');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not reset password.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthShell>
      <Card className="p-7 shadow-sm">
        <div className="text-center">
          <div className="mx-auto mb-3 inline-flex h-11 w-11 items-center justify-center rounded-full bg-indigo-50 text-indigo-600">
            <KeyRound className="h-5 w-5" />
          </div>
          <h2 className="text-xl font-bold tracking-tight text-slate-900">
            {step === 'email' ? 'Reset your password' : 'Set a new password'}
          </h2>
          <p className="mt-1.5 text-sm text-slate-500">
            {step === 'email'
              ? 'Enter your email and we’ll send a 6-digit reset code.'
              : `Enter the code sent to ${email} and choose a new password.`}
          </p>
        </div>

        {error && (
          <div className="mt-5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
            {error}
          </div>
        )}

        {step === 'email' ? (
          <form onSubmit={handleRequestOtp} className="mt-6 space-y-4">
            <Input
              label="Email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="alice@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
            <Button type="submit" fullWidth size="lg" loading={loading}>
              Send Reset Code
            </Button>
          </form>
        ) : (
          <form onSubmit={handleReset} className="mt-6 space-y-5">
            <OtpInput value={otp} onChange={setOtp} disabled={loading} />
            <PasswordInput
              label="New Password"
              name="newPassword"
              autoComplete="new-password"
              placeholder="At least 8 characters"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              required
            />
            <Button type="submit" fullWidth size="lg" loading={loading} disabled={otp.length !== 6}>
              Reset Password
            </Button>
          </form>
        )}

        <p className="mt-6 text-center text-sm text-slate-500">
          Remembered your password?{' '}
          <Link to="/login" className="font-semibold text-indigo-600 hover:text-indigo-700">
            Back to Sign in
          </Link>
        </p>
      </Card>
    </AuthShell>
  );
}
