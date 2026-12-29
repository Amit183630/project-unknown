import { useCallback, useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, Lock, Search, Shield, Trash2, Unlock } from 'lucide-react';
import { ApiError } from '../api/client';
import { userApi } from '../api/userApi';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { ConfirmModal } from '../components/ConfirmModal';
import { RoleBadge, StatusBadge } from '../components/StatusBadge';
import { Button, Card, Spinner } from '../components/ui/Primitives';
import type { PageResponse, UserResponse, UserStatus } from '../types/api';

const STATUS_OPTIONS: Array<{ value: UserStatus | ''; label: string }> = [
  { value: '', label: 'All statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'PENDING_VERIFICATION', label: 'Pending Verification' },
  { value: 'LOCKED', label: 'Locked' },
  { value: 'DISABLED', label: 'Disabled' },
];

export function AdminUsersPage() {
  const { user: currentUser } = useAuth();
  const toast = useToast();

  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<UserResponse> | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<UserResponse | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await userApi.listUsers({
        q: query,
        status: statusFilter,
        page,
        size: 10,
      });
      setData(result);
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Failed to load users.';
      setError(message);
      toast.error(message);
    } finally {
      setLoading(false);
    }
  }, [query, statusFilter, page, toast]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      loadUsers();
    }, 200);
    return () => window.clearTimeout(timer);
  }, [loadUsers]);

  const handleStatusChange = async (target: UserResponse, nextStatus: UserStatus) => {
    setBusyId(target.id);
    try {
      await userApi.updateUserStatus(target.id, nextStatus);
      toast.success(`Updated ${target.email} to ${nextStatus}.`);
      await loadUsers();
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not update status.');
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleAdmin = async (target: UserResponse) => {
    const hasAdmin = target.roles.includes('ADMIN');
    const nextRoles = hasAdmin ? ['USER'] : ['USER', 'ADMIN'];
    setBusyId(target.id);
    try {
      await userApi.updateUserRoles(target.id, nextRoles);
      toast.success(
        hasAdmin ? `Removed ADMIN role from ${target.email}.` : `Granted ADMIN to ${target.email}.`,
      );
      await loadUsers();
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not update roles.');
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await userApi.deleteUser(deleteTarget.id);
      toast.success(`Deleted ${deleteTarget.email}.`);
      setDeleteTarget(null);
      await loadUsers();
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : 'Could not delete user.');
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <span className="inline-flex items-center gap-1.5 rounded-full border border-indigo-200 bg-indigo-50 px-2.5 py-0.5 text-xs font-medium text-indigo-700">
            <Shield className="h-3 w-3" />
            Admin RBAC
          </span>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">User Directory</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            Search, lock/activate, assign roles, or soft-delete accounts across the platform.
          </p>
        </div>
        {data && (
          <p className="text-sm text-slate-500">
            {data.totalElements} {data.totalElements === 1 ? 'user' : 'users'}
          </p>
        )}
      </div>

      {/* Filters */}
      <Card className="mt-6 p-4">
        <div className="flex flex-col gap-3 sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              placeholder="Search by email or display name…"
              value={query}
              onChange={(e) => {
                setQuery(e.target.value);
                setPage(0);
              }}
              className="h-10 w-full rounded-lg border border-slate-200 bg-white pl-9 pr-3 text-sm text-slate-900 placeholder:text-slate-400 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as UserStatus | '');
              setPage(0);
            }}
            aria-label="Filter by status"
            className="h-10 rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-700 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
          >
            {STATUS_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
        </div>
      </Card>

      {/* Table */}
      <Card className="mt-4 overflow-hidden p-0">
        {loading && !data ? (
          <div className="flex h-48 items-center justify-center">
            <Spinner />
          </div>
        ) : error && !data ? (
          <div className="flex flex-col items-center justify-center gap-3 py-16 text-center">
            <p className="text-sm text-red-600">{error}</p>
            <Button size="sm" variant="secondary" onClick={loadUsers}>
              Retry
            </Button>
          </div>
        ) : !data || data.items.length === 0 ? (
          <div className="py-16 text-center text-sm text-slate-500">No matching users found.</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[680px] text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50/80 text-xs font-semibold uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-5 py-3.5">User</th>
                  <th className="px-5 py-3.5">Status</th>
                  <th className="px-5 py-3.5">Roles</th>
                  <th className="px-5 py-3.5">MFA</th>
                  <th className="px-5 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {data.items.map((row) => {
                  const isSelf = row.id === currentUser?.id;
                  const isBusy = busyId === row.id;
                  const isActive = row.status === 'ACTIVE';

                  return (
                    <tr key={row.id} className="transition hover:bg-slate-50/60">
                      <td className="px-5 py-3.5">
                        <p className="font-medium text-slate-900">
                          {row.displayName}
                          {isSelf && (
                            <span className="ml-2 text-xs font-normal text-slate-400">(you)</span>
                          )}
                        </p>
                        <p className="text-xs text-slate-500">{row.email}</p>
                      </td>
                      <td className="px-5 py-3.5">
                        <StatusBadge status={row.status} />
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex flex-wrap gap-1.5">
                          {row.roles.map((r) => (
                            <RoleBadge key={r} role={r} />
                          ))}
                        </div>
                      </td>
                      <td className="px-5 py-3.5 text-xs text-slate-600">
                        {row.mfaEnabled ? 'On' : 'Off'}
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="flex items-center justify-end gap-1.5">
                          <Button
                            size="sm"
                            variant="secondary"
                            disabled={isBusy || isSelf}
                            onClick={() => handleToggleAdmin(row)}
                            title={
                              row.roles.includes('ADMIN') ? 'Remove ADMIN role' : 'Grant ADMIN role'
                            }
                          >
                            <Shield className="h-3.5 w-3.5" />
                            {row.roles.includes('ADMIN') ? 'Demote' : 'Make Admin'}
                          </Button>
                          <Button
                            size="sm"
                            variant="secondary"
                            disabled={isBusy || isSelf}
                            onClick={() =>
                              handleStatusChange(row, isActive ? 'LOCKED' : 'ACTIVE')
                            }
                            title={isActive ? 'Lock account' : 'Activate account'}
                          >
                            {isActive ? (
                              <Lock className="h-3.5 w-3.5" />
                            ) : (
                              <Unlock className="h-3.5 w-3.5" />
                            )}
                          </Button>
                          <Button
                            size="sm"
                            variant="danger"
                            disabled={isBusy || isSelf}
                            onClick={() => setDeleteTarget(row)}
                            title="Soft-delete account"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </Button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {data && data.totalPages > 1 && (
          <div className="flex items-center justify-between border-t border-slate-200 px-5 py-3 text-xs text-slate-600">
            <span>
              Page {data.page + 1} of {data.totalPages}
            </span>
            <div className="flex gap-2">
              <Button
                size="sm"
                variant="secondary"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                <ChevronLeft className="h-3.5 w-3.5" />
                Prev
              </Button>
              <Button
                size="sm"
                variant="secondary"
                disabled={page + 1 >= data.totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>
        )}
      </Card>

      <ConfirmModal
        open={Boolean(deleteTarget)}
        title={`Delete ${deleteTarget?.displayName ?? 'user'}?`}
        description={`This soft-deletes ${deleteTarget?.email ?? ''} and revokes all of their active sessions.`}
        confirmLabel="Delete User"
        loading={deleting}
        onConfirm={handleConfirmDelete}
        onClose={() => setDeleteTarget(null)}
      />
    </div>
  );
}
