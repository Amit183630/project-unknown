import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, CheckCircle2, Database, Layers, Shield, Zap } from 'lucide-react';
import { userApi } from '../api/userApi';
import { useAuth } from '../context/AuthContext';
import { Button, Card } from '../components/ui/Primitives';

const sampleActivity = [
  { label: 'Gateway routes synced', time: '2m ago', color: 'bg-emerald-500' },
  { label: 'JWKS key verified', time: '14m ago', color: 'bg-emerald-500' },
  { label: 'PostgreSQL schema ready', time: '1h ago', color: 'bg-indigo-500' },
];

const sampleCards = [
  {
    icon: Zap,
    title: 'Modular Workspace',
    description: 'Plug in future product services like orders, billing, or notifications in minutes.',
  },
  {
    icon: Shield,
    title: 'Zero-Trust Identity',
    description: 'Argon2id passwords, RS256 access tokens, and rotating refresh tokens with reuse detection.',
  },
  {
    icon: Database,
    title: 'Production Storage',
    description: 'PostgreSQL + Flyway versioned migrations with UUIDv7 keys and Redis for ephemeral OTPs.',
  },
];

export function HomePage() {
  const { isAuthenticated, user } = useAuth();
  const [gatewayStatus, setGatewayStatus] = useState<'checking' | 'up' | 'down'>('checking');

  useEffect(() => {
    let active = true;
    userApi
      .getGatewayHealth()
      .then((health) => {
        if (active) setGatewayStatus(health?.status === 'UP' ? 'up' : 'down');
      })
      .catch(() => {
        if (active) setGatewayStatus('down');
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="hero-glow">
      {/* Hero Section */}
      <section className="mx-auto max-w-6xl px-4 pb-12 pt-16 text-center sm:px-6 sm:pt-20">
        <div className="inline-flex items-center gap-2 rounded-full border border-indigo-200 bg-indigo-50/80 px-3.5 py-1 text-xs font-medium text-indigo-700">
          <Layers className="h-3.5 w-3.5" />
          Java 25 &middot; Spring Boot 4 &middot; Microservices Foundation
        </div>

        <h1 className="mx-auto mt-6 max-w-3xl text-4xl font-extrabold tracking-tight text-slate-900 sm:text-5xl lg:text-[54px] lg:leading-[1.1]">
          {isAuthenticated && user
            ? `Welcome back, ${user.displayName}.`
            : 'Build faster on a reusable backend foundation.'}
        </h1>

        <p className="mx-auto mt-5 max-w-2xl text-base leading-relaxed text-slate-500 sm:text-lg">
          Production-ready API routing, stateless RS256 authentication, email OTP verification,
          and resilient microservices architecture ready for your next product idea.
        </p>

        <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
          {isAuthenticated ? (
            <Link to="/profile">
              <Button size="lg">
                Open Profile
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          ) : (
            <Link to="/register">
              <Button size="lg">
                Get started
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          )}
          <Link to="/about">
            <Button variant="secondary" size="lg">
              Explore Architecture
            </Button>
          </Link>
        </div>
      </section>

      {/* 3-Column Bento Grid */}
      <section className="mx-auto max-w-6xl px-4 pb-8 sm:px-6">
        <div className="grid gap-5 md:grid-cols-3">
          {/* API Gateway Card */}
          <Card className="flex flex-col justify-between">
            <div>
              <div className="flex items-start justify-between gap-2">
                <h2 className="text-base font-semibold text-slate-900">API Gateway</h2>
                <span
                  className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                    gatewayStatus === 'up'
                      ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                      : gatewayStatus === 'down'
                        ? 'border-red-200 bg-red-50 text-red-700'
                        : 'border-slate-200 bg-slate-50 text-slate-500'
                  }`}
                >
                  <span
                    className={`h-1.5 w-1.5 rounded-full ${
                      gatewayStatus === 'up'
                        ? 'bg-emerald-500'
                        : gatewayStatus === 'down'
                          ? 'bg-red-500'
                          : 'bg-slate-400'
                    }`}
                  />
                  {gatewayStatus === 'up'
                    ? 'Healthy · 8080'
                    : gatewayStatus === 'down'
                      ? 'Offline · 8080'
                      : 'Checking…'}
                </span>
              </div>
              <p className="mt-2.5 text-sm leading-relaxed text-slate-500">
                Centralized edge routing, token validation, Redis rate limiting, and resilience
                policies on virtual threads.
              </p>
            </div>
            <div className="mt-5 flex flex-wrap gap-2">
              {['JWKS', 'Rate Limit', 'Circuit Breaker'].map((tag) => (
                <span
                  key={tag}
                  className="rounded-md border border-slate-200 bg-slate-50 px-2 py-0.5 text-xs font-medium text-slate-600"
                >
                  {tag}
                </span>
              ))}
            </div>
          </Card>

          {/* User Service Card */}
          <Card className="flex flex-col justify-between">
            <div>
              <div className="flex items-start justify-between gap-2">
                <h2 className="text-base font-semibold text-slate-900">User Service</h2>
                <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
                  <CheckCircle2 className="h-3 w-3" />
                  Active · 8081
                </span>
              </div>
              <p className="mt-2.5 text-sm leading-relaxed text-slate-500">
                Account lifecycle, Argon2id password hashing, email OTP verification, and
                configurable MFA sign-in flows.
              </p>
            </div>
            <div className="mt-5 flex flex-wrap gap-2">
              {['Argon2id', 'OTP', 'PostgreSQL'].map((tag) => (
                <span
                  key={tag}
                  className="rounded-md border border-slate-200 bg-slate-50 px-2 py-0.5 text-xs font-medium text-slate-600"
                >
                  {tag}
                </span>
              ))}
            </div>
          </Card>

          {/* Sample Quickstart Activity Card */}
          <Card>
            <h2 className="text-base font-semibold text-slate-900">Quickstart Activity</h2>
            <ul className="mt-4 space-y-3">
              {sampleActivity.map((item) => (
                <li
                  key={item.label}
                  className="flex items-center justify-between gap-3 text-sm"
                >
                  <span className="flex items-center gap-2.5 text-slate-700">
                    <span className={`h-2 w-2 rounded-full ${item.color}`} />
                    {item.label}
                  </span>
                  <span className="shrink-0 text-xs text-slate-400">{item.time}</span>
                </li>
              ))}
            </ul>
          </Card>
        </div>
      </section>

      {/* Stat Metric Strip */}
      <section className="mx-auto max-w-4xl px-4 pb-12 pt-4 sm:px-6">
        <div className="grid divide-y divide-slate-200 rounded-2xl border border-slate-200 bg-white shadow-2xs sm:grid-cols-3 sm:divide-x sm:divide-y-0">
          <div className="px-6 py-5 text-center">
            <p className="text-2xl font-bold tracking-tight text-slate-900">99.9%</p>
            <p className="mt-0.5 text-xs font-medium text-slate-500">Target Availability</p>
          </div>
          <div className="px-6 py-5 text-center">
            <p className="text-2xl font-bold tracking-tight text-slate-900">&lt; 15ms</p>
            <p className="mt-0.5 text-xs font-medium text-slate-500">Gateway Overhead</p>
          </div>
          <div className="px-6 py-5 text-center">
            <p className="text-2xl font-bold tracking-tight text-slate-900">RS256</p>
            <p className="mt-0.5 text-xs font-medium text-slate-500">Stateless Auth</p>
          </div>
        </div>
      </section>

      {/* Sample Content Feature Row */}
      <section className="mx-auto max-w-6xl px-4 pb-20 sm:px-6">
        <div className="mb-6 flex items-end justify-between gap-4">
          <div>
            <h2 className="text-xl font-bold tracking-tight text-slate-900">
              Built for rapid product iteration
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              Sample content cards showcasing how future features fit into this shell.
            </p>
          </div>
        </div>
        <div className="grid gap-5 md:grid-cols-3">
          {sampleCards.map(({ icon: Icon, title, description }) => (
            <Card key={title} className="transition hover:border-slate-300">
              <div className="inline-flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600">
                <Icon className="h-5 w-5" />
              </div>
              <h3 className="mt-4 text-sm font-semibold text-slate-900">{title}</h3>
              <p className="mt-1.5 text-sm leading-relaxed text-slate-500">{description}</p>
            </Card>
          ))}
        </div>
      </section>
    </div>
  );
}
