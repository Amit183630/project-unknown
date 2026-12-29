import type { UserStatus } from '../types/api';

export function StatusBadge({ status }: { status: UserStatus }) {
  const styles: Record<UserStatus, string> = {
    ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    PENDING_VERIFICATION: 'bg-amber-50 text-amber-700 border-amber-200',
    LOCKED: 'bg-orange-50 text-orange-700 border-orange-200',
    DISABLED: 'bg-red-50 text-red-700 border-red-200',
  };
  const labels: Record<UserStatus, string> = {
    ACTIVE: 'Active',
    PENDING_VERIFICATION: 'Pending Verification',
    LOCKED: 'Locked',
    DISABLED: 'Disabled',
  };
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${styles[status]}`}
    >
      {labels[status]}
    </span>
  );
}

export function RoleBadge({ role }: { role: string }) {
  const isAdmin = role === 'ADMIN';
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold tracking-wide ${
        isAdmin
          ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
          : 'border-slate-200 bg-slate-100 text-slate-700'
      }`}
    >
      {role}
    </span>
  );
}

export function VerifiedBadge({ verified }: { verified: boolean }) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${
        verified
          ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
          : 'border-amber-200 bg-amber-50 text-amber-700'
      }`}
    >
      {verified ? 'Email Verified' : 'Unverified'}
    </span>
  );
}
