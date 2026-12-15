import { useCallback, useEffect, useState } from 'react';
import { HashRouter, Navigate, Route, Routes } from 'react-router-dom';
import {
  BookOpen,
  CheckCircle2,
  Database,
  RefreshCw,
  Server,
  ShieldCheck,
  AlertTriangle,
} from 'lucide-react';
import {
  fetchApplicationHealth,
  fetchCsrfToken,
  fetchDatabaseHealth,
} from '@/api/client';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';

function StatusRow({ icon, label, endpoint, statusLabel, badgeVariant, detail, loading }) {
  const Icon = icon;
  return (
    <div className="flex flex-col gap-2 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2]/60 p-4 sm:flex-row sm:items-center sm:justify-between">
      <div className="flex items-start gap-3">
        <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-md border border-[#E3E1D9] bg-white text-[#263F35]">
          <Icon className="h-4 w-4" strokeWidth={1.75} />
        </div>
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-sm font-medium text-[#202622]">{label}</span>
            <code className="rounded bg-[#F0EFE9] px-1.5 py-0.5 font-mono text-[11px] text-[#5A625D]">
              {endpoint}
            </code>
          </div>
          <p className="mt-1 text-xs leading-relaxed text-[#5A625D]">{detail}</p>
        </div>
      </div>
      <div className="shrink-0 self-start sm:self-center">
        <Badge variant={loading ? 'neutral' : badgeVariant}>
          {loading ? 'Checking...' : statusLabel}
        </Badge>
      </div>
    </div>
  );
}

async function fetchConnectivitySnapshot(signal) {
  const [appResult, dbResult, csrfResult] = await Promise.allSettled([
    fetchApplicationHealth(signal),
    fetchDatabaseHealth(signal),
    fetchCsrfToken(signal),
  ]);

  const appState =
    appResult.status === 'fulfilled'
      ? {
          ok: appResult.value.data?.status === 'UP',
          statusLabel: `${appResult.value.data?.status || 'UP'} (${appResult.value.httpStatus})`,
          detail: `Service "${appResult.value.data?.service || 'libra-backend'}" responded through the Vite /api proxy.`,
        }
      : {
          ok: false,
          statusLabel: 'Unreachable',
          detail:
            'Could not reach Spring Boot at /api/health. Confirm the backend is running on port 8080.',
        };

  const dbState =
    dbResult.status === 'fulfilled'
      ? {
          ok: dbResult.value.httpStatus === 200 && dbResult.value.data?.status === 'UP',
          statusLabel:
            dbResult.value.httpStatus === 200 && dbResult.value.data?.status === 'UP'
              ? 'Reachable (200)'
              : 'Unavailable (503)',
          detail:
            dbResult.value.data?.message ||
            'Database connectivity check reported unavailable.',
        }
      : {
          ok: false,
          statusLabel: 'Check Failed',
          detail: 'Database check could not reach the backend API.',
        };

  const csrfState =
    csrfResult.status === 'fulfilled'
      ? {
          ok: Boolean(csrfResult.value.data?.token),
          statusLabel: `Ready (${csrfResult.value.httpStatus})`,
          detail: `Session CSRF header "${csrfResult.value.data?.headerName || 'X-CSRF-TOKEN'}" issued with Cache-Control: no-store.`,
        }
      : {
          ok: false,
          statusLabel: 'Unreachable',
          detail: 'Could not retrieve Spring Security CSRF token from /api/auth/csrf.',
        };

  return {
    appState,
    dbState,
    csrfState,
    checkedAt: new Date().toLocaleTimeString(),
  };
}

function FoundationCheckPage() {
  const [loading, setLoading] = useState(true);
  const [lastChecked, setLastChecked] = useState(null);
  const [appState, setAppState] = useState({
    ok: false,
    statusLabel: 'Pending',
    detail: 'Waiting for Spring Boot API response via Vite /api proxy.',
  });
  const [dbState, setDbState] = useState({
    ok: false,
    statusLabel: 'Pending',
    detail: 'Waiting for MongoDB readiness check.',
  });
  const [csrfState, setCsrfState] = useState({
    ok: false,
    statusLabel: 'Pending',
    detail: 'Waiting for Spring Security CSRF token endpoint.',
  });

  const applySnapshot = useCallback((snapshot) => {
    setAppState(snapshot.appState);
    setDbState(snapshot.dbState);
    setCsrfState(snapshot.csrfState);
    setLastChecked(snapshot.checkedAt);
    setLoading(false);
  }, []);

  const handleRecheck = useCallback(async () => {
    setLoading(true);
    const snapshot = await fetchConnectivitySnapshot();
    applySnapshot(snapshot);
  }, [applySnapshot]);

  useEffect(() => {
    const controller = new AbortController();
    fetchConnectivitySnapshot(controller.signal)
      .then((snapshot) => {
        if (!controller.signal.aborted) {
          applySnapshot(snapshot);
        }
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [applySnapshot]);

  return (
    <div className="min-h-screen bg-[#F7F6F2] text-[#202622]">
      <header className="border-b border-[#E3E1D9] bg-white/80">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-3.5 sm:px-6">
          <div className="flex items-center gap-2.5">
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#263F35] text-white">
              <BookOpen className="h-4 w-4" strokeWidth={1.75} />
            </div>
            <div>
              <span className="font-editorial text-lg font-semibold tracking-tight text-[#202622]">
                Libra
              </span>
              <span className="ml-2 text-xs text-[#5A625D]">Smart Library Management System</span>
            </div>
          </div>
          <Badge variant="accent">Phase 0 · Foundation</Badge>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-4 py-10 sm:px-6 sm:py-14">
        <div className="max-w-2xl">
          <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
            System Foundation &amp; Connectivity
          </p>
          <h1 className="font-editorial mt-2 text-3xl font-semibold tracking-tight text-[#202622] sm:text-4xl">
            Discover. Borrow. Read. Repeat.
          </h1>
          <p className="mt-3 text-sm leading-relaxed text-[#5A625D] sm:text-base">
            Phase 0 establishes the React + Vite + Tailwind frontend, the Java Spring Boot
            backend, Spring Security CSRF protection, and credential-safe MongoDB Atlas readiness
            probes. Catalogue, member accounts, circulation, and intelligent features begin in
            Phase 1.
          </p>
        </div>

        <div className="mt-8 grid gap-6 lg:grid-cols-3">
          <Card className="lg:col-span-2">
            <CardHeader className="flex flex-col gap-3 border-b border-[#E3E1D9] pb-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <CardTitle>Live Stack Connectivity</CardTitle>
                <CardDescription>
                  Verified via same-origin relative <code className="font-mono text-xs">/api</code>{' '}
                  requests through the Vite development proxy.
                </CardDescription>
              </div>
              <Button
                variant="outline"
                size="sm"
                onClick={handleRecheck}
                disabled={loading}
              >
                <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
                {loading ? 'Checking' : 'Re-check'}
              </Button>
            </CardHeader>
            <CardContent className="space-y-3 pt-5">
              <StatusRow
                icon={Server}
                label="Java Backend API"
                endpoint="GET /api/health"
                statusLabel={appState.statusLabel}
                badgeVariant={appState.ok ? 'success' : 'destructive'}
                detail={appState.detail}
                loading={loading}
              />
              <StatusRow
                icon={Database}
                label="MongoDB Atlas Probe"
                endpoint="GET /api/health/db"
                statusLabel={dbState.statusLabel}
                badgeVariant={dbState.ok ? 'success' : 'warning'}
                detail={dbState.detail}
                loading={loading}
              />
              <StatusRow
                icon={ShieldCheck}
                label="Spring Security CSRF"
                endpoint="GET /api/auth/csrf"
                statusLabel={csrfState.statusLabel}
                badgeVariant={csrfState.ok ? 'success' : 'destructive'}
                detail={csrfState.detail}
                loading={loading}
              />
              {lastChecked && (
                <p className="pt-1 text-right font-mono text-[11px] text-[#5A625D] tabular-nums">
                  Last checked at {lastChecked}
                </p>
              )}
            </CardContent>
          </Card>

          <div className="space-y-4">
            <Card>
              <CardHeader>
                <CardTitle>Architecture Boundary</CardTitle>
                <CardDescription>Locked engineering constraints</CardDescription>
              </CardHeader>
              <CardContent className="space-y-3 text-xs leading-relaxed text-[#5A625D]">
                <div className="flex items-start gap-2">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
                  <span>
                    <strong className="font-medium text-[#202622]">Backend:</strong> Java 21 target
                    on Spring Boot 4.1.3 with Spring Security and Spring Data MongoDB.
                  </span>
                </div>
                <div className="flex items-start gap-2">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
                  <span>
                    <strong className="font-medium text-[#202622]">Frontend:</strong> React + Vite +
                    Tailwind CSS v4 (strictly presentation only).
                  </span>
                </div>
                <div className="flex items-start gap-2">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
                  <span>
                    <strong className="font-medium text-[#202622]">Database:</strong> MongoDB Atlas
                    (<code className="font-mono">LibraCluster / libra_db</code>) via backend env{' '}
                    <code className="font-mono">MONGODB_URI</code>.
                  </span>
                </div>
              </CardContent>
            </Card>

            {!loading && !dbState.ok && (
              <Alert variant="warning">
                <div className="flex items-start gap-2.5">
                  <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                  <div>
                    <AlertTitle>Database Credentials Needed</AlertTitle>
                    <AlertDescription>
                      Set <code className="font-mono text-xs">MONGODB_URI</code> in the backend
                      environment before running live Atlas persistence in Phase 1.
                    </AlertDescription>
                  </div>
                </div>
              </Alert>
            )}
          </div>
        </div>
      </main>
    </div>
  );
}

export default function App() {
  return (
    <HashRouter>
      <Routes>
        <Route path="/" element={<FoundationCheckPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </HashRouter>
  );
}
