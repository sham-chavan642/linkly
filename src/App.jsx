import { useEffect, useState } from "react";
import { Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate, useParams } from "react-router-dom";
import {
  Activity, ArrowDown, ArrowDownRight, ArrowLeft, ArrowRight, ArrowUpRight, BarChart3, Check,
  ChevronDown, ChevronLeft, ChevronRight, CircleHelp, Copy, ExternalLink, Eye, EyeOff, Globe2,
  LayoutDashboard, Link2, LoaderCircle, LogOut, Menu, Moon, MoreHorizontal, Plus, Power, Search, Settings,
  ShieldCheck, Sparkles, Sun, Trash2, TrendingUp, Users, X, Zap,
} from "lucide-react";
import {
  Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from "recharts";
import api, { getErrorMessage } from "./api";

const tokenExists = () => Boolean(localStorage.getItem("smarturl-token") || sessionStorage.getItem("smarturl-token"));
const getSavedUser = () => {
  try { return JSON.parse(localStorage.getItem("smarturl-user") || sessionStorage.getItem("smarturl-user") || "null"); }
  catch { return null; }
};

function App() {
  const [user, setUser] = useState(getSavedUser);
  const [dark, setDark] = useState(() => localStorage.getItem("smarturl-theme") !== "light");
  const location = useLocation();

  useEffect(() => {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    localStorage.setItem("smarturl-theme", dark ? "dark" : "light");
  }, [dark]);

  const login = (data, remember) => {
    const storage = remember ? localStorage : sessionStorage;
    const other = remember ? sessionStorage : localStorage;
    other.removeItem("smarturl-token");
    other.removeItem("smarturl-user");
    storage.setItem("smarturl-token", data.token);
    storage.setItem("smarturl-user", JSON.stringify(data.user));
    setUser(data.user);
  };
  const clearSession = () => {
    localStorage.removeItem("smarturl-token");
    localStorage.removeItem("smarturl-user");
    sessionStorage.removeItem("smarturl-token");
    sessionStorage.removeItem("smarturl-user");
    setUser(null);
  };
  const logout = async () => {
    await api.post("/auth/logout");
    clearSession();
  };
  const onPublicRoute = !location.pathname.startsWith("/app");

  return (
    <Routes>
      <Route path="/" element={<Landing user={user} dark={dark} setDark={setDark} />} />
      <Route path="/login" element={tokenExists() ? <Navigate to="/app" replace /> : <AuthPage mode="login" onLogin={login} />} />
      <Route path="/register" element={tokenExists() ? <Navigate to="/app" replace /> : <AuthPage mode="register" onLogin={login} />} />
      <Route path="/app" element={tokenExists() ? <AppShell user={user} setUser={setUser} onLogout={logout} clearSession={clearSession} dark={dark} setDark={setDark} /> : <Navigate to="/login" replace state={{ from: location }} />}>
        <Route index element={<Dashboard />} />
        <Route path="links" element={<LinksPage />} />
        <Route path="links/:id" element={<LinkDetails />} />
        <Route path="analytics" element={<AnalyticsPage />} />
        <Route path="settings" element={<SettingsPage user={user} setUser={setUser} clearSession={clearSession} />} />
      </Route>
      <Route path="*" element={<Navigate to={onPublicRoute ? "/" : "/app"} replace />} />
    </Routes>
  );
}

function Brand({ compact = false }) {
  return <Link className={`brand ${compact ? "brand-compact" : ""}`} to="/"><span className="brand-mark"><Link2 size={18} /></span><span>Smart<span className="brand-accent">URL</span></span></Link>;
}

function ThemeButton({ dark, setDark }) {
  return <button className="icon-btn theme-toggle" type="button" onClick={() => setDark(!dark)} title={`Switch to ${dark ? "light" : "dark"} mode`} aria-label="Toggle theme">{dark ? <Sun size={18} /> : <Moon size={18} />}</button>;
}

function Landing({ user, dark, setDark }) {
  const [longUrl, setLongUrl] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();
  const shorten = async (event) => {
    event.preventDefault();
    if (busy) return;
    setError("");
    setResult(null);
    if (!user) {
      sessionStorage.setItem("smarturl-pending-url", longUrl);
      navigate("/login", { state: { notice: "Sign in to create your trackable short link." } });
      return;
    }
    setBusy(true);
    try {
      const { data } = await api.post("/urls", { originalUrl: longUrl });
      if (!data?.shortUrl) {
        setError("The server returned an incomplete short-link response.");
        return;
      }
      setResult(data);
    } catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  return (
    <div className="landing-page">
      <header className="public-nav">
        <Brand />
        <nav className="public-links"><a href="#features">Features</a><a href="#how-it-works">How it works</a><a href="#pricing">Pricing</a></nav>
        <div className="nav-actions"><ThemeButton dark={dark} setDark={setDark} />{user ? <Link to="/app" className="button button-primary button-small">Open dashboard <ArrowRight size={15} /></Link> : <><Link to="/login" className="nav-login">Log in</Link><Link to="/register" className="button button-primary button-small">Get started <ArrowRight size={15} /></Link></>}</div>
      </header>
      <main>
        <section className="hero">
          <div className="hero-glow" />
          <div className="hero-copy">
            <div className="eyebrow"><Sparkles size={14} /> YOUR LINKS, SUPERCHARGED</div>
            <h1>Shorten links.<br /><span>Track clicks.</span><br />Grow faster.</h1>
            <p className="hero-description">Turn long, messy URLs into memorable links — then see exactly how they perform.</p>
            <form className="shorten-form" onSubmit={shorten}>
              <Link2 size={19} /><input type="url" required placeholder="Paste your long URL here..." value={longUrl} onChange={(event) => setLongUrl(event.target.value)} />
              <button type="submit" className="button button-primary" disabled={busy}>{busy ? <LoaderCircle className="spin" size={17} /> : "Shorten link"} {!busy && <ArrowRight size={16} />}</button>
            </form>
            {error && <p className="form-error">{error}</p>}
            {result && <div className="result-card"><span className="result-icon"><Check size={18} /></span><div><small>Your link is ready</small><a href={result.shortUrl} target="_blank" rel="noreferrer">{result.shortUrl} <ExternalLink size={13} /></a></div><CopyButton text={result.shortUrl} /></div>}
            <div className="hero-proof"><span className="proof-avatars"><i>S</i><i>U</i><i>+</i></span><span>Made for links that go places</span><span className="proof-divider" /><ShieldCheck size={15} /><span>Private by design</span></div>
          </div>
          <div className="hero-art" aria-label="SmartURL analytics preview">
            <div className="orb orb-one" /><div className="orb orb-two" />
            <div className="preview-window">
              <div className="preview-top"><div className="window-dots"><i /><i /><i /></div><span>LINK OVERVIEW</span><MoreHorizontal size={16} /></div>
              <div className="preview-title">Clicks over time <span><span className="live-dot" /> Last 7 days</span></div>
              <div className="preview-number">24,891 <span>+18.6%</span></div>
              <div className="preview-chart"><ResponsiveContainer width="100%" height="100%"><AreaChart data={sampleTrend}><defs><linearGradient id="landingFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#a66aff" stopOpacity={0.4} /><stop offset="100%" stopColor="#a66aff" stopOpacity={0} /></linearGradient></defs><Area type="monotone" dataKey="clicks" stroke="#ae78ff" strokeWidth={2.5} fill="url(#landingFill)" /></AreaChart></ResponsiveContainer></div>
              <div className="preview-legend"><span>MON</span><span>TUE</span><span>WED</span><span>THU</span><span>FRI</span><span>SAT</span><span>SUN</span></div>
              <div className="preview-link"><span className="preview-link-icon"><Link2 size={15} /></span><div><strong>summer-launch</strong><small>smarturl.link/summer</small></div><span className="preview-link-clicks">8.2k <ArrowUpRight size={13} /></span></div>
            </div>
            <div className="float-card float-card-top"><span className="float-icon"><TrendingUp size={15} /></span><div><small>Click-through rate</small><strong>+32.8%</strong></div></div>
            <div className="float-card float-card-bottom"><span className="float-icon orange"><Zap size={15} /></span><div><small>Link is going places</small><strong>1,284 clicks today</strong></div><span className="float-pulse" /></div>
          </div>
        </section>
        <section className="trust-row"><span>BUILT FOR PEOPLE WHO BUILD</span><div><strong>creators</strong><strong>startups</strong><strong>teams</strong><strong>builders</strong></div></section>
        <section className="section features-section" id="features"><div className="section-heading"><span className="eyebrow">MORE THAN A SHORT LINK</span><h2>Every link has a<br /><span>bigger story.</span></h2><p>Everything you need to create smarter links and understand what happens next.</p></div><div className="feature-grid"><Feature icon={<Zap />} title="Links in a flash" text="Create clean, shareable short links in seconds. Add your own custom alias to make it unmistakably yours." /><Feature icon={<BarChart3 />} title="Insights that matter" text="See clicks as they happen and understand which of your links are getting the most attention." /><Feature icon={<ShieldCheck />} title="Privacy, built in" text="Useful aggregate click counts without collecting raw IP addresses or unnecessary personal data." /></div></section>
        <section className="section how-section" id="how-it-works"><div className="section-heading"><span className="eyebrow">SIMPLE BY DESIGN</span><h2>From long link to<br /><span>look at that.</span></h2></div><div className="steps-grid"><Step number="01" title="Drop in your link" text="Paste any valid URL you want to share." /><Step number="02" title="Make it yours" text="Pick a custom alias or let SmartURL create one." /><Step number="03" title="Watch it work" text="Share it anywhere. Track clicks in your dashboard." /></div></section>
        <section className="pricing-banner" id="pricing"><div><span className="eyebrow">SIMPLE START</span><h2>All the essentials.<br /><span>Zero guesswork.</span></h2><p>SmartURL is currently free to use. No payment processing or paid plans are enabled in this release.</p></div><Link to="/register" className="button button-primary">Create your free account <ArrowRight size={16} /></Link><div className="pricing-glow" /></section>
      </main>
      <footer className="footer"><Brand compact /><span>Make every link count.</span><small>© {new Date().getFullYear()} SmartURL. Built for better links.</small></footer>
    </div>
  );
}

function Feature({ icon, title, text }) {
  return <article className="feature-card"><span className="feature-icon">{icon}</span><h3>{title}</h3><p>{text}</p></article>;
}
function Step({ number, title, text }) {
  return <article className="step-card"><span>{number}</span><div><h3>{title}</h3><p>{text}</p></div><ArrowDownRight size={18} /></article>;
}

function AuthPage({ mode, onLogin }) {
  const isRegister = mode === "register";
  const [showPassword, setShowPassword] = useState(false);
  const [remember, setRemember] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [passwordMismatch, setPasswordMismatch] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const [notice] = useState(location.state?.notice || "");
  const checkPasswordMatch = (event) => {
    const form = new FormData(event.currentTarget);
    const password = form.get("password");
    const confirmation = form.get("confirmPassword");
    setPasswordMismatch(Boolean(confirmation && password !== confirmation));
  };
  const submit = async (event) => {
    event.preventDefault();
    if (busy) return;
    setError("");
    const form = new FormData(event.currentTarget);
    const name = form.get("name")?.trim();
    const email = form.get("email")?.trim();
    const password = form.get("password");
    if (isRegister && password !== form.get("confirmPassword")) return setError("Passwords do not match.");
    if (isRegister && password.length < 8) return setError("Use at least 8 characters for your password.");
    setBusy(true);
    try {
      const { data } = await api.post(`/auth/${isRegister ? "register" : "login"}`, isRegister ? { name, email, password } : { email, password });
      if (!data?.token || !data?.user) {
        setError("The server returned an incomplete sign-in response.");
        return;
      }
      onLogin(data, remember);
      const hasPendingUrl = Boolean(sessionStorage.getItem("smarturl-pending-url"));
      navigate(hasPendingUrl ? "/app/links" : location.state?.from?.pathname || "/app", { replace: true });
    } catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  return <div className="auth-page">
    <header className="auth-topbar"><Brand /><Link to="/" className="back-home"><ArrowLeft size={15} /> Back to home</Link></header>
    <main className="auth-main">
      <div className={`auth-card ${isRegister ? "auth-register" : ""}`}>
        <aside className="auth-welcome">
          <div className="auth-welcome-glow" /><div className="auth-welcome-content">
            <span className="auth-mark"><Link2 size={19} /></span>
            <span className="eyebrow">YOUR LINKS, IN GOOD HANDS</span>
            <h1>{isRegister ? <>A better way<br />to <span>share.</span></> : <>Welcome<br /><span>back.</span></>}</h1>
            <p>{isRegister ? "Create an account to start making every link count." : "Your links are working. Let's see where they've been."}</p>
            <div className="auth-mini-stat"><div className="mini-stat-icons"><i><BarChart3 size={14} /></i><i><Globe2 size={14} /></i><i><Activity size={14} /></i></div><span>Smart links. Clear insights.</span></div>
          </div>
          <span className="auth-deco deco-a" /><span className="auth-deco deco-b" />
        </aside>
        <section className="auth-form-panel"><div className="auth-form-wrap">
          <div className="auth-heading"><span className="eyebrow">{isRegister ? "GET STARTED" : "GOOD TO SEE YOU"}</span><h2>{isRegister ? "Create account" : "Sign in"}</h2><p>{isRegister ? "Start shortening links for free." : "Enter your details to access your workspace."}</p></div>
          {notice && <div className="auth-notice" role="status">{notice}</div>}
          <form onSubmit={submit} onChange={isRegister ? checkPasswordMatch : undefined} className="auth-form">
            {isRegister && <AuthField label="Full name" name="name" autoComplete="name" placeholder="Your name" required minLength={2} />}
            <AuthField label="Email address" name="email" type="email" autoComplete="email" placeholder="you@company.com" required />
            <label className="input-group"><span>Password</span><div className="password-wrap"><input name="password" type={showPassword ? "text" : "password"} autoComplete={isRegister ? "new-password" : "current-password"} placeholder="••••••••" minLength={isRegister ? 8 : 1} required /><button type="button" className="password-toggle" onClick={() => setShowPassword(!showPassword)} aria-label={showPassword ? "Hide password" : "Show password"}>{showPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div>{isRegister && <small className="field-hint">At least 8 characters</small>}</label>
            {isRegister && <label className="input-group"><span>Confirm password</span><input name="confirmPassword" type={showPassword ? "text" : "password"} autoComplete="new-password" placeholder="Enter password again" required minLength={8} aria-invalid={passwordMismatch} aria-describedby={passwordMismatch ? "confirm-password-error" : undefined} />{passwordMismatch && <small className="field-error" id="confirm-password-error" role="status">Passwords do not match.</small>}</label>}
            {!isRegister && <label className="remember-row"><span><input type="checkbox" checked={remember} onChange={(event) => setRemember(event.target.checked)} /> Keep me signed in</span><span className="session-note">Secure session</span></label>}
            {error && <div className="auth-error" role="alert">{error}</div>}
            <button type="submit" className="button button-primary auth-submit" disabled={busy}>{busy ? <LoaderCircle className="spin" size={18} /> : isRegister ? "Create account" : "Sign in"} {!busy && <ArrowRight size={17} />}</button>
          </form>
          <p className="auth-switch">{isRegister ? "Already have an account?" : "New to SmartURL?"} <Link to={isRegister ? "/login" : "/register"}>{isRegister ? "Sign in" : "Create account"}</Link></p>
          <div className="auth-secure"><ShieldCheck size={14} /> Your account is protected with secure encryption</div>
        </div></section>
      </div>
    </main>
    <footer className="auth-footer"><span>© {new Date().getFullYear()} SmartURL</span><span>Thoughtful links, every day.</span></footer>
  </div>;
}

function AuthField({ label, name, type = "text", ...props }) {
  return <label className="input-group"><span>{label}</span><input type={type} name={name} {...props} /></label>;
}

function AppShell({ user, setUser, onLogout, clearSession, dark, setDark }) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [logoutError, setLogoutError] = useState("");
  const location = useLocation();
  const currentTitle = location.pathname.includes("/links/") ? "Link details" : location.pathname.includes("links") ? "My links" : location.pathname.includes("analytics") ? "Analytics" : location.pathname.includes("settings") ? "Settings" : "Overview";
  return <div className="app-shell">
    <aside className={`sidebar ${mobileOpen ? "sidebar-open" : ""}`}>
      <div className="sidebar-brand-row"><Brand /><button className="icon-btn mobile-close" onClick={() => setMobileOpen(false)} aria-label="Close menu"><X size={19} /></button></div>
      <div className="workspace-switch"><span className="workspace-avatar">{(user?.name || "S").slice(0, 1).toUpperCase()}</span><div><strong>{user?.name || "My workspace"}</strong><small>Personal workspace</small></div><ChevronDown size={15} /></div>
      <span className="nav-label">WORKSPACE</span>
      <nav className="side-nav">
        <SideLink to="/app" icon={<LayoutDashboard size={18} />} label="Overview" end onClick={() => setMobileOpen(false)} />
        <SideLink to="/app/links" icon={<Link2 size={18} />} label="My links" onClick={() => setMobileOpen(false)} />
        <SideLink to="/app/analytics" icon={<BarChart3 size={18} />} label="Analytics" onClick={() => setMobileOpen(false)} />
      </nav>
      <div className="sidebar-bottom">
        <div className="sidebar-help"><span><CircleHelp size={17} /></span><div><strong>Need a hand?</strong><small>Visit our help center</small></div><ArrowUpRight size={14} /></div>
        <SideLink to="/app/settings" icon={<Settings size={18} />} label="Settings" onClick={() => setMobileOpen(false)} />
        <button className="side-link logout-link" onClick={async () => { setLogoutError(""); try { await onLogout(); } catch (requestError) { setLogoutError(getErrorMessage(requestError)); } }}><LogOut size={18} /><span>Log out</span></button>
        <div className="sidebar-user"><span className="user-avatar">{(user?.name || "S").slice(0, 1).toUpperCase()}</span><div><strong>{user?.name || "SmartURL user"}</strong><small>{user?.email || "Signed in"}</small></div><MoreHorizontal size={18} /></div>
      </div>
    </aside>
    {mobileOpen && <button className="mobile-backdrop" onClick={() => setMobileOpen(false)} aria-label="Close navigation" />}
    <main className="app-main">
      <header className="app-topbar"><button className="icon-btn mobile-menu" onClick={() => setMobileOpen(true)} aria-label="Open menu"><Menu size={20} /></button><div className="breadcrumbs"><span>Workspace</span><ChevronRight size={14} /><strong>{currentTitle}</strong></div><div className="topbar-actions"><div className="topbar-status"><span className="live-dot" /> All systems operational</div><ThemeButton dark={dark} setDark={setDark} /><button className="topbar-avatar" title={user?.name}>{(user?.name || "S").slice(0, 1).toUpperCase()}</button></div></header>
      <div className="page-content">{logoutError && <Notice message={logoutError} />}<Routes><Route index element={<Dashboard />} /><Route path="links" element={<LinksPage />} /><Route path="links/:id" element={<LinkDetails />} /><Route path="analytics" element={<AnalyticsPage />} /><Route path="settings" element={<SettingsPage user={user} setUser={setUser} clearSession={clearSession} dark={dark} setDark={setDark} />} /></Routes></div>
      <footer className="app-footer"><span>SmartURL <span className="footer-dot">·</span> Every link has a story.</span><span>Made for better sharing <Sparkles size={12} /></span></footer>
    </main>
  </div>;
}

function SideLink({ to, icon, label, end, onClick }) {
  return <NavLink to={to} end={end} onClick={onClick} className={({ isActive }) => `side-link ${isActive ? "active" : ""}`}>{icon}<span>{label}</span>{label === "My links" && <span className="nav-count">↗</span>}</NavLink>;
}

function PageTitle({ eyebrow = "YOUR WORKSPACE", title, description, actions }) {
  return <div className="page-title-row"><div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1>{description && <p>{description}</p>}</div>{actions && <div className="page-title-actions">{actions}</div>}</div>;
}

function Dashboard() {
  const [summary, setSummary] = useState(null);
  const [links, setLinks] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let active = true;
    const load = () => {
      setLoading(true);
      setError("");
      Promise.all([api.get("/analytics/summary"), api.get("/urls", { params: { page: 0, size: 5 } })])
        .then(([stats, urls]) => { if (active) { setSummary(stats.data || null); setLinks(getPageContent(urls.data)); } })
        .catch((requestError) => { if (active) setError(getErrorMessage(requestError)); })
        .finally(() => { if (active) setLoading(false); });
    };
    load();
    const timer = window.setInterval(load, 30000);
    return () => { active = false; window.clearInterval(timer); };
  }, [reload]);
  return <><PageTitle eyebrow="MONDAY, LET'S MAKE IT COUNT" title="Your overview" description="Here’s how your links are doing." actions={<Link to="/app/links" className="button button-primary"><Plus size={17} /> Create a link</Link>} />
    {error && <Notice message={error} onRetry={() => setReload(reload + 1)} />}
    <div className="metric-grid">
      <MetricCard title="Total clicks" value={formatNumber(summary?.totalClicks)} change={formatPercent(summary?.weekChangePercent)} icon={<Activity size={17} />} trend={summary?.weekChangePercent >= 0 ? "up" : "down"} loading={loading} />
      <MetricCard title="Links created" value={formatNumber(summary?.totalUrls)} icon={<Link2 size={17} />} detail="Across your workspace" loading={loading} />
      <MetricCard title="Active links" value={formatNumber(summary?.activeUrls)} icon={<Zap size={17} />} detail="Ready to share" loading={loading} />
      <MetricCard title="Clicks this month" value={formatNumber(summary?.monthClicks)} change={formatPercent(summary?.monthChangePercent)} icon={<TrendingUp size={17} />} trend={summary?.monthChangePercent >= 0 ? "up" : "down"} loading={loading} />
    </div>
    <div className="dashboard-grid">
      <section className="panel analytics-panel"><div className="panel-header"><div><h2>Click activity</h2><p>A look at your link performance</p></div><span className="period-chip"><span className="live-dot" /> Last 7 days <ChevronDown size={14} /></span></div>
        <div className="chart-summary"><strong>{formatNumber(summary?.totalClicks)}</strong><span>total clicks</span><small>{formatPercent(summary?.weekChangePercent) || "No prior period"} <span>vs. last week</span></small></div>
        <TrendChart data={summary?.dailyClicks || []} />
      </section>
      <QuickCreate onCreated={() => setReload(reload + 1)} />
    </div>
    <section className="panel recent-panel"><div className="panel-header"><div><h2>Recent links</h2><p>Your latest link activity</p></div><Link to="/app/links" className="text-link">View all links <ArrowRight size={14} /></Link></div><LinksTable links={links} compact />{!loading && !error && links.length === 0 && <EmptyState title="No links yet" text="Create your first short link to see it here." />}</section>
  </>;
}

function MetricCard({ title, value, change, icon, trend, detail, loading }) {
  return <article className="metric-card"><div className="metric-top"><span>{title}</span><span className="metric-icon">{icon}</span></div><div className={`metric-value ${loading ? "skeleton" : ""}`}>{value}</div><div className="metric-foot">{change ? <><span className={`metric-change ${trend}`}><ArrowUpRight size={13} /> {change}</span><span>vs. last month</span></> : <span>{detail}</span>}</div><span className="metric-glow" /></article>;
}

function QuickCreate({ onCreated, id }) {
  const [url, setUrl] = useState(() => sessionStorage.getItem("smarturl-pending-url") || "");
  const [alias, setAlias] = useState("");
  const [expiresAt, setExpiresAt] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const submit = async (event) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true); setError(""); setResult(null);
    try {
      const { data } = await api.post("/urls", { originalUrl: url, customAlias: alias || undefined, expiresAt: expiresAt ? new Date(expiresAt).toISOString() : undefined });
      if (!data?.shortUrl) {
        setError("The server returned an incomplete short-link response.");
        return;
      }
      sessionStorage.removeItem("smarturl-pending-url"); setResult(data); setUrl(""); setAlias(""); setExpiresAt(""); onCreated();
    }
    catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  return <section id={id} className="panel quick-create"><div className="panel-header"><div><h2>Shorten a link</h2><p>Make it short. Make it yours.</p></div><span className="quick-create-spark"><Sparkles size={17} /></span></div><form onSubmit={submit} className="quick-form"><label className="input-group"><span>Destination URL</span><input id={id ? "links-create-url" : undefined} type="url" required placeholder="https://example.com/your-long-url" value={url} onChange={(event) => setUrl(event.target.value)} /></label><label className="input-group"><span>Custom alias <small>Optional</small></span><div className="alias-input"><span>go/</span><input value={alias} onChange={(event) => setAlias(event.target.value)} placeholder="your-alias" maxLength={40} pattern="[A-Za-z0-9_-]+" /></div></label><label className="input-group"><span>Expiration <small>Optional</small></span><input type="datetime-local" min={minimumDateTime()} value={expiresAt} onChange={(event) => setExpiresAt(event.target.value)} /></label><button className="button button-primary quick-submit" disabled={busy}>{busy ? <LoaderCircle className="spin" size={16} /> : <><Plus size={16} /> Create short link</>}</button></form>{error && <p className="form-error">{error}</p>}{result && <div className="quick-result"><span><Check size={15} /></span><a href={result.shortUrl} target="_blank" rel="noreferrer">{result.shortUrl}</a><CopyButton text={result.shortUrl} small /></div>}</section>;
}

function LinksPage() {
  const [links, setLinks] = useState([]);
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState("all");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);
  const [actionBusy, setActionBusy] = useState(false);
  const [error, setError] = useState("");
  const [refresh, setRefresh] = useState(0);
  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");
    api.get("/urls", { params: { page, size: 8, search: query.trim() || undefined, status: filter } }).then(({ data }) => {
      if (active) { setLinks(getPageContent(data)); setTotalPages(getTotalPages(data)); }
    }).catch((requestError) => { if (active) setError(getErrorMessage(requestError)); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [page, query, filter, refresh]);
  const remove = async (id) => {
    if (actionBusy || !window.confirm("Delete this link? This action cannot be undone.")) return;
    setActionBusy(true); setError("");
    try { await api.delete(`/urls/${id}`); setRefresh((value) => value + 1); }
    catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setActionBusy(false); }
  };
  const toggleActive = async (item) => {
    if (actionBusy) return;
    setActionBusy(true); setError("");
    try { await api.patch(`/urls/${item.id}/active`, { active: !item.active }); setRefresh((value) => value + 1); }
    catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setActionBusy(false); }
  };
  return <><PageTitle title="My links" description="Manage, organize, and track all your shortened links." actions={<a href="#create-link" className="button button-primary" onClick={(event) => { event.preventDefault(); document.querySelector("#links-create-url")?.focus(); }}><Plus size={17} /> Create link</a>} />
    <QuickCreate onCreated={() => setRefresh((value) => value + 1)} compact id="create-link" />
    {error && <Notice message={error} onRetry={() => setRefresh(refresh + 1)} />}
    <section className="panel links-panel" aria-busy={loading}><div className="links-toolbar"><div className="search-box"><Search size={16} /><input placeholder="Search links..." value={query} onChange={(event) => { setQuery(event.target.value); setPage(0); }} /></div><div className="filter-tabs">{["all", "active", "expired", "disabled"].map((item) => <button key={item} className={filter === item ? "selected" : ""} onClick={() => { setFilter(item); setPage(0); }}>{item[0].toUpperCase() + item.slice(1)}</button>)}</div></div>
      {loading && <p className="loading-message" role="status">Loading links…</p>}
      <LinksTable links={links} onDelete={remove} onToggle={toggleActive} actionsDisabled={actionBusy} />
      {!loading && !error && links.length === 0 && <EmptyState title={query ? "No links match your search" : "No links here yet"} text={query ? "Try another search or filter." : "Create your first short link to see it here."} />}
      <div className="pagination"><span>Page {page + 1} of {totalPages}</span><div><button className="icon-btn" disabled={page === 0} onClick={() => setPage(Math.max(0, page - 1))} aria-label="Previous page"><ChevronLeft size={17} /></button><button className="icon-btn" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)} aria-label="Next page"><ChevronRight size={17} /></button></div></div>
    </section>
  </>;
}

function LinksTable({ links = [], compact = false, onDelete, onToggle, actionsDisabled = false }) {
  return <div className={`table-wrap ${compact ? "table-compact" : ""}`}><table><thead><tr><th>LINK</th><th>CLICKS</th><th>CREATED</th><th>EXPIRES</th><th>STATUS</th><th><span className="sr-only">Actions</span></th></tr></thead><tbody>{links.map((item) => <tr key={item.id}><td><div className="link-cell"><span className="link-cell-icon"><Link2 size={15} /></span><div><Link className="short-link" to={`/app/links/${item.id}`}>{item.shortUrl || `/${item.shortCode}`}</Link><span className="original-url">{truncate(item.originalUrl, 53)}</span></div></div></td><td><span className="click-count">{formatNumber(item.clickCount)}</span></td><td><span className="table-date">{formatDate(item.createdAt)}</span></td><td><span className="table-date">{item.expiresAt ? formatDate(item.expiresAt) : "Never"}</span></td><td><StatusBadge item={item} /></td><td><div className="table-actions">{onToggle && <button className="icon-btn" onClick={() => onToggle(item)} disabled={actionsDisabled} title={item.active ? "Disable link" : "Enable link"} aria-label={item.active ? "Disable link" : "Enable link"}><Power size={15} /></button>}<CopyButton text={item.shortUrl} small /><Link to={`/app/links/${item.id}`} className="icon-btn table-detail" title="View link details"><ArrowUpRight size={15} /></Link>{onDelete && <button className="icon-btn delete-btn" onClick={() => onDelete(item.id)} disabled={actionsDisabled} title="Delete link" aria-label="Delete link"><Trash2 size={15} /></button>}</div></td></tr>)}</tbody></table></div>;
}

function AnalyticsPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let active = true;
    const load = () => {
      setLoading(true);
      setError("");
      api.get("/analytics/summary")
        .then(({ data: value }) => { if (active) setData(value || null); })
        .catch((requestError) => { if (active) setError(getErrorMessage(requestError)); })
        .finally(() => { if (active) setLoading(false); });
    };
    load();
    const timer = window.setInterval(load, 30000);
    return () => { active = false; window.clearInterval(timer); };
  }, [reload]);
  return <><PageTitle eyebrow="PERFORMANCE, AT A GLANCE" title="Analytics" description="Understand how your audience engages with your links." actions={<span className="period-chip"><span className="live-dot" /> Last 30 days <ChevronDown size={14} /></span>} />{error && <Notice message={error} onRetry={() => setReload((value) => value + 1)} />}
    <div className="metric-grid analytics-metrics"><MetricCard title="Total clicks" value={formatNumber(data?.totalClicks)} change={formatPercent(data?.weekChangePercent)} trend={data?.weekChangePercent >= 0 ? "up" : "down"} icon={<Activity size={17} />} loading={loading && !data} /><MetricCard title="This week" value={formatNumber(data?.weekClicks)} icon={<BarChart3 size={17} />} detail="Clicks in the last 7 days" loading={loading && !data} /><MetricCard title="This month" value={formatNumber(data?.monthClicks)} change={formatPercent(data?.monthChangePercent)} trend={data?.monthChangePercent >= 0 ? "up" : "down"} icon={<TrendingUp size={17} />} loading={loading && !data} /><MetricCard title="Top link clicks" value={formatNumber(data?.topLinkClicks)} icon={<Link2 size={17} />} detail="Most-clicked link" loading={loading && !data} /></div>
    <section className="panel analytics-panel analytics-full"><div className="panel-header"><div><h2>Click trends</h2><p>Daily clicks across all of your links</p></div><span className="chart-legend"><i /> Clicks</span></div><div className="large-chart"><TrendChart data={data?.dailyClicks || []} /></div></section>
    <section className="panel top-links-panel" aria-busy={loading}><div className="panel-header"><div><h2>Top performing links</h2><p>Your most clicked links</p></div><Link to="/app/links" className="text-link">All links <ArrowRight size={14} /></Link></div>{loading && <p className="loading-message" role="status">Loading top links…</p>}<LinksTable links={getPageContent(data?.topLinks)} compact />{!loading && !error && getPageContent(data?.topLinks).length === 0 && <EmptyState title="No top links yet" text="Create a link to start tracking its performance." />}</section>
    <p className="privacy-note"><ShieldCheck size={15} /> SmartURL only displays aggregate click totals. We do not collect raw IP addresses, device fingerprints, or geographic data.</p>
  </>;
}

function LinkDetails() {
  const { id } = useParams();
  const [item, setItem] = useState(null);
  const [alias, setAlias] = useState("");
  const [clickHistory, setClickHistory] = useState([]);
  const [historyFailed, setHistoryFailed] = useState(false);
  const [historyPage, setHistoryPage] = useState(0);
  const [historyPages, setHistoryPages] = useState(1);
  const [detailLoading, setDetailLoading] = useState(true);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [reload, setReload] = useState(0);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    let active = true;
    setDetailLoading(true);
    setError("");
    api.get(`/urls/${id}`)
      .then(({ data }) => {
        if (active) {
          if (!data?.shortCode || !data?.shortUrl) {
            setItem(null);
            setError("The server returned an incomplete link response.");
            return;
          }
          setItem(data);
          setAlias(data.shortCode || "");
        }
      })
      .catch((requestError) => { if (active) setError(getErrorMessage(requestError)); })
      .finally(() => { if (active) setDetailLoading(false); });
    return () => { active = false; };
  }, [id, reload]);
  useEffect(() => {
    let active = true;
    setHistoryLoading(true);
    setHistoryFailed(false);
    api.get(`/urls/${id}/clicks`, { params: { page: historyPage, size: 10 } })
      .then(({ data }) => {
        if (active) {
          setClickHistory(getPageContent(data));
          setHistoryPages(getTotalPages(data));
        }
      })
      .catch((requestError) => {
        if (active) {
          setClickHistory([]);
          setHistoryFailed(true);
          setError(getErrorMessage(requestError));
        }
      })
      .finally(() => { if (active) setHistoryLoading(false); });
    return () => { active = false; };
  }, [id, historyPage, reload]);
  const saveAlias = async (event) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true); setError(""); setMessage("");
    try {
      const { data } = await api.put(`/urls/${id}/alias`, { customAlias: alias.trim() });
      if (!data?.shortCode || !data?.shortUrl) {
        setError("The server returned an incomplete link response.");
        return;
      }
      setItem((existing) => ({ ...existing, ...data, dailyClicks: existing.dailyClicks }));
      setAlias(data.shortCode);
      setMessage("Custom alias updated.");
    } catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  const toggleActive = async () => {
    if (!item || busy) return;
    setBusy(true); setError(""); setMessage("");
    try {
      const { data } = await api.patch(`/urls/${id}/active`, { active: !item.active });
      if (!data?.shortCode) {
        setError("The server returned an incomplete link response.");
        return;
      }
      setItem((existing) => ({ ...existing, ...data, dailyClicks: existing.dailyClicks }));
      setMessage(data.active ? "Link enabled." : "Link disabled.");
    } catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  return <><PageTitle eyebrow="LINK PERFORMANCE" title="Link details" description="A closer look at this link." actions={<Link to="/app/links" className="button button-secondary"><ArrowLeft size={16} /> All links</Link>} />{error && <Notice message={error} onRetry={() => setReload((value) => value + 1)} />}
    {detailLoading && !item && <p className="loading-message" role="status">Loading link details…</p>}
    {message && <div className="success-notice"><Check size={16} />{message}</div>}
    {item && <><section className="panel detail-hero"><span className="detail-link-icon"><Link2 size={21} /></span><div className="detail-link-content"><span className="eyebrow">SHORT LINK</span><div className="detail-short">{item.shortUrl} <CopyButton text={item.shortUrl} small /></div><a className="detail-original" href={item.originalUrl} target="_blank" rel="noreferrer">{item.originalUrl} <ExternalLink size={13} /></a></div><StatusBadge item={item} /><button className="button button-secondary detail-toggle" type="button" onClick={toggleActive} disabled={busy}><Power size={14} /> {item.active ? "Disable" : "Enable"}</button></section>
      <div className="metric-grid detail-metrics"><MetricCard title="Total clicks" value={formatNumber(item.clickCount)} icon={<Activity size={17} />} detail="All-time clicks" /><MetricCard title="Created" value={formatDate(item.createdAt)} icon={<Link2 size={17} />} detail="Link creation date" /><MetricCard title="Expires" value={item.expiresAt ? formatDate(item.expiresAt) : "Never"} icon={<ShieldCheck size={17} />} detail={item.expiresAt ? "Scheduled expiry" : "No expiration set"} /></div>
      <div className="detail-grid"><section className="panel detail-edit-panel"><div className="panel-header"><div><h2>Custom alias</h2><p>Change the short part of your link.</p></div></div><form className="settings-form" onSubmit={saveAlias}><div className="alias-input detail-alias-input"><span>{item.shortUrl.slice(0, item.shortUrl.lastIndexOf("/") + 1)}</span><input value={alias} onChange={(event) => setAlias(event.target.value)} required minLength={4} maxLength={40} pattern="[A-Za-z0-9_-]+" /></div><button className="button button-primary" disabled={busy || alias.trim() === item.shortCode}>Save alias <Check size={14} /></button></form></section>
        <section className="panel analytics-panel analytics-full detail-chart"><div className="panel-header"><div><h2>Clicks over time</h2><p>Daily click activity for this link</p></div></div><div className="large-chart"><TrendChart data={item.dailyClicks || []} /></div></section></div>
      <ClickHistory items={clickHistory} page={historyPage} pages={historyPages} onPage={setHistoryPage} loading={historyLoading} failed={historyFailed} /></>}
  </>;
}

function ClickHistory({ items, page, pages, onPage, loading, failed }) {
  return <section className="panel click-history" aria-busy={loading}><div className="panel-header"><div><h2>Click history</h2><p>Recent visit timestamps only; no IP or device details are stored.</p></div></div>{loading ? <p className="loading-message" role="status">Loading click history…</p> : failed ? <p className="loading-message" role="alert">Click history could not be loaded.</p> : items.length ? <><div className="history-list">{items.map((click, index) => <div className="history-row" key={`${click.clickedAt}-${index}`}><span className="history-dot" /><span>Link visited</span><time dateTime={click.clickedAt}>{formatDateTime(click.clickedAt)}</time></div>)}</div><div className="pagination"><span>Page {page + 1} of {pages}</span><div><button className="icon-btn" disabled={page === 0} onClick={() => onPage(Math.max(0, page - 1))} aria-label="Previous click history page"><ChevronLeft size={17} /></button><button className="icon-btn" disabled={page + 1 >= pages} onClick={() => onPage(page + 1)} aria-label="Next click history page"><ChevronRight size={17} /></button></div></div></> : <EmptyState title="No clicks yet" text="Click timestamps will appear here as people visit this link." />}</section>;
}

function SettingsPage({ user, setUser, clearSession, dark, setDark }) {
  const [name, setName] = useState(user?.name || "");
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();
  const saveProfile = async (event) => {
    event.preventDefault(); if (busy) return; setBusy(true); setMessage(""); setError("");
    try {
      const { data } = await api.put("/users/me", { name });
      if (!data?.id || !data?.name || !data?.email) {
        setError("The server returned an incomplete profile response.");
        return;
      }
      setUser(data); persistUser(data); setMessage("Your profile has been updated.");
    }
    catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  const changePassword = async (event) => {
    event.preventDefault(); if (busy) return; setBusy(true); setMessage(""); setError("");
    try {
      await api.put("/users/me/password", { currentPassword, newPassword });
      clearSession();
      navigate("/login", { replace: true, state: { notice: "Password changed. Sign in again with your new password." } });
    }
    catch (requestError) { setError(getErrorMessage(requestError)); }
    finally { setBusy(false); }
  };
  return <><PageTitle eyebrow="MAKE IT YOURS" title="Settings" description="Manage your profile and account security." />{message && <div className="success-notice"><Check size={16} />{message}</div>}{error && <Notice message={error} />}
    <div className="settings-grid"><section className="panel settings-panel"><div className="panel-header"><div><h2>Profile information</h2><p>Update your account name.</p></div><span className="metric-icon"><Users size={17} /></span></div><form className="settings-form" onSubmit={saveProfile} aria-busy={busy}><label className="input-group"><span>Full name</span><input value={name} onChange={(event) => setName(event.target.value)} required minLength={2} maxLength={80} /></label><label className="input-group"><span>Email address</span><input value={user?.email || ""} disabled /></label><button className="button button-primary" disabled={busy}>{busy ? <><LoaderCircle className="spin" size={15} /> Saving…</> : <>Save changes <ArrowRight size={15} /></>}</button></form></section>
      <section className="panel settings-panel"><div className="panel-header"><div><h2>Change password</h2><p>Use a unique password with 8+ characters.</p></div><span className="metric-icon"><ShieldCheck size={17} /></span></div><form className="settings-form" onSubmit={changePassword} aria-busy={busy}><label className="input-group"><span>Current password</span><input type="password" value={currentPassword} onChange={(event) => setCurrentPassword(event.target.value)} required autoComplete="current-password" /></label><label className="input-group"><span>New password</span><input type="password" value={newPassword} onChange={(event) => setNewPassword(event.target.value)} required minLength={8} autoComplete="new-password" /></label><button className="button button-primary" disabled={busy}>{busy ? <><LoaderCircle className="spin" size={15} /> Updating…</> : <>Update password <ArrowRight size={15} /></>}</button></form></section>
      <section className="panel settings-panel theme-panel"><div className="panel-header"><div><h2>Appearance</h2><p>Choose the look that works for you.</p></div><span className="metric-icon"><Sun size={17} /></span></div><div className="theme-options"><ThemeChoice icon={<Moon size={18} />} label="Dark mode" selected={dark} onClick={() => setDark(true)} /><ThemeChoice icon={<Sun size={18} />} label="Light mode" selected={!dark} onClick={() => setDark(false)} /></div></section>
      <section className="panel settings-panel privacy-panel"><div className="panel-header"><div><h2>Privacy & data</h2><p>Click tracking is designed to be privacy-conscious.</p></div><span className="metric-icon"><ShieldCheck size={17} /></span></div><p>SmartURL stores click timestamps to provide aggregate link statistics. We do not store raw IP addresses, device fingerprints, geographic data, or referral details.</p></section>
    </div>
  </>;
}

function ThemeChoice({ icon, label, selected, onClick }) {
  return <button type="button" className={`theme-choice ${selected ? "chosen" : ""}`} onClick={onClick}>{icon}<span>{label}</span>{selected && <Check size={15} />}</button>;
}
function persistUser(data) {
  if (localStorage.getItem("smarturl-token")) localStorage.setItem("smarturl-user", JSON.stringify(data));
  else sessionStorage.setItem("smarturl-user", JSON.stringify(data));
}

function TrendChart({ data = [] }) {
  const chartData = data.length ? data.map((item) => ({ day: item.day || item.date, clicks: item.clicks })) : [];
  return <div className="trend-chart">{chartData.length ? <ResponsiveContainer width="100%" height="100%"><AreaChart data={chartData} margin={{ top: 8, right: 6, left: -18, bottom: 0 }}><defs><linearGradient id="chartFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#a768ff" stopOpacity={0.28} /><stop offset="100%" stopColor="#a768ff" stopOpacity={0} /></linearGradient></defs><CartesianGrid stroke="var(--chart-grid)" vertical={false} /><XAxis dataKey="day" tickLine={false} axisLine={false} tick={{ fill: "var(--text-subtle)", fontSize: 11 }} tickFormatter={(value) => value?.slice?.(-5) || value} /><YAxis allowDecimals={false} tickLine={false} axisLine={false} tick={{ fill: "var(--text-subtle)", fontSize: 11 }} /><Tooltip contentStyle={{ background: "var(--tooltip-bg)", border: "1px solid var(--border)", borderRadius: 10, color: "var(--text-main)" }} /><Area type="monotone" dataKey="clicks" stroke="#a66aff" strokeWidth={2.5} fill="url(#chartFill)" activeDot={{ r: 4, fill: "#d0a6ff", stroke: "#7f46dd" }} /></AreaChart></ResponsiveContainer> : <div className="chart-empty"><BarChart3 size={22} /><span>No click activity yet</span><small>Once people visit your short links, daily stats show up here.</small></div>}</div>;
}

function CopyButton({ text, small = false }) {
  const [copied, setCopied] = useState(false);
  const [copyError, setCopyError] = useState(false);
  const copy = async () => {
    if (!text) return;
    try {
      await navigator.clipboard.writeText(text);
      setCopyError(false);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1600);
    } catch {
      setCopied(false);
      setCopyError(true);
      window.setTimeout(() => setCopyError(false), 2200);
    }
  };
  const label = copyError ? "Clipboard unavailable" : copied ? "Copied" : "Copy link";
  return <button type="button" className={`copy-button ${small ? "copy-small" : ""}`} onClick={copy} aria-label={label} title={label}>{copied ? <Check size={15} /> : <Copy size={15} />}{!small && <span>{copyError ? "Unavailable" : copied ? "Copied" : "Copy"}</span>}</button>;
}

function StatusBadge({ item }) {
  const status = !item.active ? "disabled" : isExpired(item.expiresAt) ? "expired" : "active";
  return <span className={`status-badge ${status}`}><i />{status[0].toUpperCase() + status.slice(1)}</span>;
}
function Notice({ message, onRetry }) {
  return <div className="notice" role="alert"><span><CircleHelp size={17} />{message}</span>{onRetry && <button onClick={onRetry}>Retry</button>}</div>;
}
function EmptyState({ title, text }) {
  return <div className="empty-state"><span><Link2 size={20} /></span><strong>{title}</strong><p>{text}</p></div>;
}

function getPageContent(response) {
  if (Array.isArray(response)) return response;
  return Array.isArray(response?.content) ? response.content : [];
}
function getTotalPages(response) {
  return Number.isInteger(response?.totalPages) && response.totalPages > 0 ? response.totalPages : 1;
}

function formatNumber(number) {
  return number == null ? "—" : new Intl.NumberFormat("en").format(number);
}
function formatPercent(number) {
  if (number == null) return null;
  const rounded = Math.round(number * 10) / 10;
  return `${rounded >= 0 ? "+" : ""}${rounded}%`;
}
function formatDate(value) {
  if (!value) return "—";
  return new Intl.DateTimeFormat("en", { month: "short", day: "numeric", year: "numeric" }).format(new Date(value));
}
function formatDateTime(value) {
  return new Intl.DateTimeFormat("en", { month: "short", day: "numeric", year: "numeric", hour: "numeric", minute: "2-digit" }).format(new Date(value));
}
function minimumDateTime() {
  const localMinimum = new Date(Date.now() - new Date().getTimezoneOffset() * 60_000 + 60_000);
  return localMinimum.toISOString().slice(0, 16);
}
function truncate(value = "", length = 50) {
  return value.length > length ? `${value.slice(0, length)}…` : value;
}
function isExpired(value) {
  return Boolean(value && new Date(value).getTime() <= Date.now());
}

const sampleTrend = [
  { day: "Mon", clicks: 30 }, { day: "Tue", clicks: 48 }, { day: "Wed", clicks: 36 },
  { day: "Thu", clicks: 75 }, { day: "Fri", clicks: 57 }, { day: "Sat", clicks: 91 }, { day: "Sun", clicks: 70 },
];

export default App;
