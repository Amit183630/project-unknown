import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';
import { Logo } from './Logo';

const highlights = [
  'RS256 stateless JWTs via JWKS',
  'Email OTP verification & per-user MFA',
  'Rate-limited & circuit-broken API Gateway',
];

export function AuthShell({ children }: { children: ReactNode }) {
  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      {/* Left dark slate-indigo brand panel */}
      <aside className="relative hidden flex-col justify-between overflow-hidden bg-gradient-to-br from-slate-950 via-slate-900 to-indigo-950 p-12 text-white lg:flex">
        <div className="auth-grid-bg pointer-events-none absolute inset-0 opacity-60" />
        <div className="pointer-events-none absolute -bottom-24 -right-24 h-80 w-80 rounded-full bg-indigo-500/20 blur-3xl" />

        <div className="relative z-10">
          <Link to="/">
            <Logo inverted />
          </Link>
        </div>

        <div className="relative z-10 max-w-md space-y-6">
          <h1 className="text-4xl font-bold leading-tight tracking-tight">
            Secure access, built once.
          </h1>
          <p className="text-base leading-relaxed text-slate-300">
            A reusable microservices identity and gateway foundation designed to power any product
            you build next.
          </p>
          <ul className="space-y-3 pt-2">
            {highlights.map((item) => (
              <li key={item} className="flex items-center gap-3 text-sm text-slate-200">
                <CheckCircle2 className="h-4 w-4 shrink-0 text-indigo-400" />
                {item}
              </li>
            ))}
          </ul>
        </div>

        <p className="relative z-10 text-xs text-slate-400">
          Platform Foundation &middot; Java 25 &amp; Spring Boot 4
        </p>
      </aside>

      {/* Right clean auth form surface */}
      <div className="flex flex-col justify-center bg-slate-50 px-4 py-10 sm:px-8">
        <div className="mb-8 flex justify-center lg:hidden">
          <Link to="/">
            <Logo />
          </Link>
        </div>
        <div className="mx-auto w-full max-w-md">{children}</div>
        <p className="mt-8 text-center text-xs text-slate-400">
          <Link to="/" className="transition hover:text-slate-600">
            &larr; Back to Home
          </Link>
        </p>
      </div>
    </div>
  );
}
