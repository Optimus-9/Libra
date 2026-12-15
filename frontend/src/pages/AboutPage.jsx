import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, BookOpen, Compass, Database, Server, Users } from 'lucide-react';
import { fetchApplicationHealth, fetchDatabaseHealth } from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { PublicHeader } from '@/components/PublicHeader';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export default function AboutPage() {
  const { user, isLibrarian } = useAuth();
  const [health, setHealth] = useState({ app: 'Checking...', db: 'Checking...', ok: false });

  useEffect(() => {
    const controller = new AbortController();
    Promise.allSettled([
      fetchApplicationHealth(controller.signal),
      fetchDatabaseHealth(controller.signal),
    ]).then(([appRes, dbRes]) => {
      if (controller.signal.aborted) return;
      const appOk = appRes.status === 'fulfilled' && appRes.value.data?.status === 'UP';
      const dbOk =
        dbRes.status === 'fulfilled' &&
        dbRes.value.httpStatus === 200 &&
        dbRes.value.data?.status === 'UP';
      setHealth({
        app: appOk ? 'UP (200)' : 'Unavailable',
        db: dbOk ? 'Reachable (200)' : 'Unavailable (503)',
        ok: appOk && dbOk,
      });
    });
    return () => controller.abort();
  }, []);

  return (
    <div className="min-h-screen bg-[#F7F6F2] text-[#202622]">
      <PublicHeader />

      <main className="mx-auto max-w-4xl px-4 py-10 sm:px-6 sm:py-14">
        <Link
          to={user ? (isLibrarian ? '/admin/dashboard' : '/app/dashboard') : '/'}
          className="inline-flex items-center gap-1.5 text-xs font-medium text-[#5A625D] hover:text-[#202622]"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          Back
        </Link>

        <p className="mt-6 text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
          Campus Library Guide
        </p>
        <h1 className="font-editorial mt-2 text-3xl font-semibold tracking-tight text-[#202622]">
          About Libra
        </h1>
        <p className="mt-3 text-sm leading-relaxed text-[#5A625D] sm:text-base">
          Libra is the digital catalogue and circulation portal for campus readers and library
          staff—making it simple to search titles, confirm live copy availability, and walk straight
          to the exact shelf in the reading stacks.
        </p>

        <div className="mt-8 grid gap-5 sm:grid-cols-2">
          <Card>
            <CardHeader>
              <div className="flex items-center gap-2">
                <BookOpen className="h-4 w-4 text-[#263F35]" />
                <CardTitle>For Students &amp; Readers</CardTitle>
              </div>
              <CardDescription>Fast discovery across academic subjects</CardDescription>
            </CardHeader>
            <CardContent className="space-y-2 text-xs leading-relaxed text-[#5A625D]">
              <p>
                <strong className="text-[#202622]">Search &amp; Filters:</strong> Browse volumes by
                title, author, ISBN, or subject tag and filter immediately to copies currently on the
                shelf.
              </p>
              <p>
                <strong className="text-[#202622]">Physical Shelf Locator:</strong> Every book
                detail page lists floor, rack, and shelf coordinates for quick stack navigation.
              </p>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <div className="flex items-center gap-2">
                <Users className="h-4 w-4 text-[#B68D57]" />
                <CardTitle>For Library Staff</CardTitle>
              </div>
              <CardDescription>Controlled inventory and member directory</CardDescription>
            </CardHeader>
            <CardContent className="space-y-2 text-xs leading-relaxed text-[#5A625D]">
              <p>
                <strong className="text-[#202622]">Catalogue &amp; Stock Control:</strong> Add new
                editions, keep bibliographic records current, adjust copy quantities, and archive
                retired volumes safely.
              </p>
              <p>
                <strong className="text-[#202622]">Member Administration:</strong> Provision
                student accounts and maintain department and subject preference records.
              </p>
            </CardContent>
          </Card>
        </div>

        <Card className="mt-6">
          <CardHeader className="flex flex-row items-center justify-between gap-4">
            <div className="flex items-start gap-2.5">
              <Compass className="mt-0.5 h-4 w-4 text-[#263F35]" />
              <div>
                <CardTitle>Library Service Status</CardTitle>
                <CardDescription>
                  Live availability of the digital catalogue and collection records
                </CardDescription>
              </div>
            </div>
            <Badge variant={health.ok ? 'success' : 'warning'}>
              {health.ok ? 'Operational' : 'Check Status'}
            </Badge>
          </CardHeader>
          <CardContent className="grid gap-3 sm:grid-cols-2">
            <div className="flex items-center justify-between rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] px-4 py-3 text-xs">
              <span className="flex items-center gap-2 font-medium text-[#202622]">
                <Server className="h-4 w-4 text-[#263F35]" />
                Catalogue Service
              </span>
              <span className="font-mono text-[#5A625D]">{health.app}</span>
            </div>
            <div className="flex items-center justify-between rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] px-4 py-3 text-xs">
              <span className="flex items-center gap-2 font-medium text-[#202622]">
                <Database className="h-4 w-4 text-[#263F35]" />
                Collection Database
              </span>
              <span className="font-mono text-[#5A625D]">{health.db}</span>
            </div>
          </CardContent>
        </Card>

        <div className="mt-8 flex flex-wrap gap-3">
          <Link to={user ? (isLibrarian ? '/admin/dashboard' : '/app/dashboard') : '/login'}>
            <Button>{user ? 'Return to Workspace' : 'Sign in to Libra'}</Button>
          </Link>
        </div>
      </main>
    </div>
  );
}
