import { ArrowRight, Cpu, Database, Lock, Mail, Route, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button, Card } from '../components/ui/Primitives';

const stack = [
  {
    icon: Route,
    title: 'API Gateway (Spring Cloud Gateway WebMVC)',
    description:
      'Runs on Tomcat + Java 25 Virtual Threads for imperative simplicity with high I/O concurrency. Validates RS256 JWTs via cached JWKS, sanitizes client headers, enforces Redis Bucket4j rate limits, and protects downstream calls with Resilience4j circuit breakers.',
  },
  {
    icon: ShieldCheck,
    title: 'User Service (Identity & RBAC)',
    description:
      'Owns user registration, Argon2id password hashing, email verification OTPs, configurable per-user MFA login OTPs, RS256 token signing, single-use refresh token rotation with family reuse detection, and RBAC administration.',
  },
  {
    icon: Database,
    title: 'PostgreSQL + Flyway + UUIDv7',
    description:
      'Versioned SQL migrations create users, roles, and refresh_tokens tables using time-ordered UUIDv7 primary keys, partial case-insensitive unique email indexes, soft deletes, and optimistic locking.',
  },
  {
    icon: Mail,
    title: 'Redis OTP Engine & Mailpit',
    description:
      'Six-digit CSPRNG OTPs are hashed with HMAC-SHA256 + server pepper inside Redis with TTL, max-attempt caps, and resend cooldowns. Emails dispatch asynchronously on virtual threads with Spring Framework 7 native @Retryable.',
  },
  {
    icon: Cpu,
    title: 'Modern Java 25 & Spring Boot 4',
    description:
      'Uses Scoped Values (JEP 506), Compact Object Headers (JEP 519), Records, Sealed Interfaces with exhaustive pattern-matching switch, JSpecify null-safety, Jackson 3, and RFC 9457 ProblemDetail error responses.',
  },
  {
    icon: Lock,
    title: 'React 19 + TypeScript Frontend',
    description:
      'Single-flight refresh token rotation prevents false reuse detection across parallel requests. Access tokens stay strictly in memory, and Vite proxies /api and /actuator directly to the API Gateway in dev.',
  },
];

export function AboutPage() {
  return (
    <div className="mx-auto max-w-6xl px-4 py-14 sm:px-6">
      <div className="max-w-2xl">
        <span className="inline-flex rounded-full border border-indigo-200 bg-indigo-50 px-3 py-1 text-xs font-medium text-indigo-700">
          About the Platform
        </span>
        <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">
          One clean foundation for every product idea that comes next.
        </h1>
        <p className="mt-4 text-base leading-relaxed text-slate-600">
          Instead of rebuilding authentication, rate limiting, circuit breakers, and user management
          for every new project, this repository packages those cross-cutting concerns into two
          reusable Java microservices paired with a clean React + TypeScript web shell.
        </p>
      </div>

      {/* Request Flow Strip */}
      <Card className="mt-10 bg-white">
        <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
          Request Flow
        </h2>
        <div className="mt-4 flex flex-col items-stretch gap-3 sm:flex-row sm:items-center">
          {[
            { label: 'React Web App', sub: 'localhost:5173' },
            { label: 'API Gateway', sub: 'JWKS · Rate Limit · CB (:8080)' },
            { label: 'User Service', sub: 'Auth · OTP · CRUD (:8081)' },
            { label: 'PostgreSQL / Redis', sub: 'Persistence & OTP TTL' },
          ].map((node, index, arr) => (
            <div key={node.label} className="flex flex-1 items-center gap-3">
              <div className="w-full rounded-lg border border-slate-200 bg-slate-50 px-4 py-3">
                <p className="text-sm font-semibold text-slate-900">{node.label}</p>
                <p className="text-xs text-slate-500">{node.sub}</p>
              </div>
              {index < arr.length - 1 && (
                <ArrowRight className="hidden h-4 w-4 shrink-0 text-slate-400 sm:block" />
              )}
            </div>
          ))}
        </div>
      </Card>

      {/* Architecture Cards */}
      <div className="mt-8 grid gap-5 md:grid-cols-2 lg:grid-cols-3">
        {stack.map(({ icon: Icon, title, description }) => (
          <Card key={title}>
            <div className="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600">
              <Icon className="h-5 w-5" />
            </div>
            <h3 className="mt-4 text-base font-semibold text-slate-900">{title}</h3>
            <p className="mt-2 text-sm leading-relaxed text-slate-500">{description}</p>
          </Card>
        ))}
      </div>

      <div className="mt-12 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 sm:p-8">
        <div>
          <h2 className="text-lg font-bold text-slate-900">Ready to try the live auth flow?</h2>
          <p className="mt-1 text-sm text-slate-500">
            Create an account, verify your OTP email in Mailpit, and explore your profile settings.
          </p>
        </div>
        <div className="flex gap-3">
          <Link to="/register">
            <Button>Create account</Button>
          </Link>
          <Link to="/login">
            <Button variant="secondary">Sign in</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
