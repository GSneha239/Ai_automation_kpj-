    package com.kpj.core;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;

import java.nio.file.*;
import java.util.*;

/**
 * DevHisBase - reusable core for DevHIS (KPJ nHIS) Playwright Java tests.
 *
 * Encapsulates the DevHIS-specific gotchas that the prompt package documents:
 *   - two-step login (credentials -> pick OPD counter -> Login again)
 *   - select2 dropdowns (offscreen <select> set via Angular ngModel + select2('val'))
 *   - ui-grid row selection via grid.api.selection.selectRow(dataRow)
 *   - confirm "Do You Want To Save" dialog before the save API fires
 *   - JAlert toast interception (toasts fade in ~1s)
 *   - signature drawing with real mouse events
 *   - per-step screenshots + standard-format HTML report
 *
 * A test extends this, calls start(), runs steps via step(...), then report(...).
 */
public abstract class DevHisBase {

    /** The actual test steps. Set metadata with meta(...) and add summary rows with addSummary(...).
     *  The framework calls start() before and always writes this test's report after (even on failure). */
    protected abstract void body();

    /** Runs this test: start browser (unless attached) -> body() -> ALWAYS write its own report. */
    public final void run() {
        // The watchdog starts FIRST, so a hang while the browser starts, in the popup watcher, or in the login (the first lines of a test) is cut off too.
        java.util.Timer watchdog = startWatchdog();
        try {
            start();
            installReloadPopupWatcher();
            try {
                body();
            } catch (Throwable e) {
                System.err.println("[" + testId + "] FAILED: " + e);
                if (watchdogFired) {
                    String m = String.valueOf(e.getMessage()).split("\\R")[0];
                    failStep(new RuntimeException("TIMED OUT - the test was still running after " + watchdogMinutes + " minutes, so its page was closed and the run moved on."
                            + " It was blocked at: " + watchdogStack + "  (the step in progress is the one after the last step above; " + m + ")"));
                } else failStep(e);
            } finally {
                writeReport();
            }
        } finally {
            watchdogDone = true;                 // a watchdog that is still escalating must not touch the NEXT test's browser
            if (watchdog != null) watchdog.cancel();
        }
    }

    // A hung browser call (a page.evaluate that never returns, a page that stops answering) used to stall a whole module run for hours with nothing
    // printed: one Executables run sat 2 h on a single test, a GitHub Actions job sat 12 h right after a test's browser started, and a CI job once sat 13 h.
    // After a time limit this closes the test's page so the stuck call throws; the test is reported as FAILED ("TIMED OUT ... blocked at <stack>") and the
    // run goes on with the next test. If the page will not close it closes the browser, and as a last resort ends this JVM's own Playwright / browser
    // processes (so every pending call fails). The stack of the blocked thread is printed and put in the report, which says WHERE it hung.
    // -Ddevhis.testTimeoutMin=N changes the limit (default 45, fractions allowed); 0 turns it off. Not used when the browser is shared via attach()
    // (RunAll), where closing the page would take the other tests with it.
    private volatile boolean watchdogFired = false;
    private volatile boolean watchdogDone = false;
    private volatile String watchdogStack = "";
    private String watchdogMinutes = "";

    private static String topFrames(Thread t) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (StackTraceElement f : t.getStackTrace()) {
            String c = f.getClassName();
            if (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("sun.") || c.startsWith("org.junit")) continue;
            // Playwright's own plumbing (the wait for the driver's answer) says nothing; its API call (PageImpl.evaluate, LocatorImpl.click ...) does
            if (c.startsWith("com.microsoft.playwright.impl.") && c.matches(".*\\.(Connection|ChannelOwner|PipeTransport|Waitable\\w*|WaitableResult|\\w*Transport|LoggingSupport)(\\$.*)?")) continue;
            if (sb.length() > 0) sb.append(" <- ");
            sb.append(c.replaceFirst("^com\\.kpj\\.", "").replaceFirst("^com\\.microsoft\\.playwright\\.impl\\.", "pw.")).append('.').append(f.getMethodName()).append(':').append(f.getLineNumber());
            if (++n >= 9) break;
        }
        return sb.length() == 0 ? "(no application frames)" : sb.toString();
    }

    private java.util.Timer startWatchdog() {
        if (attached) return null;
        double minutes;
        try { minutes = Double.parseDouble(cfg("devhis.testTimeoutMin", "45")); } catch (NumberFormatException e) { minutes = 45; }
        if (minutes <= 0) return null;
        watchdogMinutes = minutes == Math.rint(minutes) ? String.valueOf((long) minutes) : String.valueOf(minutes);
        final Thread testThread = Thread.currentThread();
        java.util.Timer t = new java.util.Timer("devhis-watchdog-" + testId, true);
        t.schedule(new java.util.TimerTask() {
            @Override public void run() {
                if (watchdogDone) return;
                watchdogFired = true;
                watchdogStack = topFrames(testThread);
                System.err.println("[" + testId + "] WATCHDOG: still running after " + watchdogMinutes + " minutes - blocked at " + watchdogStack + " - closing the page so the run can go on");
                final Page p = page;
                final Browser b = browser;
                // each close in its own thread: a wedged Playwright connection can block the close call itself
                Thread t1 = new Thread(() -> { try { if (p != null) p.close(); } catch (Throwable ignore) { } }, "devhis-watchdog-page");
                t1.setDaemon(true); t1.start();
                try { Thread.sleep(15_000); } catch (InterruptedException ignore) { return; }
                if (watchdogDone) return;
                Thread t2 = new Thread(() -> { try { if (b != null) b.close(); } catch (Throwable ignore) { } }, "devhis-watchdog-browser");
                t2.setDaemon(true); t2.start();
                try { Thread.sleep(15_000); } catch (InterruptedException ignore) { return; }
                if (watchdogDone) return;
                System.err.println("[" + testId + "] WATCHDOG: the page and browser did not close - ending this test's Playwright / browser processes");
                try { ProcessHandle.current().descendants().forEach(ph -> { try { ph.destroyForcibly(); } catch (Throwable ignore) { } }); } catch (Throwable ignore) { }
            }
        }, (long) (minutes * 60_000L));
        return t;
    }

    // nHIS can raise "Reload page - Are you sure you want to reload the page? You will be logged out of nHIS."
    // with No / Yes buttons. Answer **No** whenever it shows, at any step, so the session stays logged in and the
    // test carries on. (Yes logs the session out, which breaks every step after it.) Playwright 1.40 has no
    // addLocatorHandler, so the watcher lives in the page itself and survives page reloads via addInitScript.
    private static final String RELOAD_NO_WATCHER_JS =
            "(() => { if (window.__nhisReloadWatch) return; window.__nhisReloadWatch = true; let last = 0;"
            + " setInterval(() => { try {"
            + "   const card = document.querySelector('.nhis-rc-backdrop .nhis-rc-no');"
            + "   if (card) { if (window.__nhisReloadPopup) window.__nhisReloadPopup(); window.__reloadSeen = true; card.click(); return; }"
            + "   const t = [...document.querySelectorAll('div,p,span')].find(e => e.children.length === 0"
            + "     && /are you sure you want to reload the page\\?/i.test(e.textContent || '') && e.offsetParent !== null);"
            + "   if (!t || Date.now() - last < 1500) return;"
            + "   let box = t; for (let i = 0; i < 8 && box.parentElement; i++) { box = box.parentElement;"
            + "     if ([...box.querySelectorAll('button')].some(b => /^\\s*no\\s*$/i.test(b.textContent || ''))) break; }"
            + "   const no = [...box.querySelectorAll('button')].find(b => /^\\s*no\\s*$/i.test(b.textContent || ''));"
            + "   if (!no) return;"
            + "   last = Date.now();"
            + "   if (window.__nhisReloadPopup) window.__nhisReloadPopup();"
            + "   no.click();"
            + " } catch (e) {} }, 300); })();";

    private Page reloadWatcherPage = null;

    private void installReloadPopupWatcher() {
        try {
            if (page == null || reloadWatcherPage == page) return;
            page.exposeFunction("__nhisReloadPopup", args -> {
                System.out.println("[" + testId + "] 'Reload page' popup showed - clicked No");
                return null;
            });
            page.addInitScript(RELOAD_NO_WATCHER_JS);   // every later navigation / reload
            page.evaluate(RELOAD_NO_WATCHER_JS);        // the page that is open right now
            reloadWatcherPage = page;
        } catch (Exception e) {
            System.out.println("[" + testId + "] could not install the 'Reload page' popup watcher - " + e.getMessage());
        }
    }

    // ---- environment config (URL + credentials) --------------------------
    // Resolved at startup so ONE jar can run against any environment. Priority (first non-blank wins):
    //   1) JVM system property   -Ddevhis.url=... -Ddevhis.user=... -Ddevhis.pass=...
    //   2) environment variable  DEVHIS_URL / DEVHIS_USER / DEVHIS_PASS
    //   3) config.properties     (path in -Ddevhis.config=..., else ./config.properties, else next to the jar)
    //   4) the built-in default  (devhis.sancyberhad.com / Sarannya, password User@123 - farisha is rejected on
    //      devhis since 2026-09-03)
    private static final java.util.Properties FILE_PROPS = loadProps();

    public static final String BASE = cfg("devhis.url", "https://devhis.sancyberhad.com").replaceAll("/+$", "");
    public static final String DASHBOARD = BASE + "/#/PatientDashboard";
    public static final String USER = cfg("devhis.user", "Sarannya");
    public static final String PASS = cfg("devhis.pass", "User@123");
    // Cash/OPD counter picked in the two-step login fallback. Empty (default) = never pick one, as before; set -Ddevhis.counter=OPD-B-01 for accounts that need it
    // (the Pharmacy Dashboard test logs in through login() here and stopped at the login page without it).
    public static final String COUNTER = cfg("devhis.counter", "");
    // Some environments (e.g. KS QA) serve a "Local Login" form with a mandatory Organization/Department
    // select that must be chosen BEFORE the Login button will authenticate — confirmed live: without it,
    // login() reports success (never stuck on the login form) but the app session is broken, so every
    // subsequent screen fails to load. Blank/unset = skip (no-op on environments without this field).
    public static final String ORG = cfg("devhis.org", "");

    private static java.util.Properties loadProps() {
        java.util.Properties p = new java.util.Properties();
        for (String path : new String[]{ System.getProperty("devhis.config", ""), "config.properties", jarDir() + "/config.properties" }) {
            if (path == null || path.isBlank()) continue;
            java.io.File f = new java.io.File(path);
            if (f.isFile()) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { p.load(in);
                    System.out.println("DevHisBase: loaded config from " + f.getAbsolutePath()); break; }
                catch (Exception ignore) { }
            }
        }
        return p;
    }

    private static String jarDir() {
        try { return new java.io.File(DevHisBase.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent(); }
        catch (Exception e) { return "."; }
    }

    private static String cfg(String key, String def) {
        String v = System.getProperty(key);                                  // 1) -Dkey=...
        if (v != null && !v.isBlank()) return v.trim();
        v = System.getenv(key.replace('.', '_').toUpperCase());              // 2) KEY_LIKE_THIS
        if (v != null && !v.isBlank()) return v.trim();
        v = FILE_PROPS.getProperty(key);                                     // 3) config.properties
        if (v != null && !v.isBlank()) return v.trim();
        return def;                                                          // 4) built-in default
    }

    // ---- attachment image (Photo / Thumb / IC Card / passport copy) -------
    // Every registration-style flow attaches an image. The path used to be hardcoded to one developer's
    // machine, so the attach step FAILED with "Cannot get absolute file path" on every other machine.
    // Resolved the same way as the URL/credentials: -Ddevhis.attach.file for one exact file, else the
    // NEWEST image in -Ddevhis.attach.dir (default: this machine's Screenshots folder).
    public static final Path ATTACH_DIR =
            Paths.get(cfg("devhis.attach.dir", System.getProperty("user.home") + "\\Pictures\\Screenshots"));
    /** Newest image in ATTACH_DIR (or -Ddevhis.attach.file). */
    public static final Path ATTACH = attachImage(0);
    /** Second-newest image — for the few screens that upload TWO different images (e.g. Image Management). */
    public static final Path ATTACH2 = attachImage(1);

    private static Path attachImage(int index) {
        String file = cfg("devhis.attach.file", "");
        if (index == 0 && !file.isBlank()) return Paths.get(file);
        try (java.util.stream.Stream<Path> files = Files.list(ATTACH_DIR)) {
            java.util.List<Path> images = files.filter(Files::isRegularFile)
                    .filter(f -> f.getFileName().toString().toLowerCase().matches(".*\\.(png|jpg|jpeg|bmp|gif)$"))
                    .sorted(java.util.Comparator.comparingLong((Path f) -> f.toFile().lastModified()).reversed())
                    .collect(java.util.stream.Collectors.toList());
            if (!images.isEmpty()) {
                Path pick = images.get(Math.min(index, images.size() - 1));   // one image => both slots use it
                System.out.println("DevHisBase: attachment image [" + index + "] = " + pick);
                return pick;
            }
        } catch (Exception e) {
            System.out.println("DevHisBase: cannot read " + ATTACH_DIR + " (" + e + ")");
        }
        // Still no image (the Screenshots-folder default is empty, or missing, on this machine): fall back
        // to a real image bundled with the repo itself, so upload steps do not depend on any particular
        // machine's Pictures\Screenshots folder happening to have a file in it.
        Path bundled = extractBundledPlaceholder();
        if (bundled != null) {
            System.out.println("DevHisBase: no image in " + ATTACH_DIR + " - using the bundled placeholder " + bundled);
            return bundled;
        }
        System.out.println("DevHisBase: no image in " + ATTACH_DIR + " and the bundled placeholder could not be extracted - attachment steps will FAIL");
        return ATTACH_DIR.resolve("missing-attachment.png");
    }

    /** Copies {@code attachments/placeholder.png} (src/test/resources) out to a real temp file — Playwright's
     *  file-upload input needs an actual filesystem path, not a classpath resource stream. */
    private static Path extractBundledPlaceholder() {
        try (java.io.InputStream in = DevHisBase.class.getClassLoader().getResourceAsStream("attachments/placeholder.png")) {
            if (in == null) return null;
            Path tmp = Files.createTempFile("mcp-kpj-placeholder-", ".png");
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            tmp.toFile().deleteOnExit();
            return tmp;
        } catch (Exception e) {
            System.out.println("DevHisBase: could not extract the bundled placeholder image - " + e.getMessage());
            return null;
        }
    }

    public final String testId;
    public final Path reportDir;
    protected Playwright pw;
    protected Browser browser;
    protected BrowserContext ctx;
    protected Page page;

    private int shotCount = 0;
    private boolean attached = false; // true when running inside a shared browser (RunAll)
    private boolean reported = false;
    private String rTitle = "", rModule = "", rNote = "";
    private final List<String[]> steps = new ArrayList<>();       // {n, name, desc, expected, actual, status, screenshot}
    private final List<String[]> summaryRows = new ArrayList<>(); // {key, value}

    public DevHisBase(String testId) {
        this.testId = testId;
        // The report is a single self-contained HTML file written straight into test-output/reports/ (named
        // after the page, e.g. Registration.html) — no per-run subfolder. Screenshots are embedded as base64,
        // so nothing else is written. A re-run overwrites the page's HTML.
        // Output folder is configurable (-Ddevhis.outdir / DEVHIS_OUTDIR / config.properties) so different
        // environments can write to different folders and never clobber each other. Defaults to "test-output".
        this.reportDir = Paths.get(cfg("devhis.outdir", "test-output"), "reports");
        try { Files.createDirectories(reportDir); } catch (Exception e) { throw new RuntimeException(e); }
    }

    // ---- lifecycle --------------------------------------------------------
    /** Attach to a shared browser so start()/stop() reuse it instead of launching/closing.
     *  Used by RunAll to run every test in ONE browser window. */
    public void attach(Playwright pw, Browser browser, BrowserContext ctx, Page page) {
        this.pw = pw; this.browser = browser; this.ctx = ctx; this.page = page; this.attached = true;
        installReloadPopupWatcher();
    }

    public void start() {
        Reasons.clear(); // a prior test in the same JVM must not leak its pending reasons into this one
        executedAt = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        if (attached) return; // shared browser already provided
        pw = Playwright.create();
        browser = pw.chromium().launch(launchOptions());
        ctx = browser.newContext(contextOptions());
        page = ctx.newPage();
        ensureLargeWindow(page);
    }

    /** The size screenshots fall back to when the window cannot be maximized (headless / locked desktop). */
    public static final int SHOT_W = 1920, SHOT_H = 1075;

    /**
     * Maximize the window so every screenshot in a report shares one scale.
     *
     * <p>{@code --start-maximized} + {@code setViewportSize(null)} gives the real maximized window when there is a
     * desktop to maximize into. When there is not — headless, or a locked/disconnected session — Chromium falls
     * back to 800x600, and a report then mixes 800x600 with 1920x1075 images, the small ones reading as zoomed in.
     * So: ask the window to maximize, and pin {@link #SHOT_W}x{@link #SHOT_H} only if it stayed small.</p>
     */
    public static void ensureLargeWindow(Page p) {
        int width = 0;
        try {
            p.evaluate("() => { try { window.moveTo(0,0); window.resizeTo(screen.availWidth, screen.availHeight); } catch(e){} }");
            p.waitForTimeout(300);
            Object w = p.evaluate("() => window.innerWidth");
            width = w instanceof Number ? ((Number) w).intValue() : 0;
        } catch (Exception e) {
            // A PDF viewer / error page can refuse the script — that is not a reason to leave the shot small.
            System.out.println("ensureLargeWindow: could not measure the window (" + e.getMessage() + ")");
        }
        // Pin unless a large window is CONFIRMED. Skipping the pin whenever the probe failed is what left the
        // report-tab captures at 704x195 next to the 1920x1075 ones.
        if (width >= 1200) {
            System.out.println("ensureLargeWindow: maximized window " + width + "px wide");
            return;
        }
        try {
            p.setViewportSize(SHOT_W, SHOT_H);
            System.out.println("ensureLargeWindow: window was " + width + "px — pinned " + SHOT_W + "x" + SHOT_H
                    + " so the report's screenshots stay one size");
        } catch (Exception e) {
            System.out.println("ensureLargeWindow: could not pin the size - " + e.getMessage());
        }
    }

    /** Launch options honouring runtime flags: -Dheadless=true|false, -Dslowmo=<ms>. */
    public static BrowserType.LaunchOptions launchOptions() {
        boolean headless = Boolean.parseBoolean(System.getProperty("headless", "false"));
        double slowmo = Double.parseDouble(System.getProperty("slowmo", "120"));
        String exePath = System.getProperty("playwright.chromiumExecutable", "");
        BrowserType.LaunchOptions opts = new BrowserType.LaunchOptions()
                .setHeadless(headless)
                .setSlowMo(slowmo)
                .setArgs(java.util.Arrays.asList(
                        "--no-sandbox",
                        "--disable-dev-shm-usage",
                        "--disable-gpu",
                        "--start-maximized",
                        "--kiosk-printing",
                        // Report tabs (Appointment Slip, MRD report, ...) are opened via window.open() from the
                        // AJAX-success callback AFTER Save, not synchronously inside the click handler — Chromium's
                        // popup blocker treats that async gap as outside the user gesture and silently blocks it.
                        // Confirmed live (devhis, 29/09/2026): Reschedule's Save succeeded ("Appointment Saved
                        // Successfully.") but the toast that actually fired was "The appointment slip was blocked
                        // by the browser. Please allow pop-ups for this site to print it.!" — no popup was ever
                        // blocked by a human to allow, so no report tab opened and the step read as "Save accepted
                        // but no Appointment Slip was generated". Disabling the blocker for this controlled test
                        // browser removes that failure mode wherever a report opens as a new tab/window.
                        "--disable-popup-blocking"));
        if (!exePath.isEmpty()) opts.setExecutablePath(Paths.get(exePath));
        return opts;
    }

    public static Browser.NewContextOptions contextOptions() {
        // MAXIMIZED window (user-mandated 2026-08-12): --start-maximized + setViewportSize(null), so the page
        // fills the real OS window (~1920x1075) and the report's screenshots match the App-Config ones instead of
        // being small shots blown up to the report width.
        //
        // The old fixed 800x600 was there because headless Chromium has no window to maximize and falls back to
        // Playwright's 800x600, which made headed and headless disagree. That is handled by ensureLargeWindow()
        // at start() rather than by shrinking everything: it maximizes, and only pins a size if the window is
        // still small (headless, or a locked/disconnected desktop).
        return new Browser.NewContextOptions().setViewportSize(null);
    }

    /** Closes the browser only when this test owns it (standalone run). No-op in shared mode. */
    public void stop() {
        if (attached) return; // RunAll owns and closes the shared browser
        if (browser != null) browser.close();
        if (pw != null) pw.close();
    }

    public Page page() { return page; }
    public BrowserContext context() { return ctx; }

    // ---- login ------------------------------------------------------------
    /**
     * Login: <b>enter the user name → enter the password → click the Login button</b>. No-op if already
     * authenticated. Kept in step with {@code com.kpj.pages.LoginPage} (this class lives in src/main and cannot
     * reference the src/test page object, so the logic is mirrored rather than delegated).
     */
    public void login() {
        page.navigate(DASHBOARD);
        page.waitForTimeout(1000);

        // Already authenticated? Decide on the login FORM, not on the URL — the app serves the login screen at
        // /Account (and /Account#/PatientDashboard when a hash route was requested), so the old
        // `url().contains("/Account/Login")` test matched NOTHING and silently skipped the login entirely.
        if (!waitForLoginForm(8000)) return;

        // Organization/Department (KS-style "Local Login" form): select BEFORE anything else — it gates the
        // Login button's actual authentication, not just a post-failure fallback like the Cash Counter below.
        if (ORG != null && !ORG.trim().isEmpty()) {
            Object picked = page.evaluate("(org) => { const norm=s=>(s||'').toLowerCase();"
                    + " const sel=[...document.querySelectorAll('select')].find(s=>s.offsetParent!==null && [...s.options].some(o=>/organi[sz]ation|department/i.test(o.textContent||'')));"
                    + " if(!sel) return false; const o=[...sel.options].find(x=>norm(x.textContent).includes(norm(org))); if(!o) return false;"
                    + " sel.value=o.value; sel.dispatchEvent(new Event('change',{bubbles:true})); return o.textContent.trim(); }", ORG);
            if (Boolean.FALSE.equals(picked)) System.out.println("login: Organization/Department select or option matching '" + ORG + "' not found");
            else System.out.println("login: Organization/Department = " + picked);
            page.waitForTimeout(800);
        }

        // Step 1 + 2 — enter the user name and the password
        page.locator("input[placeholder='Login Name']").fill(USER);
        page.locator("input[type='password']").fill(PASS);

        // Both fields carry ng-blur="getLocations()" — an ASYNC fetch that populates the REQUIRED hidden
        // Location/CashCounter where those exist. Blur, then wait for it before submitting (no-op when absent).
        try { page.locator("input[type='password']").blur(); } catch (Exception ignore) { }
        try {
            page.waitForFunction(
                    "() => { const l=document.querySelector('#LocationID, select[ng-model=\"LocationID\"]'); if(!l) return true;"
                    + " const o=l.options[l.selectedIndex]; return !!(l.value && (''+l.value).trim() && o && o.text && !/^-*\\s*select|^\\s*$/i.test(o.text.trim())); }",
                    null, new Page.WaitForFunctionOptions().setTimeout(10000));
        } catch (Exception ignore) { System.out.println("login: Location (getLocations) did not populate in time — proceeding"); }
        page.waitForTimeout(600);

        // Step 3 — click the Login button
        clickLoginButton();
        page.waitForTimeout(2000);

        // Two-step fallback — only when the login form is STILL showing after the first click.
        if (isLoginFormVisible()) {
            if (COUNTER != null && !COUNTER.trim().isEmpty()) {
                page.evaluate("(c)=>{const s=[...document.querySelectorAll('select')].find(x=>[...x.options].some(o=>o.text.includes(c)));" +
                        "if(s){const o=[...s.options].find(x=>x.text.includes(c));s.value=o.value;s.dispatchEvent(new Event('change',{bubbles:true}));}}", COUNTER);
                page.waitForTimeout(800);
            }
            clickLoginButton();
        }
        try { page.waitForURL("**/PatientDashboard", new Page.WaitForURLOptions().setTimeout(15000)); } catch (Exception ignore) { }
        page.waitForTimeout(600);

        if (isLoginFormVisible()) {
            throw new IllegalStateException("Login failed: still on the login page. URL=" + page.url()
                    + " — check credentials (devhis.user / devhis.pass).");
        }
    }

    /** True while the login form is on screen (i.e. not yet authenticated). */
    private boolean isLoginFormVisible() {
        try { return page.locator("input[placeholder='Login Name']").isVisible(); }
        catch (Exception e) { return false; }
    }

    /** Click the Login button — the screen renders it as {@code <button type="button">LOGIN</button>}. */
    private void clickLoginButton() {
        try {
            page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login"))
                    .click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) {
            try { page.locator("button[type='submit'], button:has-text('Login')").first()
                    .click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception ignore) { System.out.println("login: Login button not clickable"); }
        }
    }

    /** Wait for the login form; {@code true} = login needed, {@code false} = already authenticated. */
    private boolean waitForLoginForm(int timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            if (isLoginFormVisible()) return true;
            if (!page.url().toLowerCase().contains("/account")) return false; // authenticated shell
            page.waitForTimeout(300);
        }
        return isLoginFormVisible();
    }

    /** Manual login: pauses until the tester logs in and presses ENTER in the console. */
    public void loginManual(String url) {
        page.navigate(url);
        System.out.println("\n>>> Log in manually in the browser, then press ENTER here to continue...");
        new Scanner(System.in).nextLine();
        page.waitForLoadState();
    }

    // ---- navigation -------------------------------------------------------
    public void openViaHash(String hashRoute) { page.navigate(BASE + "/#/" + hashRoute); page.waitForTimeout(1000); }

    public void clickOpMenu() { page.evaluate("()=>{const a=[...document.querySelectorAll('a')].find(x=>x.textContent.trim()==='OP');if(a)a.click();}"); page.waitForTimeout(300); }

    /** Click an OP submenu link by its hash href (e.g. '#/VisitScreen', '#/queueManagement'). */
    public void clickMenuHref(String href) {
        clickOpMenu();
        page.evaluate("(h)=>{const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h);if(a)a.click();}", href);
        page.waitForTimeout(1200);
    }

    // ---- DevHIS widget helpers -------------------------------------------
    /** Set a select2/native <select> (bound to Angular ngModel) by visible option text. */
    public void setSelect2(String ngModel, String optionText) {
        page.evaluate("([ng,txt])=>{const $=window.jQuery;const e=[...document.querySelectorAll('select')].find(x=>x.getAttribute('ng-model')===ng);" +
                "if(!e)return;const o=[...e.querySelectorAll('option')].find(x=>x.textContent.trim()===txt);if(!o)return;e.value=o.value;" +
                "const c=angular.element(e).controller('ngModel');if(c){c.$setViewValue(o.value);c.$render();}" +
                "if($){try{$(e).trigger('change');$(e).select2('val',o.value);}catch(err){}}e.dispatchEvent(new Event('change',{bubbles:true}));}",
                Arrays.asList(ngModel, optionText));
    }

    /** Fill a text input/textarea bound to Angular ngModel (first visible match). */
    public void fillNg(String ngModel, String value) {
        page.evaluate("([ng,v])=>{const e=[...document.querySelectorAll('input,textarea')].find(x=>x.getAttribute('ng-model')===ng&&(x.offsetParent!==null||!x.getAttribute('maxlength')));" +
                "if(!e)return;const c=angular.element(e).controller('ngModel');e.value=v;if(c){c.$setViewValue(v);c.$render();}" +
                "e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));}",
                Arrays.asList(ngModel, value));
    }

    /** Set an Angular scope model directly (for hidden fields like Visit.TokenNo). */
    public void setScopeModel(String anchorSelector, String path, Object value) {
        page.evaluate("([sel,p,v])=>{const el=document.querySelector(sel);const s=angular.element(el).scope();" +
                "s.$apply(()=>{const parts=p.split('.');let o=s;for(let i=0;i<parts.length-1;i++){o=o[parts[i]]=o[parts[i]]||{};}o[parts[parts.length-1]]=v;});}",
                Arrays.asList(anchorSelector, path, value));
    }

    /** Select a ui-grid row whose PatientName matches (regex); returns the matched name. */
    public String selectQueueRow(String nameRegex) {
        Object r = page.evaluate("(re)=>{let gs=null;document.querySelectorAll('*').forEach(el=>{if(gs)return;try{const s=angular.element(el).scope();" +
                "if(s&&s.grid&&s.grid.api&&s.grid.options&&s.grid.options.data)gs=s;}catch(e){}});if(!gs)return null;" +
                "const d=gs.grid.options.data||[];const rx=new RegExp(re,'i');const p=d.find(x=>rx.test(x.PatientName||x.patientname||''))||d[0];" +
                "gs.grid.api.selection.clearSelectedRows();gs.grid.api.selection.selectRow(p);return (p.PatientName||p.patientname||'').trim();}", nameRegex);
        return r == null ? null : r.toString();
    }

    /** Search the queue with a widened From date (loads records so rows exist). */
    public void searchQueue(String fromDate) {
        page.evaluate("(fd)=>{const f=[...document.querySelectorAll('input')].find(x=>x.getAttribute('ng-model')==='queue.fromdate');" +
                "if(f){const c=angular.element(f).controller('ngModel');f.value=fd;if(c){c.$setViewValue(fd);c.$render();}f.dispatchEvent(new Event('change',{bubbles:true}));}" +
                "const b=[...document.querySelectorAll('button')].find(x=>/^Search$/i.test(x.innerText.trim()));if(b)b.click();}", fromDate);
        page.waitForTimeout(2200);
    }

    /** Click a visible button by exact (trimmed) text. */
    public void clickButton(String text) {
        page.evaluate("(t)=>{const b=[...document.querySelectorAll('button')].find(x=>x.innerText.trim().toLowerCase()===t.toLowerCase()&&x.offsetParent!==null);if(b)b.click();}", text);
    }

    /** Confirm the 'Do You Want To Save' dialog by clicking its red SAVE (btn-danger). */
    public void confirmSaveDialog() {
        page.evaluate("()=>{const b=[...document.querySelectorAll('button')].find(x=>/^SAVE$/i.test(x.innerText.trim())&&/danger/.test(x.className)&&x.offsetParent!==null);if(b)b.click();}");
    }

    /** Install a JAlert interceptor that records toast/alert text into window.__alerts. */
    public void interceptAlerts() {
        page.evaluate("()=>{window.__alerts=[];const o=window.JAlert;window.JAlert=function(m,t){window.__alerts.push(m);if(o)try{return o.apply(this,arguments);}catch(e){}};}");
    }

    /** Return the captured JAlert/toast messages. */
    @SuppressWarnings("unchecked")
    public List<String> capturedAlerts() {
        Object r = page.evaluate("()=>window.__alerts||[]");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Draw a signature on the given canvas with real mouse events (on the given page/tab). */
    public boolean drawSignature(Page p, String canvasSelector) {
        Object rc = p.evaluate("(sel)=>{const c=sel?document.querySelector(sel):[...document.querySelectorAll('canvas')].filter(x=>x.offsetParent!==null).find(x=>!x.id);" +
                "if(!c)return null;c.scrollIntoView({block:'center'});const r=c.getBoundingClientRect();return {x:r.left,y:r.top,w:r.width,h:r.height};}", canvasSelector);
        // Not every form HAS a signature canvas. This used to dereference the null straight away and take the
        // whole section down with "Cannot invoke Map.get because m is null" — which read as a harness crash and
        // said nothing about the form. Report it and let the caller decide.
        if (!(rc instanceof Map)) {
            System.out.println("drawSignature: no signature canvas on this page — skipped");
            return false;
        }
        @SuppressWarnings("unchecked")
        Map<String,Object> m = (Map<String,Object>) rc;
        double x=((Number)m.get("x")).doubleValue(), y=((Number)m.get("y")).doubleValue();
        double w=((Number)m.get("w")).doubleValue(), h=((Number)m.get("h")).doubleValue();
        double cx=x+w/2, cy=y+h/2;
        p.mouse().move(cx-70, cy); p.mouse().down();
        double[][] path={{-40,-20},{-10,20},{20,-18},{50,18},{70,-10},{90,10}};
        for (double[] d: path) p.mouse().move(cx+d[0], cy+d[1], new Mouse.MoveOptions().setSteps(6));
        p.mouse().up();
        return true;
    }

    // ---- steps & report ---------------------------------------------------

    /** JS that finds every visible {@code position: fixed} / {@code sticky} element. The app's own structural chrome
     *  (its AdminLTE top navbar / left sidebar / control-sidebar, identified by class name) is simply HIDDEN for the
     *  capture — repositioning that large, full-viewport-height chrome by its on-screen coordinate turned out not to
     *  survive however Playwright's full-page capture actually renders a page much taller than the real viewport
     *  (confirmed live 2026-12-17: it still showed up overlapping mid-page after being "unstuck" to absolute). A
     *  small fixed widget that ISN'T that chrome — a toast — is repositioned instead, so it still shows in the shot. */
    private static final String UNSTICK_JS =
            "() => { const out=[]; for (const e of document.querySelectorAll('*')) {"
          + "  const cs = getComputedStyle(e); if (cs.position !== 'fixed' && cs.position !== 'sticky') continue;"
          + "  if (!(e.offsetWidth || e.offsetHeight)) continue;"
          + "  const cls = (e.className || '').toString();"
          + "  if (/navbar|sidebar|searchFormheader/i.test(cls)) {"
          + "    out.push(['hide', e, e.style.visibility]); e.style.visibility = 'hidden'; continue;"
          + "  }"
          + "  const r = e.getBoundingClientRect();"
          + "  out.push(['move', e, e.style.position, e.style.top, e.style.left, e.style.right, e.style.bottom, e.style.margin]);"
          + "  e.style.position = 'absolute';"
          + "  e.style.top = (r.top + window.scrollY) + 'px'; e.style.left = (r.left + window.scrollX) + 'px';"
          + "  e.style.right = 'auto'; e.style.bottom = 'auto'; e.style.margin = '0';"
          + " } window.__unstuck = out; return out.length; }";

    /** Restores whatever {@link #UNSTICK_JS} changed. */
    private static final String RESTICK_JS =
            "() => { const out = window.__unstuck || []; for (const rec of out) {"
          + "  if (rec[0] === 'hide') { rec[1].style.visibility = rec[2]; continue; }"
          + "  const [, e, pos, top, left, right, bottom, margin] = rec;"
          + "  e.style.position = pos; e.style.top = top; e.style.left = left; e.style.right = right; e.style.bottom = bottom; e.style.margin = margin;"
          + " } window.__unstuck = null; }";

    /**
     * A full-page screenshot captures the WHOLE scrollable page at once, which leaves any {@code position: fixed}/
     * {@code sticky} element (the sidebar, the top header, a toast) rendered somewhere other than where it visually
     * sits when the page is actually scrolled, so it shows up overlapping the content partway down the shot instead
     * of pinned at the top. Confirmed live 2026-12-17 on Dialysis Record. Unstick before capturing, restick after,
     * even if the capture itself throws.
     */
    private byte[] fullPageScreenshotUnstuck(Page p, int timeoutMs) {
        boolean unstuck = false;
        try {
            try { p.evaluate(UNSTICK_JS); unstuck = true; } catch (Exception ignore) { }
            return p.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(timeoutMs));
        } finally {
            if (unstuck) { try { p.evaluate(RESTICK_JS); } catch (Exception ignore) { } }
        }
    }

    /** Record a step and take a screenshot of the given page (status: PASS/MANUAL/FAIL). */
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        shotCount++;
        // Capture the screenshot to MEMORY (base64) and embed it directly in the HTML — no step_N.png files are
        // ever written to the report folder. Bound it and never let it fail the test: some report tabs are PDFs
        // whose viewer can stall Playwright's screenshot; try the target page first, then the primary page.
        String b64 = "";
        try {
            // fullPage: a viewport-only shot was cutting off content below the fold (e.g. tabs further down the
            // form) - capture the whole scrollable page instead.
            byte[] png = fullPageScreenshotUnstuck(p, 10000);
            if (png != null && png.length > 0) b64 = java.util.Base64.getEncoder().encodeToString(png);
        } catch (Exception e) {
            System.out.println("step: full-page screenshot of target page failed (" + name + "): " + e.getMessage());
            try {
                if (page != null && page != p) {
                    byte[] png = fullPageScreenshotUnstuck(page, 8000);
                    if (png != null && png.length > 0) b64 = java.util.Base64.getEncoder().encodeToString(png);
                }
            } catch (Exception e2) {
                // A PDF viewer tab (or similar) can stall a full-page capture - fall back to whatever the
                // viewport shows rather than losing the screenshot entirely.
                try {
                    byte[] png = p.screenshot(new Page.ScreenshotOptions().setTimeout(5000));
                    if (png != null && png.length > 0) b64 = java.util.Base64.getEncoder().encodeToString(png);
                } catch (Exception ignore) {}
            }
        }
        steps.add(new String[]{String.valueOf(shotCount), name, desc, expected, Reasons.appendTo(actual), status, b64});
        System.out.printf("  %2d [%-6s] %s%n", shotCount, status, name);
        if ("FAIL".equalsIgnoreCase(status)) writeFailureDetail(p, shotCount, name, desc, expected, actual);
        appendHistory(status, name);
    }
    /** Convenience: step on the primary page. */
    public void step(String name, String desc, String expected, String actual, String status) {
        step(page, name, desc, expected, actual, status);
    }

    /**
     * Record a step whose screenshot was captured elsewhere (e.g. a PDF report tab that Playwright
     * cannot screenshot reliably in the background). {@code png} may be null → the step is recorded
     * imageless.
     */
    /**
     * Bring a form SECTION into view so the step's screenshot shows it filled.
     *
     * <p>Screenshots are viewport-sized, and these forms are several screens long — a step for NOK / Payor /
     * Visit captured the top of the page instead of the section it had just filled. Matches the panel header by
     * text (e.g. "Patient Information", "Payor"), centres it, and lets the scroll settle.</p>
     */
    /**
     * Open a COLLAPSED section (accordion panel) and scroll to it, so the step's screenshot shows its contents.
     *
     * <p>Only clicks when the panel's body is actually hidden — clicking an already-open header would collapse
     * it and the capture would show even less.</p>
     */
    public void openSection(String titleRegex) {
        try {
            Object what = page.evaluate("(re) => { const rx=new RegExp(re,'i'); const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const heads=[...document.querySelectorAll('.panel-title,.panel-heading,.box-title,a,h3,h4,h5,div,span')]"
                    + "   .filter(e=>e.offsetParent!==null).map(e=>({e,t:norm(e.textContent)}))"
                    + "   .filter(x=>x.t && x.t.length<45 && rx.test(x.t));"
                    + " if(!heads.length) return 'no header';"
                    + " const h=heads[0].e;"
                    // the panel this header controls: aria-controls / href="#collapseX" / the nearest collapse body
                    + " const id=(h.getAttribute('aria-controls')||'') || ((h.getAttribute('href')||'').replace(/^#/,''));"
                    + " let body = id ? document.getElementById(id) : null;"
                    + " if(!body){ const p=h.closest('.panel,.box'); if(p) body=p.querySelector('.panel-collapse,.panel-body,.box-body'); }"
                    + " const open = !!body && body.offsetParent!==null && body.getBoundingClientRect().height>40;"
                    + " if(!open){ (h.querySelector('a')||h).click(); return 'opened \"'+heads[0].t+'\"'; }"
                    + " return 'already open \"'+heads[0].t+'\"'; }", titleRegex);
            page.waitForTimeout(900);
            System.out.println("openSection(" + titleRegex + "): " + what);
        } catch (Exception e) {
            System.out.println("openSection(" + titleRegex + "): " + e.getMessage());
        }
        scrollToSection(titleRegex);
    }

    public void scrollToSection(String titleRegex) {
        try {
            Object found = page.evaluate("(re) => { const rx=new RegExp(re,'i'); const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const cand=[...document.querySelectorAll('.panel-title,.panel-heading,.box-title,legend,h3,h4,h5,a,div,span')]"
                    + "   .filter(e=>e.offsetParent!==null).map(e=>({e,t:norm(e.textContent)}))"
                    + "   .filter(x=>x.t && x.t.length<45 && rx.test(x.t));"
                    + " if(!cand.length) return ''; cand[0].e.scrollIntoView({block:'center'}); return cand[0].t; }", titleRegex);
            page.waitForTimeout(600);
            if (found == null || found.toString().isEmpty())
                System.out.println("scrollToSection: no section matching /" + titleRegex + "/ — screenshot may not show it");
        } catch (Exception e) {
            System.out.println("scrollToSection(" + titleRegex + "): " + e.getMessage());
        }
    }

    /**
     * The error a report tab is showing, or "" when it rendered.
     *
     * <p>A report tab that opens is not a report that WORKED: the Crystal pages answer with an ASP.NET
     * "Server Error in '/' Application" (typically {@code Logon failed ... incorrect log on parameters}) and a
     * stack trace, which screenshots perfectly happily. Judging those steps on "a tab opened" or "a screenshot
     * was captured" marked a broken report PASS. Returns the first meaningful lines so the report says what
     * went wrong.</p>
     */
    public static String reportPageError(Page p) {
        // A tab existing at the right URL is not proof it loaded — the host can come back as a browser-level
        // DNS/connection failure (confirmed live: dsh-nhisforms.kpjhealth.com.my DNS_PROBE_FINISHED_NXDOMAIN),
        // which the app-error text scan below never sees since Chrome's own error page has no such text.
        try { if (p.url().startsWith("chrome-error://")) return "chrome-error page (" + p.url() + ")"; }
        catch (Exception ignore) { }
        try {
            Object r = p.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const body=document.body ? (document.body.innerText||'') : '';"
                    + " const title=document.title||'';"
                    + " const dnsBad=(title+' '+body).match(/this site can.?t be reached|dns_probe[a-z_]*|err_connection[a-z_]*|err_name_not_resolved|err_internet_disconnected/i);"
                    + " if(dnsBad) return dnsBad[0];"
                    + " const bad=/server error in|logon failed|unhandled exception|runtime error|comexception"
                    + "|could not be found|access is denied|invalid viewstate|the resource cannot be found/i;"
                    + " if(!bad.test(body)) return '';"
                    + " const lines=body.split('\\n').map(norm).filter(x=>x);"
                    + " const start=lines.findIndex(x=>bad.test(x));"
                    + " return lines.slice(Math.max(0,start), Math.max(0,start)+3).join(' | ').slice(0,300); }");
            return r == null ? "" : r.toString().trim();
        } catch (Exception e) {
            return "";                                   // a PDF/blank viewer has no readable body — not an error
        }
    }

    public void step(byte[] png, String name, String desc, String expected, String actual, String status) {
        shotCount++;
        String b64 = (png != null && png.length > 0) ? java.util.Base64.getEncoder().encodeToString(png) : "";
        steps.add(new String[]{String.valueOf(shotCount), name, desc, expected, Reasons.appendTo(actual), status, b64});
        System.out.printf("  %2d [%-6s] %s%n", shotCount, status, name);
    }

    /** Set report metadata (call early in body() so a report can be written even on failure). */
    public void meta(String title, String module, String note) { rTitle = title; rModule = module; rNote = note; }

    // ---- optional: the full REPORT_TEMPLATE.html layout (opt-in per test) ------------------------------------------------------------
    // A test that calls useTemplateReport(...) gets the template's exact Test Summary (Test Case / Application URL / Total Steps / Passed /
    // Manual / Failed / Overall Result), an Executed / Tester header line, step_N.png screenshot links, step-named screenshot captions and a
    // separate Known Defects section; its other addSummary(...) rows move to an "Execution Details" table. Tests that never call it keep the
    // classic layout from HtmlReport.write(...) unchanged.
    private boolean templateReport = false;
    private String templateTestCase = "";
    private String executedAt = "";
    private final List<Object[]> knownDefects = new ArrayList<>(); // {defect, manual observation, automated check, Supplier<String> automated status}

    /** Write this test's report in the full REPORT_TEMPLATE.html layout; {@code testCaseName} fills the summary's "Test Case" row. */
    public void useTemplateReport(String testCaseName) { templateReport = true; templateTestCase = testCaseName == null ? "" : testCaseName; }

    /**
     * Record a MANUALLY OBSERVED defect for the report's Known Defects section (template layout only). It is never counted as a step.
     * {@code automatedStatus} is read when the report is written: the status of the automated check that covers the defect
     * (PASS / FAIL / BLOCKED / NOT RUN), or e.g. "NOT AUTOMATED" when none does; {@code null} = not automated.
     */
    public void addKnownDefect(String defect, String manualObservation, String automatedCheck, java.util.function.Supplier<String> automatedStatus) {
        knownDefects.add(new Object[]{defect, manualObservation, automatedCheck, automatedStatus});
    }

    /**
     * Order of the steps in the HTML report. Default: as recorded (unchanged for every existing test). A test may override this to present the
     * rows in another order (e.g. the order its checks executed); it must return the same rows. The report numbers the rows 1..N in the
     * returned order, so each Screenshot link still points at its own image.
     */
    protected List<String[]> reportStepOrder(List<String[]> recorded) { return recorded; }

    /** Append a Test-Summary key/value row (call anytime during body()). */
    public void addSummary(String key, String value) { summaryRows.add(new String[]{key, value}); }

    private final List<String[]> diagnosticRows = new ArrayList<>(); // {key, value} — only reported when a step failed

    /**
     * Append a Test-Summary row that is only for diagnosing a failure (for example a dump of the screen's controls): it is left out of the report
     * when every step passed, so a passing report keeps a short, result-only summary, and is added after the result rows when any step failed.
     */
    public void addDiagnostic(String key, String value) { diagnosticRows.add(new String[]{key, value}); }

    /** Records the failure as a FAIL step (with a screenshot of the current page if possible). */
    private void failStep(Throwable e) {
        shotCount++;
        String b64 = "";
        try {
            if (page != null) {
                byte[] png = fullPageScreenshotUnstuck(page, 8000);
                if (png != null && png.length > 0) b64 = java.util.Base64.getEncoder().encodeToString(png);
            }
        } catch (Exception shotEx) {
            try {
                if (page != null) {
                    byte[] png = page.screenshot(new Page.ScreenshotOptions().setTimeout(5000));
                    if (png != null && png.length > 0) b64 = java.util.Base64.getEncoder().encodeToString(png);
                }
            } catch (Exception ignore) {}
        }
        steps.add(new String[]{String.valueOf(shotCount), "ERROR", "Unexpected error during the test",
                "Test completes", Reasons.appendTo("FAILED: " + e.getMessage()), "FAIL", b64});
        writeFailureDetail(page, shotCount, "ERROR", "Unexpected error during the test", "Test completes", "FAILED: " + e.getMessage());
        appendHistory("FAIL", "ERROR");
    }

    // ---- self-healing agent support ---------------------------------------
    // Best-effort capture, FAIL steps only: URL + a small live-DOM summary, written as a sidecar file so
    // com.kpj.heal.SelfHealingAgent can diagnose a failure without needing the (already-closed) browser.
    // Wrapped so it can NEVER affect this test's own pass/fail outcome or timing.

    /** How long to wait, on a FAIL step only, before taking the SECOND ("settled") DOM capture — long enough
     *  for a slow Angular digest/cascade to finish, short enough not to meaningfully lengthen a failing run. */
    private static final int FAILURE_SETTLE_DELAY_MS = 3000;

    /** Visible button texts, select ng-model -> currently selected option text, section/panel headings,
     *  visible elements' ng-click handlers (V2), and each select's FULL live option-text list (V2).
     *
     *  <p>The heading selector includes {@code a}: several of this codebase's anchored panel/section-title
     *  regexes ({@code PatchProposer.RAW_PANEL_TITLE_REGEX}'s target shape, e.g. {@code
     *  HospitalLocation.navigateViaMenu()}'s {@code /^\s*location\s*$/i}) are applied to menu-LINK elements,
     *  not just {@code .panel-title}/{@code h3-h5}/{@code legend} — without {@code a} here, that rule would
     *  never see live evidence for those cases at all and could never propose a fix for them.</p> */
    private static String captureDomSummary(Page p) {
        try {
            Object r = p.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const buttons=[...document.querySelectorAll('button')].filter(b=>b.offsetParent!==null)"
                    + "   .map(b=>norm(b.innerText)).filter(t=>t).slice(0,60);"
                    + " const selects=[...document.querySelectorAll('select[ng-model]')].slice(0,40).map(s=>{"
                    + "   const o=s.options[s.selectedIndex]; return (s.getAttribute('ng-model')||'')+':'+norm(o?o.text:''); });"
                    + " const heads=[...document.querySelectorAll('.panel-title,.panel-heading,.box-title,h3,h4,h5,legend,a')]"
                    + "   .filter(e=>e.offsetParent!==null).map(e=>norm(e.textContent)).filter(t=>t&&t.length<60).slice(0,40);"
                    + " const clicks=[...document.querySelectorAll('button,a,[ng-click]')].filter(e=>e.offsetParent!==null)"
                    + "   .map(e=>e.getAttribute('ng-click')||'').filter(t=>t).slice(0,60);"
                    + " const selectOpts=[...document.querySelectorAll('select[ng-model]')].slice(0,40).map(s=>{"
                    + "   const opts=[...s.options].map(o=>norm(o.text)).filter(t=>t).slice(0,60).join('~');"
                    + "   return (s.getAttribute('ng-model')||'')+':'+opts; });"
                    + " return {buttons, selects, heads, clicks, selectOpts}; }");
            if (!(r instanceof Map)) return "";
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) r;
            return "buttons=" + joinList(m.get("buttons"), "|") + "\n"
                 + "selects=" + joinList(m.get("selects"), ";") + "\n"
                 + "headings=" + joinList(m.get("heads"), "|") + "\n"
                 + "ngclicks=" + joinList(m.get("clicks"), "|") + "\n"
                 + "selectopts=" + joinList(m.get("selectOpts"), ";");
        } catch (Exception e) {
            return ""; // best-effort only — never let DOM capture break the test
        }
    }

    @SuppressWarnings("unchecked")
    private static String joinList(Object listObj, String sep) {
        if (!(listObj instanceof List)) return "";
        StringBuilder sb = new StringBuilder();
        for (Object o : (List<Object>) listObj) {
            String s = String.valueOf(o).replace("\n", " ").replace("\r", " ").replace(sep, " ").trim();
            if (s.isEmpty()) continue;
            if (sb.length() > 0) sb.append(sep);
            sb.append(s);
        }
        return sb.toString();
    }

    /** Re-keys a captureDomSummary() block ("buttons=..\nselects=..\nheadings=..") with the given prefix. */
    private static String prefixDomKeys(String domBlock, String prefix) {
        if (domBlock == null || domBlock.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String line : domBlock.split("\n", -1)) {
            if (line.isEmpty()) continue;
            sb.append(prefix).append(line).append('\n');
        }
        return sb.toString();
    }

    /**
     * V2 capability 4 — appends ONE line ("status\tstepName") to test-output/failures/history-&lt;testId&gt;.tsv
     * for every step (PASS/FAIL/MANUAL alike), across however many runs this test has had. Unlike the
     * per-run HTML/TSV report (which is overwritten each run), this file accumulates, so
     * {@code com.kpj.heal.FailureHistory} can tell a step that ALWAYS fails apart from one that sometimes
     * passes and sometimes fails — the signature of an intermittent/timing flake rather than a permanent
     * break. Append-only, best-effort, and — like the FAIL-only capture above — must never affect this
     * test's own pass/fail outcome.
     */
    private void appendHistory(String status, String name) {
        try {
            Path failuresDir = reportDir.getParent() != null ? reportDir.getParent().resolve("failures") : Paths.get("failures");
            Files.createDirectories(failuresDir);
            String safeTestId = testId.replaceAll("[^A-Za-z0-9._-]", "_");
            Files.writeString(failuresDir.resolve("history-" + safeTestId + ".tsv"),
                    clean(status) + "\t" + clean(name) + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignore) { /* history is best-effort; must never break the test */ }
    }

    /**
     * Writes test-output/failures/&lt;testId&gt;_&lt;stepNum&gt;.txt (key=value lines) for a FAIL step:
     * URL, an immediate ("T0") DOM summary, and — after {@link #FAILURE_SETTLE_DELAY_MS} — a second,
     * "settled" DOM summary (settled_buttons / settled_selects / settled_headings). The settled capture is
     * what lets the self-healing agent tell a timing race (field empty at T0, populated moments later)
     * apart from a genuine locator/workflow change (still absent/empty at both captures).
     */
    private void writeFailureDetail(Page p, int stepNum, String name, String desc, String expected, String actual) {
        try {
            Path failuresDir = reportDir.getParent() != null ? reportDir.getParent().resolve("failures") : Paths.get("failures");
            Files.createDirectories(failuresDir);
            String url = "";
            try { if (p != null) url = p.url(); } catch (Exception ignore) { }
            String dom = p != null ? captureDomSummary(p) : "";
            String settledDom = "";
            try {
                if (p != null) { p.waitForTimeout(FAILURE_SETTLE_DELAY_MS); settledDom = captureDomSummary(p); }
            } catch (Exception ignore) { /* settled capture is best-effort on top of best-effort */ }
            String safeTestId = testId.replaceAll("[^A-Za-z0-9._-]", "_");
            StringBuilder sb = new StringBuilder();
            sb.append("testId=").append(clean(testId)).append('\n');
            sb.append("page=").append(clean(rTitle.isBlank() ? testId : rTitle)).append('\n');
            sb.append("step=").append(clean(name)).append('\n');
            sb.append("desc=").append(clean(desc)).append('\n');
            sb.append("expected=").append(clean(expected)).append('\n');
            sb.append("actual=").append(clean(actual)).append('\n');
            sb.append("url=").append(clean(url)).append('\n');
            sb.append(dom).append('\n');
            sb.append(prefixDomKeys(settledDom, "settled_"));
            Files.writeString(failuresDir.resolve(safeTestId + "_" + stepNum + ".txt"), sb.toString());
        } catch (Exception ignore) { /* capture is best-effort; must never break the test */ }
    }

    /**
     * Report id for the report file / title / TSV — {@link #testId} by default.
     *
     * <p>OVERRIDE this (instead of adding a second constructor) when a test class reuses another test's whole flow
     * but must report under its own name. {@code testId} is {@code public final}, so the only other way to change
     * it is a parameterised constructor — and a test class with TWO constructors is rejected outright by JUnit
     * ("must declare a single constructor"), which silently made the parent class unrunnable.</p>
     */
    protected String reportId() { return testId; }

    /** Writes this test's own standard-format report (idempotent; always called by run()). */
    private void writeReport() {
        if (reported) return;
        reported = true;
        final String rid = reportId() == null || reportId().isBlank() ? testId : reportId();
        if (rTitle.isBlank()) rTitle = rid;
        // Name the report file after the PAGE (strip the "TCxx_" prefix from the testId) — e.g. Registration.html,
        // IP_Admission.html — instead of a generic TestReport.html. Screenshots are embedded (base64) in the HTML,
        // so nothing else is written to the folder.
        String reportFile = rid.replaceFirst("^TC\\d+_", "");
        if (reportFile.isBlank()) reportFile = rid;
        reportFile = reportFile.replaceAll("[^A-Za-z0-9._-]", "_") + ".html";
        boolean anyFailed = false;
        for (String[] s : steps) if ("FAIL".equalsIgnoreCase(s[5])) { anyFailed = true; break; }
        if (anyFailed) summaryRows.addAll(diagnosticRows);
        List<String[]> reportSteps = steps;
        try {
            List<String[]> recorded = new ArrayList<>(steps);
            List<String[]> ordered = reportStepOrder(recorded);
            if (ordered != null && ordered != recorded && ordered.size() == steps.size()) {   // default (returns its argument): rows used exactly as recorded
                reportSteps = new ArrayList<>();
                int n = 0;
                for (String[] s : ordered) { String[] c = s.clone(); c[0] = String.valueOf(++n); reportSteps.add(c); }
            }
        } catch (Throwable t) { System.out.println("[" + testId + "] report step order kept as recorded: " + t); }
        if (templateReport) {
            List<String[]> defects = new ArrayList<>();
            for (Object[] d : knownDefects) {
                String st;
                try { st = d[3] == null ? "NOT AUTOMATED" : String.valueOf(((java.util.function.Supplier<?>) d[3]).get()); }
                catch (Throwable t) { st = "NOT RUN"; }
                defects.add(new String[]{String.valueOf(d[0]), String.valueOf(d[1]), d[2] == null ? "" : String.valueOf(d[2]), st});
            }
            HtmlReport.writeTemplate(reportDir, reportFile, rTitle, BASE, rModule, rNote, templateTestCase.isBlank() ? rTitle : templateTestCase,
                    executedAt, USER, summaryRows, reportSteps, defects);
        } else {
            HtmlReport.write(reportDir, reportFile, rTitle, BASE, rModule, rNote, summaryRows, reportSteps);
        }
        System.out.println("Report: " + reportDir.resolve(reportFile).toAbsolutePath());

        // Machine-readable per-step result for the CI aggregator (ReportAggregator):
        //   status \t page \t testId \t step \t expected \t actual   (one line per step)
        // The "page" is the report title (e.g. "Emergency List View (Change Admission Type)").
        try {
            String page = rTitle.isBlank() ? rid : rTitle;
            StringBuilder tsv = new StringBuilder();
            for (String[] s : steps) {
                String status = s.length > 5 ? s[5] : "";
                String name = s.length > 1 ? s[1] : "";
                String expected = s.length > 3 ? s[3] : "";
                String actual = s.length > 4 ? s[4] : "";
                tsv.append(clean(status)).append('\t').append(clean(page)).append('\t').append(clean(rid)).append('\t')
                        .append(clean(name)).append('\t').append(clean(expected)).append('\t').append(clean(actual)).append('\n');
            }
            // Write the per-step data to a hidden sibling folder (aggregate-data) — NOT into reports/ — so the
            // reports folder stays HTML-only. The aggregator (ReportAggregator) reads the tsv from there.
            String tsvFile = reportFile.replaceFirst("\\.html$", ".tsv");
            Path dataDir = reportDir.getParent() != null ? reportDir.getParent().resolve("aggregate-data")
                                                          : Paths.get("aggregate-data");
            Files.createDirectories(dataDir);
            Files.writeString(dataDir.resolve(tsvFile), tsv.toString());
        } catch (Exception ignore) { /* report file is the source of truth; tsv is best-effort */ }
    }

    /** Flatten a cell for TSV output (no tabs/newlines). */
    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace("\r", " ").replace("\n", " ").trim();
    }
}
