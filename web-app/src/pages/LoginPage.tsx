import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { MailCheck } from 'lucide-react';
import { authApi } from '../api/authApi';
import { ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { AuthShell } from '../components/AuthShell';
import { OtpInput } from '../components/OtpInput';
import { Button, Card, Input, PasswordInput } from '../components/ui/Primitives';
import type { OtpChallengeResponse } from '../types/api';

export function LoginPage() {
  const { applySession } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const nextPath = searchParams.get('next') || '/profile';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [challenge, setChallenge] = useState<OtpChallengeResponse | null>(null);
  const [otp, setOtp] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);

  const handleLogin = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setLoading(true);
    try {
      const result = await authApi.login({ email: email.trim(), password });
      if (result.kind === 'tokens') {
        applySession(result.data);
        toast.success(`Welcome back, ${result.data.user.displayName}!`);
        navigate(nextPath, { replace: true });
      } else {
        setChallenge(result.data);
        setOtp('');
        toast.info(result.data.message);
      }
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        setFieldErrors(err.fieldErrors);
      } else {
        setError('Unable to reach the server. Please try again.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyOtp = async (event: FormEvent) => {
    event.preventDefault();
    if (!challenge || otp.length !== 6) {
      setError('Please enter the 6-digit verification code.');
      return;
    }
    setError(null);
    setLoading(true);
    try {
      const tokens = await authApi.verifyLoginOtp({ challengeId: challenge.challengeId, otp });
      applySession(tokens);
      toast.success(`Signed in as ${tokens.user.displayName}.`);
      navigate(nextPath, { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Invalid verification code.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthShell>
      <Card className="p-7 shadow-sm">
        {!challenge ? (
          <>
            <div className="text-center">
              <h2 className="text-2xl font-bold tracking-tight text-slate-900">Welcome back</h2>
              <p className="mt-1.5 text-sm text-slate-500">Sign in to your account</p>
            </div>

            {error && (
              <div className="mt-5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
                {error}
              </div>
            )}

            <form onSubmit={handleLogin} className="mt-6 space-y-4">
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

              <div className="space-y-1">
                <PasswordInput
                  label="Password"
                  name="password"
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  error={fieldErrors.password}
                  required
                />
                <div className="flex justify-end pt-1">
                  <Link
                    to="/forgot-password"
                    className="text-xs font-medium text-indigo-600 transition hover:text-indigo-700"
                  >
                    Forgot password?
                  </Link>
                </div>
              </div>

              <Button type="submit" fullWidth size="lg" loading={loading}>
                Sign In
              </Button>
            </form>

            <p className="mt-6 text-center text-sm text-slate-500">
              Don&apos;t have an account?{' '}
              <Link
                to="/register"
                className="font-semibold text-indigo-600 transition hover:text-indigo-700"
              >
                Create one
              </Link>
            </p>
          </>
        ) : (
          <>
            <div className="text-center">
              <div className="mx-auto mb-3 inline-flex h-11 w-11 items-center justify-center rounded-full bg-indigo-50 text-indigo-600">
                <MailCheck className="h-5 w-5" />
              </div>
              <h2 className="text-xl font-bold tracking-tight text-slate-900">
                Two-step verification
              </h2>
              <p className="mt-1.5 text-sm text-slate-500">
                Enter the 6-digit code sent via{' '}
                <span className="font-semibold text-slate-700">{challenge.channel}</span> to{' '}
                <span className="font-medium text-slate-700">{challenge.maskedDestination}</span>
              </p>
              {challenge.channel !== 'EMAIL' && (
                <p className="mt-1 text-xs text-slate-400">
                  Local dev? Check the <span className="font-medium">user-service</span> console log
                  for your code.
                </p>
              )}
            </div>

            {error && (
              <div className="mt-5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-700">
                {error}
              </div>
            )}

            <form onSubmit={handleVerifyOtp} className="mt-6 space-y-5">
              <OtpInput value={otp} onChange={setOtp} disabled={loading} />
              <Button type="submit" fullWidth size="lg" loading={loading} disabled={otp.length !== 6}>
                Verify &amp; Sign In
              </Button>
            </form>

            <button
              type="button"
              onClick={() => {
                setChallenge(null);
                setOtp('');
                setError(null);
              }}
              className="mt-5 block w-full text-center text-xs font-medium text-slate-500 transition hover:text-slate-700"
            >
              &larr; Use a different account
            </button>
          </>
        )}
      </Card>
    </AuthShell>
  );
}
