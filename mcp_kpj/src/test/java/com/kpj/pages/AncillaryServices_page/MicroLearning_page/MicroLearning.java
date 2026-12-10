package com.kpj.pages.AncillaryServices_page.MicroLearning_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.ElementHandle;
import com.microsoft.playwright.Frame;
import com.microsoft.playwright.FrameLocator;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; <b>MicroLearning</b> ({@code #/MicroLearning}) - Page Object. Independent of every other Ancillary Services screen.
 *
 * <p>Extends {@link ReadOnlyScreen}: the framework's write guard (aborts IUD / Save / Insert / Update ... requests), API / console
 * monitors and JAlert capture are inherited unchanged. This class only adds what MicroLearning needs.</p>
 *
 * <p><b>The screen is a thin host.</b> The nHIS page ({@code MicroLearningController}) renders one button and one {@code <iframe>} of the
 * external SANCY101 site. Everything a user works with (group search, group cards, course list, Back, certificate lookup) lives
 * INSIDE that cross-origin iframe, so every such element is reached through {@link #sancy()} (a Playwright {@link FrameLocator}) or
 * {@link #sancyFrame()}, never through {@code page.locator}.</p>
 *
 * <p>Locators read from the live DOM (devhis v2026.12.10.655 and https://www.sancy101.com, 10/12/2026):</p>
 * <ul>
 *   <li>Sidebar: {@code Ancillary Services} &gt; {@code a[href='#/MicroLearning']}. Header {@code .page_title} "MICROLEARNING".</li>
 *   <li>Host: {@code main.content} &gt; {@code button[ng-click='OpenMicroLearningInNewTab()']} (text "Open in New Tab"; its code is
 *       {@code $window.open('https://www.sancy101.com/', '_blank')}) and {@code iframe[title='MicroLearning'][src='https://www.sancy101.com/']}.</li>
 *   <li>Group list ({@code index.php}): {@code form.formfilter} with {@code input[name='filtergroup']} (placeholder "Search Group") and
 *       {@code input[name='submitfilter']} (value SEARCH, a real POST to index.php, so the frame reloads); cards
 *       {@code div.animated} (CSS-animated, class {@code fadeInLeft|fadeInUp|fadeInRight}) each with an {@code img}, the group name in
 *       {@code .row > .col-12} and {@code a[href^='course.php?gid=']} (text "Enter").</li>
 *   <li>Course list ({@code course.php?gid=N}): {@code a[href='./index.php']} "Back"; {@code input[name='filterkursus']} (placeholder
 *       "Search Courses") in the same {@code form.formfilter}; cards {@code div.animated} with an {@code img} (the course title is part
 *       of the picture, alt "pic"), enrolment count ({@code .fa-user} + number), {@code [data-toggle='modal']} "Content" button, price
 *       label and {@code a[href^='entercourse.php?num=']} "Enter"; the title text exists only in the hidden {@code #modal-content-N}
 *       heading.</li>
 *   <li>Footer on both pages: {@code footer#footer #cetak-sijil} "Download Your Certificate" with an e-mail box {@code #letak-sijil}
 *       (name {@code no-ti-ke}) and {@code #submit-sijil}; a POST to the SANCY101 server, not a file link.</li>
 * </ul>
 *
 * <p><b>Safety.</b> Besides the inherited write guard, {@link #installGuards()} adds a SANCY101-only route that refuses
 * {@code entercourse.php} (may enrol the user) and the certificate lookup (posts an e-mail address) unless the run opts in with
 * {@code -Ddevhis.microlearning.allowEnrollment=true} / {@code -Ddevhis.microlearning.allowCertificateDownload=true}.</p>
 */
public class MicroLearning extends ReadOnlyScreen {

    public static final String ROUTE = "#/MicroLearning";
    public static final String MENU_PARENT = "^\\s*Ancillary Services\\s*$";
    public static final String HOST_IFRAME = "iframe[title='MicroLearning']";
    public static final String OPEN_IN_NEW_TAB = "button[ng-click='OpenMicroLearningInNewTab()']";
    public static final String SANCY_URL = "https://www.sancy101.com/";

    /** Only the SANCY101 domain (sancy101.com and sub-domains); never devhis.sancyberhad.com. */
    public static final Pattern SANCY_HOST = Pattern.compile("^https?://([^/]*\\.)?sancy101\\.com([:/?#]|$)", Pattern.CASE_INSENSITIVE);

    public static final String SEARCH_FORM = "form.formfilter";
    public static final String SEARCH_INPUT = "form.formfilter input[type='text']";
    public static final String SEARCH_SUBMIT = "form.formfilter input[name='submitfilter']";
    public static final String GROUP_ENTER = "a[href^='course.php?gid=']";
    public static final String COURSE_ENTER = "a[href^='entercourse.php?num=']";
    public static final String BACK_LINK = "a[href='./index.php']";
    public static final String CERT_EMAIL = "#letak-sijil";
    public static final String CERT_SUBMIT = "#submit-sijil";
    private static final String CERT_FIELD = "no-ti-ke";

    // opt-in switches (system properties) ------------------------------------------------
    public static boolean enrollmentAllowed() { return Boolean.getBoolean("devhis.microlearning.allowEnrollment"); }
    public static boolean certificateDownloadAllowed() { return Boolean.getBoolean("devhis.microlearning.allowCertificateDownload"); }
    public static String certificateEmail() { return prop("devhis.microlearning.certificateEmail"); }
    public static String noCertificateEmail() { return prop("devhis.microlearning.noCertificateEmail"); }
    private static String prop(String k) { String v = System.getProperty(k); return v == null ? "" : v.trim(); }

    /** SANCY101 requests that failed at network level (aborted, DNS, refused) - for the report's failed-network section. */
    public final List<String> sancyRequestFailures = Collections.synchronizedList(new ArrayList<>());
    /** Native dialogs raised by the page (alert / confirm / prompt): proof that script-like input did not execute. */
    public final List<String> dialogs = Collections.synchronizedList(new ArrayList<>());
    /** Requests the outage simulation aborted. */
    public final List<String> outageBlocked = Collections.synchronizedList(new ArrayList<>());

    private boolean sancyGuardsInstalled = false;
    private final Consumer<Route> outageHandler = route -> {
        outageBlocked.add(route.request().method() + " " + trim(route.request().url(), 120));
        route.abort();
    };

    public MicroLearning(Page page) {
        super(page);
        allowWindowOpen = true;   // "Open in New Tab" must really open a tab; window.open is still recorded by hookAlerts()
    }

    // ---- guards ---------------------------------------------------------------------------

    /** Inherited write guard + monitors, then the SANCY101-only safety route. Call BEFORE login. */
    @Override
    public void installGuards() {
        super.installGuards();
        if (sancyGuardsInstalled) return;
        sancyGuardsInstalled = true;
        page.route(SANCY_HOST, route -> {
            Request r = route.request();
            String url = r.url(), body = "";
            try { String pd = r.postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            if (url.contains("/entercourse.php") && !enrollmentAllowed()) {
                refuse(r, "Enter Course may enrol the user - not allowed without -Ddevhis.microlearning.allowEnrollment=true");
                route.abort();
                return;
            }
            if (body.contains(CERT_FIELD + "=") && !certificateDownloadAllowed()) {
                refuse(r, "certificate lookup posts an e-mail address - not allowed without -Ddevhis.microlearning.allowCertificateDownload=true");
                route.abort();
                return;
            }
            route.fallback();   // everything else goes to the framework's guard, which resumes it
        });
        page.onRequestFailed(r -> {
            if (SANCY_HOST.matcher(r.url()).find()) sancyRequestFailures.add(r.method() + " " + trim(r.url(), 120) + " -> " + r.failure());
        });
        page.onDialog(d -> {
            dialogs.add(d.type() + ": " + trim(d.message(), 120));
            try { d.dismiss(); } catch (Exception ignore) { }
        });
    }

    private void refuse(Request r, String why) {
        String rec = r.method() + " " + trim(r.url(), 120) + " (" + why + ")";
        blockedWrites.add(rec);
        System.out.println("MICROLEARNING GUARD: refused " + rec);
    }

    /** Make every request to the SANCY101 domain (only) fail, as if the site were down. Pair with {@link #restoreSancy101()}. */
    public void blockSancy101() {
        outageBlocked.clear();
        page.route(SANCY_HOST, outageHandler);
    }

    /** Remove the outage route again. Safe to call twice. */
    public void restoreSancy101() {
        try { page.unroute(SANCY_HOST, outageHandler); } catch (Exception ignore) { }
    }

    // ---- navigation -------------------------------------------------------------------------

    /** Ancillary Services &gt; MicroLearning through the sidebar (in-app hash change; a reload would log nHIS out). */
    public boolean open() {
        if (isOnRoute(ROUTE) && isVisible(HOST_IFRAME)) { hookAlerts(); return true; }
        return openViaMenuPath(ROUTE, HOST_IFRAME, MENU_PARENT);
    }

    /** Leave through Home and open again, so every scenario starts with a fresh controller and a fresh iframe. */
    public boolean reopen() { goHome(); return open(); }

    public boolean expandAncillaryMenu() { return expandMenuEntry(null, MENU_PARENT); }

    /** True when the MicroLearning link is visible AND sits directly under the Ancillary Services entry. */
    public boolean menuEntryUnderAncillary() {
        Object r = page.evaluate("""
                () => { const a = document.querySelector("a[href='#/MicroLearning']"); if (!a || a.offsetParent === null) return false;
                  const ul = a.closest('ul'); const li = ul ? ul.closest('li') : null; const pa = li ? li.querySelector(':scope > a') : null;
                  return !!pa && /^\\s*Ancillary Services\\s*$/i.test(pa.textContent.replace(/\\s+/g, ' ').trim()); }""");
        return Boolean.TRUE.equals(r);
    }

    // ---- host (nHIS) side ----------------------------------------------------------------------

    public boolean hostIframeVisible() { return isVisible(HOST_IFRAME); }
    public boolean openInNewTabVisible() { return isVisible(OPEN_IN_NEW_TAB); }

    public String openInNewTabText() {
        Object r = page.evaluate("() => { const b = document.querySelector(\"" + OPEN_IN_NEW_TAB + "\"); return b ? b.innerText.replace(/\\s+/g, ' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public String hostIframeSrc() {
        Object r = page.evaluate("() => { const f = document.querySelector(\"" + HOST_IFRAME + "\"); return f ? f.getAttribute('src') : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Bounding boxes (l, t, r, b, w, h) of the Open in New Tab button, the iframe and main.content; a missing element is null. */
    @SuppressWarnings("unchecked")
    public Map<String, Map<String, Number>> hostRects() {
        Object r = page.evaluate("""
                () => { const r = e => { if (!e) return null; const x = e.getBoundingClientRect(); return {l: x.left, t: x.top, r: x.right, b: x.bottom, w: x.width, h: x.height}; };
                  return {button: r(document.querySelector("button[ng-click='OpenMicroLearningInNewTab()']")),
                          iframe: r(document.querySelector("iframe[title='MicroLearning']")), main: r(document.querySelector('main.content'))}; }""");
        return (Map<String, Map<String, Number>>) r;
    }

    /** Number of mandatory markers (required attribute, .required / .mandatory class, or a literal "*") in the nHIS host area. */
    public int hostMandatoryMarkers() {
        Object r = page.evaluate("""
                () => { const m = document.querySelector('main.content'); if (!m) return -1;
                  return m.querySelectorAll('[required],.required,.mandatory').length + (m.innerText.includes('*') ? 1 : 0); }""");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    public int hostSelectCount() {
        Object r = page.evaluate("() => { const m = document.querySelector('main.content'); return m ? m.querySelectorAll('select').length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Stamp the nHIS document; if the marker survives an action, the nHIS screen was not reloaded. */
    public String stampHost() {
        String m = "ml-" + System.nanoTime();
        page.evaluate("(m) => { window.__mlHostMarker = m; }", m);
        return m;
    }

    public boolean hostMarkerIntact(String marker) {
        try { return marker.equals(String.valueOf(page.evaluate("() => window.__mlHostMarker || ''"))); }
        catch (Exception e) { return false; }
    }

    /** Click Open in New Tab and return the popup Playwright reports (waits for the real popup event, never assumes it). */
    public Page openInNewTab() {
        return page.waitForPopup(() -> page.locator(OPEN_IN_NEW_TAB).click());
    }

    // ---- the embedded SANCY101 frame ------------------------------------------------------------

    /** Locator root for everything inside the iframe. */
    public FrameLocator sancy() { return page.frameLocator(HOST_IFRAME); }

    /** The iframe's live Frame (stays the same object across the frame's own navigations); null when absent. */
    public Frame sancyFrame() {
        try {
            ElementHandle h = page.querySelector(HOST_IFRAME);
            return h == null ? null : h.contentFrame();
        } catch (Exception e) {
            return null;
        }
    }

    public String sancyFrameUrl() {
        Frame f = sancyFrame();
        return f == null ? "" : f.url();
    }

    /** True once the SANCY101 search form is shown inside the iframe and its card animations have finished. */
    public boolean waitForSancyReady(int timeoutMs) {
        try {
            sancy().locator(SEARCH_FORM).first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs));
        } catch (Exception e) {
            return false;
        }
        waitForAnimationsToFinish(8000);
        return true;
    }

    /** The cards fade / slide in with CSS animations; measuring their layout before they stop gives false overlaps. */
    public void waitForAnimationsToFinish(int timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            try {
                Frame f = sancyFrame();
                if (f == null) return;
                Object n = f.evaluate("() => document.getAnimations().filter(a => a.playState === 'running' || a.playState === 'pending').length");
                if (n instanceof Number && ((Number) n).intValue() == 0) { page.waitForTimeout(150); return; }
            } catch (Exception ignore) { }
            page.waitForTimeout(200);
        }
    }

    /** Mark the iframe document; the marker disappears when the frame loads a new document (its forms and links reload it). */
    private void markFrame(Frame f) { f.evaluate("() => { window.__mlMark = true; }"); }

    private void awaitFrameReload(Frame f) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                f.waitForFunction("() => window.__mlMark !== true && document.readyState === 'complete'", null,
                        new Frame.WaitForFunctionOptions().setTimeout(25000));
                break;
            } catch (RuntimeException e) {
                if (attempt == 2) throw e;
            }
        }
        waitForSancyReady(15000);
    }

    @SuppressWarnings("unchecked")
    private List<String> strings(String js) {
        Frame f = sancyFrame();
        if (f == null) return new ArrayList<>();
        Object r = f.evaluate(js);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> maps(String js) {
        Frame f = sancyFrame();
        if (f == null) return new ArrayList<>();
        Object r = f.evaluate(js);
        return r instanceof List ? (List<Map<String, Object>>) r : new ArrayList<>();
    }

    /** Visible text of the iframe document (whitespace collapsed). */
    public String frameText() {
        Frame f = sancyFrame();
        if (f == null) return "";
        try {
            Object r = f.evaluate("() => (document.body ? document.body.innerText : '').replace(/\\s+/g, ' ').trim()");
            return r == null ? "" : r.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** Raw HTML of the iframe document (to prove script-like input was not echoed back unescaped). */
    public String frameHtml() {
        Frame f = sancyFrame();
        try { return f == null ? "" : f.content(); } catch (Exception e) { return ""; }
    }

    /** True when the iframe shows a browser error page / empty document instead of SANCY101 (used by the outage scenario). */
    public boolean frameIsEmptyOrError() {
        Frame f = sancyFrame();
        if (f == null) return true;
        String u = f.url();
        return u.startsWith("chrome-error:") || u.equals("about:blank") || u.isEmpty() || !sancyFormPresent();
    }

    private boolean sancyFormPresent() {
        try { return sancy().locator(SEARCH_FORM).count() > 0; } catch (Exception e) { return false; }
    }

    public boolean bannerShown() { return frameText().matches("(?is).*SANCY\\s*101.*"); }

    // ---- search box (group list and course list share it) ---------------------------------------------

    public String searchPlaceholder() {
        try { return String.valueOf(sancy().locator(SEARCH_INPUT).first().getAttribute("placeholder")); } catch (Exception e) { return ""; }
    }

    public String searchBoxValue() {
        try { return sancy().locator(SEARCH_INPUT).first().inputValue(); } catch (Exception e) { return null; }
    }

    public String searchButtonText() {
        try { return String.valueOf(sancy().locator(SEARCH_SUBMIT).first().getAttribute("value")); } catch (Exception e) { return ""; }
    }

    /** Type {@code text} (empty clears the box) and press SEARCH; returns once the frame has reloaded with the filtered page. */
    public void search(String text) {
        Frame f = sancyFrame();
        markFrame(f);
        sancy().locator(SEARCH_INPUT).first().fill(text);
        sancy().locator(SEARCH_SUBMIT).first().click();
        awaitFrameReload(f);
    }

    // ---- group list --------------------------------------------------------------------------------

    /** Group names in card order (e.g. IDEAS, cliniSENSE, Micro-Learning, IDEAS (Thai), icuCare). */
    public List<String> groupNames() {
        return strings("""
                () => [...document.querySelectorAll("a[href^='course.php?gid=']")].map(a => { const r = a.closest('.row');
                  const n = r ? r.querySelector('.col-12') : null; return n ? n.innerText.replace(/\\s+/g, ' ').trim() : ''; })""");
    }

    /** One map per group card: name, hasImg, imgLoaded, enter (button text), enterVisible, top, left, width, height. */
    public List<Map<String, Object>> groupCards() {
        return maps("""
                () => [...document.querySelectorAll("a[href^='course.php?gid=']")].map(a => { const r = a.closest('.row');
                  const n = r ? r.querySelector('.col-12') : null; const card = a.closest('div.animated');
                  const img = card ? card.querySelector('img') : null; const b = card ? card.getBoundingClientRect() : {top: 0, left: 0, width: 0, height: 0};
                  return {name: n ? n.innerText.replace(/\\s+/g, ' ').trim() : '', hasImg: !!img, imgLoaded: !!img && img.complete && img.naturalWidth > 0,
                    enter: a.innerText.trim(), enterVisible: a.getClientRects().length > 0, top: Math.round(b.top), left: Math.round(b.left),
                    width: Math.round(b.width), height: Math.round(b.height)}; })""");
    }

    /** Open a group by its card name; true when the course list loaded in the same iframe. */
    public boolean enterGroup(String groupName) {
        int i = groupNames().indexOf(groupName);
        if (i < 0) return false;
        Frame f = sancyFrame();
        markFrame(f);
        sancy().locator(GROUP_ENTER).nth(i).click();
        awaitFrameReload(f);
        return sancyFrameUrl().contains("course.php");
    }

    // ---- course list --------------------------------------------------------------------------------

    public boolean courseListShown() {
        try { return sancyFrameUrl().contains("course.php") && sancy().locator("input[name='filterkursus']").count() > 0; }
        catch (Exception e) { return false; }
    }

    public boolean backLinkVisible() {
        try { return sancy().locator(BACK_LINK).first().isVisible(); } catch (Exception e) { return false; }
    }

    /** Back inside SANCY101 (a link to index.php): reloads the iframe, never the nHIS page. */
    public void clickBack() {
        Frame f = sancyFrame();
        markFrame(f);
        sancy().locator(BACK_LINK).first().click();
        awaitFrameReload(f);
    }

    /** One map per course card: num, title (from the hidden modal heading), hasImg, imgLoaded, imgAlt, enrolment, content, price, enter, enterVisible. */
    public List<Map<String, Object>> courseCards() {
        return maps("""
                () => [...document.querySelectorAll("a[href^='entercourse.php?num=']")].map(a => {
                  const num = (a.getAttribute('href').match(/num=(\\d+)/) || [])[1] || '';
                  const row = a.closest('.row'); const card = a.closest('div.animated') || (row ? row.parentElement : null);
                  const img = card ? card.querySelector('img') : null; const users = row ? row.querySelector('.fa-user') : null;
                  const content = row ? row.querySelector('[data-toggle="modal"]') : null; const cols = row ? [...row.querySelectorAll('.col-3')] : [];
                  const modal = document.querySelector('#modal-content-' + num); const h = modal ? modal.querySelector('h1,h2,h3,h4,h5') : null;
                  return {num: num, title: h ? h.textContent.replace(/\\s+/g, ' ').trim() : '', hasImg: !!img,
                    imgLoaded: !!img && img.complete && img.naturalWidth > 0, imgAlt: img ? img.alt : '',
                    enrolment: users ? users.parentElement.innerText.replace(/\\s+/g, ' ').trim() : '', content: content ? content.innerText.trim() : '',
                    price: cols.length > 1 ? cols[cols.length - 1].innerText.trim() : '', enter: a.innerText.trim(), enterVisible: a.getClientRects().length > 0}; })""");
    }

    /** Open a course by its num (entercourse.php?num=N). Only reachable when the opt-in is on; returns the iframe URL afterwards. */
    public String enterCourse(String num) {
        Frame f = sancyFrame();
        markFrame(f);
        sancy().locator("a[href='entercourse.php?num=" + num + "']").click();
        awaitFrameReload(f);
        return sancyFrameUrl();
    }

    // ---- layout / footer ----------------------------------------------------------------------------

    /** Overlap check over the visible cards: {cards, overlaps}. Call after {@link #waitForAnimationsToFinish}. */
    @SuppressWarnings("unchecked")
    public Map<String, Number> cardOverlap() {
        Frame f = sancyFrame();
        Object r = f.evaluate("""
                () => { const els = [...document.querySelectorAll('div.animated')].filter(e => e.getClientRects().length); let n = 0;
                  for (let i = 0; i < els.length; i++) for (let j = i + 1; j < els.length; j++) {
                    const a = els[i].getBoundingClientRect(), b = els[j].getBoundingClientRect();
                    const w = Math.min(a.right, b.right) - Math.max(a.left, b.left), h = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
                    if (w > 2 && h > 2) n++; }
                  return {cards: els.length, overlaps: n, horizontalOverflow: document.documentElement.scrollWidth - document.documentElement.clientWidth}; }""");
        return (Map<String, Number>) r;
    }

    /** {scrollHeight, clientHeight} of the iframe document. */
    @SuppressWarnings("unchecked")
    public Map<String, Number> frameScrollMetrics() {
        return (Map<String, Number>) sancyFrame().evaluate(
                "() => ({scrollHeight: document.documentElement.scrollHeight, clientHeight: window.innerHeight})");
    }

    /** Scroll the iframe to its bottom; returns {scrollY, lastCardBottom, innerHeight, footerVisible}. */
    @SuppressWarnings("unchecked")
    public Map<String, Number> scrollFrameToBottom() {
        Frame f = sancyFrame();
        f.evaluate("() => window.scrollTo(0, document.documentElement.scrollHeight)");
        page.waitForTimeout(400);
        Object r = f.evaluate("""
                () => { const cards = [...document.querySelectorAll('div.animated')]; const last = cards[cards.length - 1];
                  const ft = document.querySelector('footer'); const fb = ft ? ft.getBoundingClientRect() : null;
                  return {scrollY: Math.round(window.scrollY), lastCardBottom: last ? Math.round(last.getBoundingClientRect().bottom) : -1,
                    innerHeight: window.innerHeight, footerVisible: fb ? (fb.top < window.innerHeight ? 1 : 0) : 0}; }""");
        return (Map<String, Number>) r;
    }

    public void scrollFrameToTop() {
        Frame f = sancyFrame();
        if (f != null) f.evaluate("() => window.scrollTo(0, 0)");
        page.waitForTimeout(200);
    }

    /** Visible "Search" / form controls with a mandatory marker (required attribute or a literal "*") inside the search form only. */
    public int searchFormMandatoryMarkers() {
        Frame f = sancyFrame();
        Object r = f.evaluate("""
                () => { const fm = document.querySelector('form.formfilter'); if (!fm) return -1;
                  return fm.querySelectorAll('[required],.required,.mandatory').length + (fm.parentElement && fm.parentElement.innerText.includes('*') ? 1 : 0); }""");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    public int frameSelectCount() {
        Object r = sancyFrame().evaluate("() => document.querySelectorAll('select').length");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Is the e-mail box of the certificate lookup marked required (HTML attribute)? */
    public boolean certificateEmailRequired() {
        Object r = sancyFrame().evaluate("() => { const e = document.querySelector('#letak-sijil'); return !!e && e.required; }");
        return Boolean.TRUE.equals(r);
    }

    /** True when the footer shows "Download Your Certificate" with its e-mail box and SEARCH button. */
    public boolean certificateFooterShown() {
        Object r = sancyFrame().evaluate("""
                () => { const f = document.querySelector('footer'); return !!f && /Download Your Certificate/i.test(f.innerText)
                  && !!f.querySelector('#letak-sijil') && !!f.querySelector('#submit-sijil'); }""");
        return Boolean.TRUE.equals(r);
    }

    // ---- certificate lookup (opt-in only: posts an e-mail address to SANCY101) -------------------------------

    public static final class CertificateOutcome {
        public boolean downloaded, popupOpened, reloaded;
        public String fileName = "", textBefore = "", textAfter = "";
    }

    /**
     * Fill the footer e-mail box and press SEARCH, then watch for a download, a popup or a reloaded page. Only call when
     * {@link #certificateDownloadAllowed()}; the SANCY101 route refuses the POST otherwise. Any downloaded file is deleted again.
     */
    public CertificateOutcome lookupCertificate(String email) {
        CertificateOutcome out = new CertificateOutcome();
        Frame f = sancyFrame();
        out.textBefore = frameText();
        markFrame(f);
        final Download[] dl = new Download[1];
        final Page[] pop = new Page[1];
        Consumer<Download> onDl = d -> dl[0] = d;
        Consumer<Page> onPop = p -> pop[0] = p;
        page.onDownload(onDl);
        page.onPopup(onPop);
        try {
            sancy().locator(CERT_EMAIL).fill(email);
            sancy().locator(CERT_SUBMIT).click();
            long end = System.currentTimeMillis() + 20000;
            while (System.currentTimeMillis() < end) {
                Object marked;
                try { marked = f.evaluate("() => window.__mlMark === true"); } catch (Exception e) { marked = Boolean.FALSE; }
                out.reloaded = !Boolean.TRUE.equals(marked);
                if (dl[0] != null || pop[0] != null || out.reloaded) break;
                page.waitForTimeout(300);
            }
            page.waitForTimeout(1500);   // a download usually starts just after the navigation
        } finally {
            page.offDownload(onDl);
            page.offPopup(onPop);
        }
        out.downloaded = dl[0] != null;
        if (dl[0] != null) {
            out.fileName = dl[0].suggestedFilename();
            try { dl[0].delete(); } catch (Exception ignore) { }
        }
        out.popupOpened = pop[0] != null;
        if (pop[0] != null) { try { pop[0].close(); } catch (Exception ignore) { } }
        waitForAnimationsToFinish(5000);
        out.textAfter = frameText();
        return out;
    }
}
