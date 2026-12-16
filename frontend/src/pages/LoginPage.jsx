import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { AlertTriangle, BookOpen, Eye, EyeOff, Lock } from 'lucide-react';
import { normalizeApiError } from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { useToast } from '@/hooks/useToast';
import { ThemeToggle } from '@/components/ThemeToggle';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';

export default function LoginPage() {
  const { user, loading: authLoading, login } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');

  if (!authLoading && user) {
    const fallback = user.role === 'LIBRARIAN' ? '/admin/dashboard' : '/app/dashboard';
    return <Navigate to={fallback} replace />;
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setErrorMessage('');

    const trimmedEmail = email.trim();
    if (!trimmedEmail || !password) {
      setErrorMessage('Enter both your institutional email address and password.');
      return;
    }

    setSubmitting(true);
    try {
      const authenticated = await login(trimmedEmail, password);
      showToast({
        title: `Welcome back, ${authenticated.name}`,
        description: `Signed in as ${authenticated.role.toLowerCase()}.`,
      });
      const defaultPath =
        authenticated.role === 'LIBRARIAN' ? '/admin/dashboard' : '/app/dashboard';
      const requestedFrom = location.state?.from;
      const safeTarget =
        requestedFrom &&
        ((authenticated.role === 'LIBRARIAN' && !requestedFrom.startsWith('/app/dashboard')) ||
          (authenticated.role === 'STUDENT' && !requestedFrom.startsWith('/admin')))
          ? requestedFrom
          : defaultPath;
      navigate(safeTarget, { replace: true });
    } catch (err) {
      const parsed = normalizeApiError(err, 'Invalid email or password.');
      setErrorMessage(parsed.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col justify-between bg-[#F7F6F2] px-4 py-8 text-[#202622]">
      <div className="mx-auto flex w-full max-w-md items-center justify-between">
        <Link
          to="/"
          className="flex items-center gap-2.5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#263F35] text-white">
            <BookOpen className="h-4 w-4" strokeWidth={1.75} />
          </div>
          <span className="font-editorial text-xl font-semibold tracking-tight text-[#202622]">
            Libra
          </span>
        </Link>
        <div className="flex items-center gap-3">
          <Link to="/about" className="text-xs font-medium text-[#5A625D] hover:text-[#202622]">
            About Libra
          </Link>
          <ThemeToggle />
        </div>
      </div>

      <div className="mx-auto my-8 w-full max-w-md">
        <Card>
          <CardHeader className="space-y-1.5 pb-4">
            <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
              <Lock className="h-3.5 w-3.5" />
              Session Authentication
            </div>
            <CardTitle className="font-editorial text-2xl font-semibold">
              Sign in to your library account
            </CardTitle>
            <CardDescription>
              Use your assigned student or librarian credentials. Your role workspace loads
              automatically.
            </CardDescription>
          </CardHeader>

          <CardContent>
            {errorMessage && (
              <Alert variant="destructive" className="mb-4">
                <div className="flex items-start gap-2.5">
                  <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                  <div>
                    <AlertTitle>Sign-in failed</AlertTitle>
                    <AlertDescription>{errorMessage}</AlertDescription>
                  </div>
                </div>
              </Alert>
            )}

            <form onSubmit={handleSubmit} className="space-y-4" noValidate>
              <div className="space-y-1.5">
                <Label htmlFor="login-email">Email address</Label>
                <Input
                  id="login-email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  placeholder="name@example.test"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  disabled={submitting}
                  required
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="login-password">Password</Label>
                <div className="relative">
                  <Input
                    id="login-password"
                    name="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    placeholder="Enter your password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    disabled={submitting}
                    className="pr-10"
                    required
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="absolute inset-y-0 right-0 flex items-center px-3 text-[#5A625D] hover:text-[#202622]"
                  >
                    {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
              </div>

              <Button type="submit" className="w-full" disabled={submitting || authLoading}>
                {submitting ? 'Signing in...' : 'Sign in'}
              </Button>
            </form>

            <p className="mt-5 border-t border-[#E3E1D9] pt-4 text-xs leading-relaxed text-[#5A625D]">
              Student accounts are provisioned by the library staff. Public self-registration is
              disabled.
            </p>
          </CardContent>
        </Card>
      </div>

      <p className="text-center text-xs text-[#5A625D]">
        Protected institutional session · Role-based library access.
      </p>
    </div>
  );
}
