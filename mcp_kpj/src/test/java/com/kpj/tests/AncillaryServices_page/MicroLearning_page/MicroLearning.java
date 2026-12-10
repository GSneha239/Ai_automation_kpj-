package com.kpj.tests.AncillaryServices_page.MicroLearning_page;

import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Ancillary Services &gt; <b>MicroLearning</b> - automated checks for the 18 scenarios of
 * {@code AS_MicroLearning_FT1_Test_Case_Script.docx}. Independent of every other Ancillary Services screen.
 *
 * <p>One JUnit {@code @Test} per scenario, named by what it checks. The original test case IDs live only in the comments below and
 * in the report (each row starts with its ID; the Test Summary lists the full ID mapping). The "expected" text of every row is the
 * script's expected result, word for word.</p>
 *
 * <pre>
 *   AS_FT1_UI_0001 verifyScreenTitleAndLayout                 AS_FT1_UI_0010 verifyEmptySearchAndSpecialCharacterInput
 *   AS_FT1_UI_0002 verifyFieldLabelsTypesAndMandatoryMarkers  AS_FT1_UI_0011 verifyEnterGroupOpensCourseList
 *   AS_FT1_UI_0003 verifyDefaultValuesAndGroupList            AS_FT1_UI_0012 verifyCourseListLayout
 *   AS_FT1_UI_0004 verifyAncillaryServicesMenuNavigation      AS_FT1_UI_0013 verifySearchCoursesFiltersCourses
 *   AS_FT1_UI_0005 verifyOpenInNewTabOpensSancy101            AS_FT1_UI_0014 verifyBackReturnsToGroupListWithoutReload
 *   AS_FT1_UI_0006 verifyGroupCardsLayoutAndScrolling         AS_FT1_UI_0015 verifyEnterCourseOpensCourse            (opt-in)
 *   AS_FT1_UI_0007 verifySearchGroupPartialMatch              AS_FT1_UI_0016 verifyDownloadYourCertificate           (opt-in)
 *   AS_FT1_UI_0008 verifySearchGroupIsCaseInsensitive         AS_FT1_UI_0017 verifyBrowseGroupsAndCoursesEndToEnd
 *   AS_FT1_UI_0009 verifySearchGroupNoMatch                   AS_FT1_UI_0018 verifyScreenSurvivesSancy101Outage
 * </pre>
 *
 * <p><b>Safety.</b> The framework's write guard is installed before login and proven before the screen is touched. Two scenarios are
 * BLOCKED unless the run opts in, because they act on the live external SANCY101 platform:</p>
 * <ul>
 *   <li>Enter Course (0015) may enrol the user: {@code -Ddevhis.microlearning.allowEnrollment=true}.</li>
 *   <li>Download Your Certificate (0016) posts an e-mail address and may download a file:
 *       {@code -Ddevhis.microlearning.allowCertificateDownload=true} plus {@code -Ddevhis.microlearning.certificateEmail=} (a user who has
 *       completed a course) and {@code -Ddevhis.microlearning.noCertificateEmail=} (a user who has completed none).</li>
 * </ul>
 * <p>Without them the SANCY101 route in {@link com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning#installGuards()} also refuses those requests in the browser.</p>
 *
 * <p>Report: {@code test-output/reports/AncillaryServices_MicroLearning.html} (PASS / FAIL / BLOCKED / SKIPPED, screenshot per row,
 * console errors, failed network requests, Known Defects section).</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.MicroLearning_page.MicroLearning" -Ddevhis.postrun=off
 * </pre>
 */
public class MicroLearning extends ReadOnlyScenarioTestBase<com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning> {

    private static final List<String> DEFAULT_GROUPS = List.of("IDEAS", "cliniSENSE", "Micro-Learning", "IDEAS (Thai)");
    private static final List<String> COURSE_TITLES = List.of("Laboratory", "Doctor", "Radiology", "Pharmacy");
    private static final String GROUP = System.getProperty("devhis.microlearning.group", "cliniSENSE");
    private static final String GROUP_QUERY = System.getProperty("devhis.microlearning.groupQuery", "clini");
    private static final String COURSE_QUERY = System.getProperty("devhis.microlearning.course", "Pharmacy");
    private static final Pattern PAGE_ERROR = Pattern.compile(
            "(?i)(fatal error|warning:|notice:|exception|stack trace|sql syntax|internal server error|server error in)");

    /** Result of the automated check behind the Known Defects row (FAIL = reproduced in this run, PASS = not reproduced). */
    private String boxClearedStatus = "NOT RUN";
    private final List<String> mapping = new ArrayList<>();
    private final List<String> blockedScenarios = new ArrayList<>();

    public MicroLearning() {
        super("AncillaryServices_MicroLearning");
        useTemplateReport("Ancillary Services > MicroLearning");
        addKnownDefect("Search Group textbox clears after filtering while the filtered results remain",
                "Observed manually on DevHIS (10/12/2026): after typing 'clini' and clicking Search, the Search Group textbox is emptied "
                        + "but only the cliniSENSE card stays listed. The search is a form POST that reloads the SANCY101 frame, which is the "
                        + "likely reason; whether this is intended is not confirmed.",
                "Search Group partial match (clini): reads the textbox value after the filter has been applied",
                () -> boxClearedStatus);
    }

    @Override protected com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning createScreen(Page page) { return new com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning(page); }
    @Override protected String reportTitle() { return "Ancillary Services - MicroLearning"; }
    @Override protected String reportModule() { return "Ancillary Services > MicroLearning"; }
    @Override protected String reportNote() {
        return "Automation of AS_MicroLearning_FT1_Test_Case_Script.docx (18 scenarios). The screen embeds the external SANCY101 site in an iframe, "
                + "so its controls are driven through a Playwright FrameLocator. nHIS write calls are aborted in the browser; Enter Course and "
                + "Download Your Certificate are BLOCKED unless explicitly enabled by system property.";
    }
    @Override protected String readOnlyNote() {
        return "READ-ONLY - nHIS write calls aborted in the browser; Enter Course / Download Your Certificate BLOCKED unless opted in "
                + "(allowEnrollment=" + com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.enrollmentAllowed() + ", allowCertificateDownload=" + com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.certificateDownloadAllowed() + ")";
    }
    @Override protected String dataSummary() {
        return "SANCY101 group '" + GROUP + "' (search '" + GROUP_QUERY + "'), course search '" + COURSE_QUERY + "'";
    }

    // ---- plumbing -------------------------------------------------------------------------------

    /** Numbered expected result exactly as written in the test case script. */
    private static String exp(String... items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.length; i++) sb.append(i == 0 ? "" : " ").append(i + 1).append(". ").append(items[i]);
        return sb.toString();
    }

    /** One scenario, with the original test case ID in the row and the console / network evidence appended to a non-PASS result. */
    private void tc(String id, String name, String steps, String expected, Check c) {
        mapping.add(id + " = " + name);
        scenario(name, "[" + id + "] " + steps, expected, () -> {
            int console = screen.consoleErrors.size(), api = screen.apiFailures.size(), sancy = screen.sancyRequestFailures.size();
            String[] r = c.run();
            if (!"PASS".equals(r[0])) r[1] += evidence(console, api, sancy);
            return r;
        });
    }

    private String evidence(int console, int api, int sancy) {
        List<String> ce = new ArrayList<>(screen.consoleErrors.subList(Math.min(console, screen.consoleErrors.size()), screen.consoleErrors.size()));
        List<String> af = new ArrayList<>(screen.apiFailures.subList(Math.min(api, screen.apiFailures.size()), screen.apiFailures.size()));
        List<String> sf = new ArrayList<>(screen.sancyRequestFailures.subList(Math.min(sancy, screen.sancyRequestFailures.size()), screen.sancyRequestFailures.size()));
        return " | console errors " + (ce.isEmpty() ? "none" : ce) + " | failed HTTP responses " + (af.isEmpty() ? "none" : af)
                + " | failed SANCY101 requests " + (sf.isEmpty() ? "none" : sf);
    }

    /** A scenario the safety rules do not allow to run: recorded BLOCKED and aborted, never executed. */
    private void blocked(String id, String name, String steps, String expected, String why) {
        mapping.add(id + " = " + name);
        String actual = "BLOCKED - " + why + " | nothing was executed";
        step(page, name, "Steps: [" + id + "] " + steps, expected, actual, "BLOCKED");
        blockedScenarios.add(id + " " + name + " (" + why + ")");
        Assumptions.assumeTrue(false, actual);
    }

    private String[] fresh() {
        return screen.reopen() ? null : automationFailure("Ancillary Services > MicroLearning did not open (at " + page.url() + ")");
    }

    /** Fresh MicroLearning screen with the SANCY101 group list loaded and its card animations finished; null = ready. */
    private String[] freshGroupList() {
        String[] notOpen = fresh();
        if (notOpen != null) return notOpen;
        if (!screen.waitForSancyReady(45000)) {
            return defect("The SANCY101 site did not load inside the MicroLearning frame (frame URL '" + screen.sancyFrameUrl()
                    + "', failed SANCY101 requests " + screen.sancyRequestFailures + ")");
        }
        return null;
    }

    /** Fresh screen with the course list of {@link #GROUP} open; null = ready. */
    private String[] freshCourseList() {
        String[] notReady = freshGroupList();
        if (notReady != null) return notReady;
        if (!screen.enterGroup(GROUP)) {
            return automationFailure("Could not enter the '" + GROUP + "' group (groups " + screen.groupNames() + ", frame '" + screen.sancyFrameUrl() + "')");
        }
        return null;
    }

    private static String str(Map<String, Object> m, String k) { Object v = m.get(k); return v == null ? "" : v.toString(); }
    private static boolean bool(Map<String, Object> m, String k) { return Boolean.TRUE.equals(m.get(k)); }
    private static double num(Map<String, Map<String, Number>> m, String el, String k) {
        Map<String, Number> e = m.get(el);
        return e == null || e.get(k) == null ? Double.NaN : e.get(k).doubleValue();
    }
    private static String hostOf(String url) {
        try { String h = URI.create(url).getHost(); return h == null ? "" : h.toLowerCase(Locale.ROOT); } catch (Exception e) { return ""; }
    }
    private String frameError() {
        java.util.regex.Matcher m = PAGE_ERROR.matcher(screen.frameText());
        return m.find() ? m.group() : "";
    }
    private String hostError() {
        String e = reportPageError(page);
        List<String> a = screen.alerts();
        return (e == null ? "" : e) + (a.isEmpty() ? "" : " nHIS message " + a);
    }
    private static boolean isEnrolmentCount(String s) { return s != null && s.matches(".*\\d+.*"); }

    // ================================================================================================
    // Screen & menu
    // ================================================================================================

    // AS_FT1_UI_0001 - FT-01 Screen Title & Layout
    @Test @Order(1) @DisplayName("Verify MicroLearning Screen Title and Layout")
    void verifyScreenTitleAndLayout() {
        tc("AS_FT1_UI_0001", "Verify MicroLearning Screen Title and Layout",
                "Log in to nHIS; Back Office menu > Ancillary Services > MicroLearning; wait for the group list to load; observe the screen title, embedded section and buttons",
                exp("Screen title \"MICROLEARNING\" is displayed in the page header strip.",
                        "The SANCY101 learning site is displayed inside the screen frame, filling the page width.",
                        "[Open in New Tab] button is displayed at the top right above the embedded site.",
                        "The embedded site shows the SANCY101 banner, a Search Group field with a [Search] button and the group cards.",
                        "Layout is stable with no overlapping components."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    String header = screen.headerText();
                    Map<String, Map<String, Number>> r = screen.hostRects();
                    String src = screen.hostIframeSrc();
                    boolean titleOk = header.toUpperCase(Locale.ROOT).contains("MICROLEARNING");
                    boolean framed = screen.hostIframeVisible() && src.startsWith("https://www.sancy101.com") && screen.sancyFrameUrl().contains("sancy101.com");
                    double ratio = num(r, "iframe", "w") / num(r, "main", "w");
                    boolean btn = screen.openInNewTabVisible() && screen.openInNewTabText().equalsIgnoreCase("Open in New Tab");
                    boolean topRight = btn && num(r, "button", "r") >= num(r, "iframe", "l") + num(r, "iframe", "w") / 2 && num(r, "button", "b") <= num(r, "iframe", "t") + 2;
                    boolean banner = screen.bannerShown();
                    boolean box = screen.searchBoxValue() != null && "SEARCH".equalsIgnoreCase(screen.searchButtonText());
                    int groups = screen.groupNames().size();
                    int overlaps = screen.cardOverlap().get("overlaps").intValue();
                    String seen = "Header '" + header + "'; iframe src '" + src + "', width " + Math.round(ratio * 100) + "% of the page; Open in New Tab '" + screen.openInNewTabText()
                            + "' (top right " + topRight + "); banner " + banner + "; Search Group box + SEARCH " + box + "; " + groups + " group cards; card overlaps " + overlaps;
                    List<String> wrong = new ArrayList<>();
                    if (!titleOk) wrong.add("screen title is not MICROLEARNING");
                    if (!framed) wrong.add("SANCY101 is not shown inside the frame");
                    if (!(ratio >= 0.95)) wrong.add("frame does not fill the page width");
                    if (!btn) wrong.add("Open in New Tab button missing");
                    else if (!topRight) wrong.add("Open in New Tab is not at the top right above the site");
                    if (!banner) wrong.add("SANCY101 banner missing");
                    if (!box) wrong.add("Search Group field / SEARCH button missing");
                    if (groups == 0) wrong.add("no group cards");
                    if (overlaps > 0) wrong.add("group cards overlap");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0002 - FT-02 Field Label, Type & Mandatory
    @Test @Order(2) @DisplayName("Verify Field Labels, Types and Mandatory Markers")
    void verifyFieldLabelsTypesAndMandatoryMarkers() {
        tc("AS_FT1_UI_0002", "Verify Field Labels, Types and Mandatory Markers",
                "Open Ancillary Services > MicroLearning; observe and verify every field label, type and mandatory icon in the screen",
                exp("Search Group = Textbox (Non-mandatory)", "Search = Button", "Open in New Tab = Button", "ENTER (on each group card) = Button",
                        "No field on the screen shows a mandatory (*) icon."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    String type = String.valueOf(screen.sancy().locator(com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.SEARCH_INPUT).first().getAttribute("type"));
                    String placeholder = screen.searchPlaceholder();
                    String searchType = String.valueOf(screen.sancy().locator(com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.SEARCH_SUBMIT).first().getAttribute("type"));
                    String hostBtn = String.valueOf(page.locator(com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.OPEN_IN_NEW_TAB).first().getAttribute("type"));
                    List<Map<String, Object>> cards = screen.groupCards();
                    long enterButtons = cards.stream().filter(c -> str(c, "enter").equalsIgnoreCase("Enter") && bool(c, "enterVisible")).count();
                    int formMarkers = screen.searchFormMandatoryMarkers(), hostMarkers = screen.hostMandatoryMarkers();
                    String seen = "Search Group = " + type + " box, placeholder '" + placeholder + "', mandatory markers in its form " + formMarkers + "; Search = " + searchType
                            + " '" + screen.searchButtonText() + "'; Open in New Tab = " + hostBtn + " '" + screen.openInNewTabText() + "'; ENTER buttons " + enterButtons + " of "
                            + cards.size() + " cards; mandatory markers in the nHIS area " + hostMarkers
                            + "; (observation: the footer e-mail box of Download Your Certificate has the HTML required attribute but no (*) icon)";
                    List<String> wrong = new ArrayList<>();
                    if (!"text".equalsIgnoreCase(type) || !"Search Group".equals(placeholder)) wrong.add("Search Group is not a textbox labelled 'Search Group'");
                    if (formMarkers != 0) wrong.add("Search Group shows a mandatory marker");
                    if (!"submit".equalsIgnoreCase(searchType)) wrong.add("Search is not a button");
                    if (!"button".equalsIgnoreCase(hostBtn) || !screen.openInNewTabText().equalsIgnoreCase("Open in New Tab")) wrong.add("Open in New Tab is not a button");
                    if (cards.isEmpty() || enterButtons != cards.size()) wrong.add("not every group card has an ENTER button");
                    if (hostMarkers > 0) wrong.add("a mandatory marker is shown in the nHIS area");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0003 - FT-03 Default & Dropdown
    @Test @Order(3) @DisplayName("Verify Default Values and Group List")
    void verifyDefaultValuesAndGroupList() {
        tc("AS_FT1_UI_0003", "Verify Default Values and Group List",
                "Open Ancillary Services > MicroLearning; observe and verify all default and dropdown values in the screen",
                exp("Search Group textbox is empty and shows the placeholder text \"Search Group\".",
                        "All available groups are listed by default (IDEAS, cliniSENSE, Micro-Learning, IDEAS (Thai) and any further groups).",
                        "The screen has no dropdown field."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    String value = screen.searchBoxValue(), placeholder = screen.searchPlaceholder();
                    List<String> groups = screen.groupNames();
                    List<String> missing = new ArrayList<>(DEFAULT_GROUPS);
                    missing.removeAll(groups);
                    int selects = screen.frameSelectCount(), hostSelects = screen.hostSelectCount();
                    String seen = "Search Group value '" + (value == null ? "?" : value) + "', placeholder '" + placeholder + "'; groups " + groups + "; dropdowns in the site " + selects
                            + ", in nHIS " + hostSelects;
                    List<String> wrong = new ArrayList<>();
                    if (value == null || !value.isEmpty()) wrong.add("Search Group is not empty");
                    if (!"Search Group".equals(placeholder)) wrong.add("placeholder is not 'Search Group'");
                    if (!missing.isEmpty()) wrong.add("groups missing " + missing);
                    if (selects != 0 || hostSelects != 0) wrong.add("a dropdown is present");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0004 - FT-05 Menu Access
    @Test @Order(4) @DisplayName("Verify Ancillary Services Menu Navigation")
    void verifyAncillaryServicesMenuNavigation() {
        tc("AS_FT1_UI_0004", "Verify Ancillary Services Menu Navigation",
                "Log in to nHIS; Back Office menu > expand Ancillary Services; observe the sub-menu list; click MicroLearning",
                exp("MicroLearning is listed under Ancillary Services.", "The MicroLearning screen opens and no error message is displayed.",
                        "No browser console error is raised on opening the screen."),
                () -> {
                    screen.goHome();
                    boolean expanded = screen.expandAncillaryMenu();
                    boolean listed = screen.menuEntryUnderAncillary();
                    if (!expanded || !listed) return defect("Ancillary Services expanded " + expanded + "; MicroLearning listed directly under it " + listed);
                    int console = screen.consoleErrors.size(), api = screen.apiFailures.size();
                    screen.clearCaptured();
                    boolean opened = screen.open();
                    if (!opened) return defect("Clicking MicroLearning did not open the screen (at " + page.url() + ")");
                    boolean framed = screen.waitForSancyReady(45000);
                    String error = hostError();
                    List<String> newConsole = new ArrayList<>(screen.consoleErrors.subList(console, screen.consoleErrors.size()));
                    List<String> newApi = new ArrayList<>(screen.apiFailures.subList(api, screen.apiFailures.size()));
                    String seen = "Listed under Ancillary Services; opened " + page.url() + " (header '" + screen.headerText() + "'); SANCY101 loaded " + framed
                            + "; error '" + error + "'; console errors " + newConsole + "; failed HTTP responses " + newApi;
                    List<String> wrong = new ArrayList<>();
                    if (!error.isBlank()) wrong.add("an error message is displayed");
                    if (!newConsole.isEmpty()) wrong.add("console errors were raised");
                    if (!framed) wrong.add("the SANCY101 frame did not load");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0005 - FT-05 Open in New Tab
    @Test @Order(5) @DisplayName("Verify Open in New Tab Opens SANCY101")
    void verifyOpenInNewTabOpensSancy101() {
        tc("AS_FT1_UI_0005", "Verify Open in New Tab Opens SANCY101",
                "Open Ancillary Services > MicroLearning; wait for the group list; click [Open in New Tab] and wait for the browser's popup event",
                exp("A new browser tab opens with the SANCY101 site (www.sancy101.com).", "The nHIS MicroLearning screen remains open in the original tab, unchanged."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    String marker = screen.stampHost(), urlBefore = page.url();
                    List<String> namesBefore = screen.groupNames();
                    int tabsBefore = page.context().pages().size();
                    Page popup = null;
                    try {
                        try {
                            popup = screen.openInNewTab();
                        } catch (RuntimeException e) {
                            return defect("Clicking Open in New Tab raised no popup event within the timeout (tabs " + tabsBefore + " -> " + page.context().pages().size() + ")");
                        }
                        try {
                            popup.waitForURL(Pattern.compile("sancy101\\.com"), new Page.WaitForURLOptions().setTimeout(20000));
                        } catch (RuntimeException ignore) { /* judged below from the URL */ }
                        String popupUrl = popup.url(), host = hostOf(popupUrl);
                        boolean domainOk = host.equals("sancy101.com") || host.endsWith(".sancy101.com");
                        int tabsAfter = page.context().pages().size();
                        boolean originalOk = !page.isClosed() && page.url().equals(urlBefore) && screen.hostIframeVisible() && screen.hostMarkerIntact(marker)
                                && screen.groupNames().equals(namesBefore);
                        String seen = "Popup opened at '" + popupUrl + "' (title '" + popup.title() + "'); tabs " + tabsBefore + " -> " + tabsAfter + "; original tab still " + page.url()
                                + ", screen unchanged " + originalOk;
                        List<String> wrong = new ArrayList<>();
                        if (!domainOk) wrong.add("the new tab is not on the SANCY101 domain");
                        if (tabsAfter != tabsBefore + 1) wrong.add("the tab count did not increase by one");
                        if (!originalOk) wrong.add("the nHIS MicroLearning screen changed or was reloaded");
                        return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                    } finally {
                        if (popup != null) { try { popup.close(); } catch (Exception ignore) { } }
                    }
                });
    }

    // ================================================================================================
    // Group list (inside the SANCY101 iframe)
    // ================================================================================================

    // AS_FT1_UI_0006 - FT-01 Group list layout
    @Test @Order(6) @DisplayName("Verify Group Cards Layout and Scrolling")
    void verifyGroupCardsLayoutAndScrolling() {
        tc("AS_FT1_UI_0006", "Verify Group Cards Layout and Scrolling",
                "Open Ancillary Services > MicroLearning; wait for the cards to finish animating; observe the group cards; scroll the embedded page to the bottom",
                exp("Each group is shown as a card with a thumbnail image, the group name and an [ENTER] button.",
                        "Cards are arranged in rows and the page scrolls to show further groups.", "Layout is stable with no overlapping components."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    List<Map<String, Object>> cards = screen.groupCards();
                    List<String> broken = new ArrayList<>();
                    for (Map<String, Object> c : cards) {
                        if (str(c, "name").isBlank() || !bool(c, "hasImg") || !bool(c, "imgLoaded") || !str(c, "enter").equalsIgnoreCase("Enter") || !bool(c, "enterVisible"))
                            broken.add(str(c, "name").isBlank() ? "(no name)" : str(c, "name"));
                    }
                    Set<String> tops = cards.stream().map(c -> str(c, "top")).collect(Collectors.toCollection(LinkedHashSet::new));
                    boolean rows = cards.size() > 1 && tops.size() < cards.size();
                    Map<String, Number> overlap = screen.cardOverlap();
                    Map<String, Number> metrics = screen.frameScrollMetrics();
                    boolean scrollable = metrics.get("scrollHeight").intValue() > metrics.get("clientHeight").intValue() + 2;
                    String scrolled = "content fits the frame without scrolling (scrollHeight " + metrics.get("scrollHeight") + " <= " + metrics.get("clientHeight") + ")";
                    boolean reachesEnd = true;
                    if (scrollable) {
                        Map<String, Number> b = screen.scrollFrameToBottom();
                        reachesEnd = b.get("scrollY").intValue() > 0 && b.get("lastCardBottom").intValue() > 0 && b.get("lastCardBottom").intValue() <= b.get("innerHeight").intValue() + 2;
                        scrolled = "scrolled to " + b.get("scrollY") + " px; last card bottom " + b.get("lastCardBottom") + " / viewport " + b.get("innerHeight");
                        screen.scrollFrameToTop();
                    }
                    String seen = cards.size() + " cards " + screen.groupNames() + " in " + tops.size() + " row(s); cards with a problem " + broken + "; overlaps " + overlap.get("overlaps")
                            + ", horizontal overflow " + overlap.get("horizontalOverflow") + " px; " + scrolled;
                    List<String> wrong = new ArrayList<>();
                    if (cards.isEmpty()) wrong.add("no group cards");
                    if (!broken.isEmpty()) wrong.add("cards without image / name / ENTER button: " + broken);
                    if (!rows) wrong.add("cards are not arranged in rows");
                    if (overlap.get("overlaps").intValue() > 0) wrong.add("cards overlap");
                    if (!reachesEnd) wrong.add("the last group card cannot be scrolled into view");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0007 - FT-04 Search Group (partial match)
    @Test @Order(7) @DisplayName("Verify Search Group Partial Match")
    void verifySearchGroupPartialMatch() {
        tc("AS_FT1_UI_0007", "Verify Search Group Partial Match",
                "Open Ancillary Services > MicroLearning; type '" + GROUP_QUERY + "' in the Search Group textbox; click [Search]",
                exp("Only the cliniSENSE group card is displayed.", "The other group cards are removed from the list.", "No error message is displayed."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    List<String> before = screen.groupNames();
                    screen.search(GROUP_QUERY);
                    List<String> names = screen.groupNames();
                    String box = screen.searchBoxValue();
                    // the observation behind the Known Defects row: results stay filtered, but is the textbox still holding the text?
                    if (names.size() == 1 && before.size() > 1) boxClearedStatus = (box == null || box.isEmpty()) ? "FAIL" : "PASS";
                    String error = frameError() + hostError();
                    String seen = "Groups before " + before + "; after searching '" + GROUP_QUERY + "' " + names + "; Search Group textbox now '" + (box == null ? "?" : box)
                            + "' (textbox emptied while the results stay filtered - see Known Defects)";
                    List<String> wrong = new ArrayList<>();
                    if (!names.equals(List.of("cliniSENSE"))) wrong.add("the list is not exactly [cliniSENSE]");
                    if (names.size() >= before.size() && before.size() > 1) wrong.add("other cards were not removed");
                    if (!error.isBlank()) wrong.add("an error is displayed: " + error);
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0008 - FT-04 Search Group (case insensitive)
    @Test @Order(8) @DisplayName("Verify Search Group Is Case Insensitive")
    void verifySearchGroupIsCaseInsensitive() {
        tc("AS_FT1_UI_0008", "Verify Search Group Is Case Insensitive",
                "Open Ancillary Services > MicroLearning; search '" + GROUP_QUERY + "' and note the result; search '" + GROUP_QUERY.toUpperCase(Locale.ROOT) + "'",
                exp("The cliniSENSE group card is displayed, the same as the lower-case search."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    screen.search(GROUP_QUERY);
                    List<String> lower = screen.groupNames();
                    screen.search(GROUP_QUERY.toUpperCase(Locale.ROOT));
                    List<String> upper = screen.groupNames();
                    String seen = "'" + GROUP_QUERY + "' -> " + lower + "; '" + GROUP_QUERY.toUpperCase(Locale.ROOT) + "' -> " + upper;
                    if (!upper.equals(List.of("cliniSENSE"))) return defect("upper-case search does not show the cliniSENSE card | " + seen);
                    if (!upper.equals(lower)) return defect("upper-case and lower-case searches differ | " + seen);
                    return passed(seen);
                });
    }

    // AS_FT1_UI_0009 - FT-04 Search Group (no match)
    @Test @Order(9) @DisplayName("Verify Search Group No Match")
    void verifySearchGroupNoMatch() {
        tc("AS_FT1_UI_0009", "Verify Search Group No Match",
                "Open Ancillary Services > MicroLearning; type zzzz in the Search Group textbox; click [Search]",
                exp("No group card is displayed.", "No error message or broken layout is shown."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    screen.search("zzzz");
                    List<String> names = screen.groupNames();
                    String error = frameError() + hostError();
                    boolean intact = screen.bannerShown() && screen.searchBoxValue() != null && screen.certificateFooterShown() && screen.hostIframeVisible();
                    String seen = "Cards after 'zzzz': " + names + "; error '" + error + "'; banner, search form and footer still shown " + intact;
                    List<String> wrong = new ArrayList<>();
                    if (!names.isEmpty()) wrong.add("group cards are displayed");
                    if (!error.isBlank()) wrong.add("an error is displayed");
                    if (!intact) wrong.add("the layout is broken");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0010 - FT-04 Search Group (empty, special characters, long input)
    @Test @Order(10) @DisplayName("Verify Empty Search and Special Character Input")
    void verifyEmptySearchAndSpecialCharacterInput() {
        tc("AS_FT1_UI_0010", "Verify Empty Search and Special Character Input",
                "Open Ancillary Services > MicroLearning; search '" + GROUP_QUERY + "', clear the textbox and click [Search]; then search <script>alert(1)</script>, %, and a 600 character string",
                exp("Searching with an empty textbox restores the full group list.",
                        "Special characters are treated as plain text: no script runs, no error is shown and no group card matches."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    List<String> all = screen.groupNames();
                    List<String> wrong = new ArrayList<>(), seen = new ArrayList<>();

                    screen.search(GROUP_QUERY);
                    List<String> filtered = screen.groupNames();
                    screen.search("");
                    List<String> restored = screen.groupNames();
                    seen.add("empty search: filtered " + filtered + " -> " + restored);
                    if (!restored.equals(all)) wrong.add("an empty search does not restore the full list (" + restored + " vs " + all + ")");

                    String script = "<script>alert(1)</script>";
                    int dialogsBefore = screen.dialogs.size();
                    screen.search(script);
                    List<String> scriptCards = screen.groupNames();
                    boolean echoed = screen.frameHtml().contains(script);
                    int ran = screen.dialogs.size() - dialogsBefore;
                    String scriptError = frameError();
                    seen.add("script text: cards " + scriptCards + ", dialogs raised " + ran + ", echoed unescaped " + echoed + ", error '" + scriptError + "'");
                    if (ran > 0) wrong.add("script-like input executed (" + screen.dialogs + ")");
                    if (echoed) wrong.add("script-like input is echoed back unescaped");
                    if (!scriptCards.isEmpty()) wrong.add("script-like input matched " + scriptCards);
                    if (!scriptError.isBlank()) wrong.add("script-like input shows an error: " + scriptError);

                    screen.search("%");
                    List<String> percent = screen.groupNames();
                    seen.add("'%': cards " + percent);
                    if (!percent.isEmpty()) wrong.add("'%' matched " + percent.size() + " group(s) " + percent + " - treated as a wildcard, not as plain text");

                    String longText = "a".repeat(600);
                    screen.search(longText);
                    List<String> longCards = screen.groupNames();
                    String longError = frameError() + hostError();
                    boolean intact = screen.bannerShown() && screen.searchBoxValue() != null && screen.certificateFooterShown();
                    seen.add("600 characters: cards " + longCards + ", error '" + longError + "', layout intact " + intact);
                    if (!longCards.isEmpty()) wrong.add("the 600 character input matched " + longCards);
                    if (!longError.isBlank() || !intact) wrong.add("the 600 character input breaks the page");

                    String all2 = String.join(" | ", seen);
                    return wrong.isEmpty() ? passed(all2) : defect(String.join("; ", wrong) + " | " + all2);
                });
    }

    // AS_FT1_UI_0011 - FT-05 Enter group
    @Test @Order(11) @DisplayName("Verify Enter Group Opens Course List")
    void verifyEnterGroupOpensCourseList() {
        tc("AS_FT1_UI_0011", "Verify Enter Group Opens Course List",
                "Open Ancillary Services > MicroLearning; click [ENTER] on the " + GROUP + " card",
                exp("The Course List of the cliniSENSE group opens inside the same screen.",
                        "A [Back] button and a Search Courses textbox with a [Search] button are displayed.",
                        "Course cards for cliniSENSE (e.g. Laboratory, Doctor, Radiology and Pharmacy modules) are displayed."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    String hashBefore = page.url();
                    boolean entered = screen.enterGroup(GROUP);
                    if (!entered) return defect("[ENTER] on '" + GROUP + "' did not open a course list (frame '" + screen.sancyFrameUrl() + "')");
                    List<Map<String, Object>> courses = screen.courseCards();
                    String titles = courses.stream().map(c -> str(c, "title")).collect(Collectors.joining("; "));
                    List<String> missing = new ArrayList<>();
                    for (String t : COURSE_TITLES) if (courses.stream().noneMatch(c -> str(c, "title").toLowerCase(Locale.ROOT).contains(t.toLowerCase(Locale.ROOT)))) missing.add(t);
                    boolean sameScreen = page.url().equals(hashBefore) && screen.hostIframeVisible();
                    boolean backOk = screen.backLinkVisible();
                    String ph = screen.searchPlaceholder(), btn = screen.searchButtonText();
                    String seen = "Frame now '" + screen.sancyFrameUrl() + "'; nHIS stays on " + page.url() + "; Back " + backOk + "; Search Courses box '" + ph + "' + button '" + btn
                            + "'; " + courses.size() + " course cards: " + titles;
                    List<String> wrong = new ArrayList<>();
                    if (!sameScreen) wrong.add("the course list did not open inside the same screen");
                    if (!backOk) wrong.add("Back button missing");
                    if (!"Search Courses".equals(ph) || !"SEARCH".equalsIgnoreCase(btn)) wrong.add("Search Courses textbox / Search button missing");
                    if (courses.isEmpty()) wrong.add("no course cards");
                    if (!missing.isEmpty()) wrong.add("courses missing " + missing);
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // ================================================================================================
    // Course list
    // ================================================================================================

    // AS_FT1_UI_0012 - FT-01 Course list layout
    @Test @Order(12) @DisplayName("Verify Course List Layout")
    void verifyCourseListLayout() {
        tc("AS_FT1_UI_0012", "Verify Course List Layout",
                "Open Ancillary Services > MicroLearning; click [ENTER] on the " + GROUP + " card; wait for the course cards to finish animating; observe the course cards and the footer",
                exp("Each course card shows a thumbnail with the course title, the enrolment count, a CONTENT tag, a price label (e.g. FREE) and an [ENTER] button.",
                        "Search Courses textbox, [Search] button and [Back] button are displayed above the cards.",
                        "A footer section with [Download Your Certificate] is displayed at the bottom of the page.",
                        "Layout is stable with no overlapping components once the cards have loaded."),
                () -> {
                    String[] notReady = freshCourseList();
                    if (notReady != null) return notReady;
                    List<Map<String, Object>> courses = screen.courseCards();
                    List<String> broken = new ArrayList<>();
                    for (Map<String, Object> c : courses) {
                        List<String> miss = new ArrayList<>();
                        if (!bool(c, "hasImg") || !bool(c, "imgLoaded")) miss.add("thumbnail");
                        if (str(c, "title").isBlank()) miss.add("title");
                        if (!isEnrolmentCount(str(c, "enrolment"))) miss.add("enrolment count");
                        if (!str(c, "content").equalsIgnoreCase("Content")) miss.add("CONTENT tag");
                        if (str(c, "price").isBlank()) miss.add("price label");
                        if (!str(c, "enter").equalsIgnoreCase("Enter") || !bool(c, "enterVisible")) miss.add("ENTER button");
                        if (!miss.isEmpty()) broken.add("course " + str(c, "num") + " lacks " + miss);
                    }
                    String ph = screen.searchPlaceholder(), btn = screen.searchButtonText();
                    boolean backOk = screen.backLinkVisible(), footer = screen.certificateFooterShown();
                    Map<String, Number> overlap = screen.cardOverlap();
                    String sample = courses.isEmpty() ? "none" : "e.g. course " + str(courses.get(0), "num") + ": enrolment '" + str(courses.get(0), "enrolment") + "', tag '"
                            + str(courses.get(0), "content") + "', price '" + str(courses.get(0), "price") + "'";
                    String seen = courses.size() + " course cards (" + sample + "); cards with a problem " + broken + "; Search Courses '" + ph + "' + '" + btn + "', Back " + backOk
                            + "; footer Download Your Certificate " + footer + "; overlaps " + overlap.get("overlaps")
                            + "; (observation: the course title is part of the thumbnail picture, alt text '" + (courses.isEmpty() ? "" : str(courses.get(0), "imgAlt"))
                            + "'; the title exists as text only in the hidden Content pop-up)";
                    List<String> wrong = new ArrayList<>();
                    if (courses.isEmpty()) wrong.add("no course cards");
                    if (!broken.isEmpty()) wrong.add("course cards incomplete: " + broken);
                    if (!"Search Courses".equals(ph) || !"SEARCH".equalsIgnoreCase(btn)) wrong.add("Search Courses textbox / Search button missing");
                    if (!backOk) wrong.add("Back button missing");
                    if (!footer) wrong.add("footer with Download Your Certificate missing");
                    if (overlap.get("overlaps").intValue() > 0) wrong.add("course cards overlap");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0013 - FT-04 Search Courses
    @Test @Order(13) @DisplayName("Verify Search Courses Filters Courses")
    void verifySearchCoursesFiltersCourses() {
        tc("AS_FT1_UI_0013", "Verify Search Courses Filters Courses",
                "Open Ancillary Services > MicroLearning; click [ENTER] on the " + GROUP + " card; type " + COURSE_QUERY + " in Search Courses and click [Search]; then type zzzz and click [Search]",
                exp("Only courses whose title matches \"Pharmacy\" are displayed.", "A search with no match shows no course card and no error message."),
                () -> {
                    String[] notReady = freshCourseList();
                    if (notReady != null) return notReady;
                    int total = screen.courseCards().size();
                    screen.search(COURSE_QUERY);
                    List<Map<String, Object>> hits = screen.courseCards();
                    List<String> titles = hits.stream().map(c -> str(c, "title")).collect(Collectors.toList());
                    List<String> offTopic = titles.stream().filter(t -> !t.toLowerCase(Locale.ROOT).contains(COURSE_QUERY.toLowerCase(Locale.ROOT))).collect(Collectors.toList());
                    screen.search("zzzz");
                    List<Map<String, Object>> none = screen.courseCards();
                    String error = frameError() + hostError();
                    boolean intact = screen.courseListShown() && screen.backLinkVisible() && screen.certificateFooterShown();
                    String seen = total + " courses listed; '" + COURSE_QUERY + "' -> " + titles + "; 'zzzz' -> " + none.size() + " cards, error '" + error + "', page intact " + intact;
                    List<String> wrong = new ArrayList<>();
                    if (hits.isEmpty()) wrong.add("'" + COURSE_QUERY + "' found no course");
                    if (hits.size() >= total && total > 1) wrong.add("the course list was not filtered");
                    if (!offTopic.isEmpty()) wrong.add("courses that do not match: " + offTopic);
                    if (!none.isEmpty()) wrong.add("'zzzz' still shows " + none.size() + " course(s)");
                    if (!error.isBlank()) wrong.add("an error is displayed: " + error);
                    if (!intact) wrong.add("the layout is broken after a search with no match");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0014 - FT-05 Back
    @Test @Order(14) @DisplayName("Verify Back Returns To Group List Without Reload")
    void verifyBackReturnsToGroupListWithoutReload() {
        tc("AS_FT1_UI_0014", "Verify Back Returns To Group List Without Reload",
                "Open Ancillary Services > MicroLearning; click [ENTER] on the " + GROUP + " card; click [Back]; check the nHIS page was not reloaded",
                exp("The group list is displayed again with all groups.", "The nHIS screen stays on MicroLearning and is not reloaded or redirected."),
                () -> {
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    List<String> all = screen.groupNames();
                    if (!screen.enterGroup(GROUP)) return automationFailure("Could not enter the '" + GROUP + "' group first (frame '" + screen.sancyFrameUrl() + "')");
                    String marker = screen.stampHost(), urlBefore = page.url();
                    screen.clickBack();
                    List<String> names = screen.groupNames();
                    boolean notReloaded = screen.hostMarkerIntact(marker), sameUrl = page.url().equals(urlBefore) && page.url().endsWith(com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.ROUTE);
                    boolean groupList = !screen.courseListShown() && screen.searchPlaceholder().equals("Search Group");
                    String seen = "After Back: groups " + names + " (before " + all + "); frame '" + screen.sancyFrameUrl() + "'; nHIS page not reloaded " + notReloaded + " (marker kept), URL " + page.url();
                    List<String> wrong = new ArrayList<>();
                    if (!groupList) wrong.add("the group list is not displayed");
                    if (!names.equals(all)) wrong.add("not all groups are listed again");
                    if (!notReloaded) wrong.add("the nHIS page was reloaded");
                    if (!sameUrl) wrong.add("the nHIS screen was redirected");
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0015 - FT-05 Enter Course (OPT-IN: may enrol the user on the live SANCY101 platform)
    @Test @Order(15) @DisplayName("Verify Enter Course Opens Course")
    void verifyEnterCourseOpensCourse() {
        final String id = "AS_FT1_UI_0015", name = "Verify Enter Course Opens Course";
        final String steps = "Open Ancillary Services > MicroLearning; click [ENTER] on the " + GROUP + " card; search " + COURSE_QUERY + "; click [ENTER] on the course card";
        final String expected = exp("The selected course opens and its content is shown.",
                "The course enrolment is recorded for the user in SANCY101 (enrolment count updates as per SANCY101 behaviour).");
        if (!com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.enrollmentAllowed()) {
            blocked(id, name, steps, expected, "opening a course may enrol the user on the live SANCY101 platform; run with -Ddevhis.microlearning.allowEnrollment=true to enable");
            return;
        }
        tc(id, name, steps, expected, () -> {
            String[] notReady = freshCourseList();
            if (notReady != null) return notReady;
            screen.search(COURSE_QUERY);
            List<Map<String, Object>> hits = screen.courseCards();
            if (hits.isEmpty()) return dataMissing("no course matches '" + COURSE_QUERY + "' in group " + GROUP);
            String num = str(hits.get(0), "num"), title = str(hits.get(0), "title"), before = str(hits.get(0), "enrolment");
            String url = screen.enterCourse(num);
            String text = screen.frameText();
            boolean opened = url.contains("entercourse.php"), content = text.length() > 40 && frameError().isBlank();
            // the enrolment count is read again from a fresh course list (informational: the platform decides when it updates)
            String after = "?";
            String[] again = freshCourseList();
            if (again == null) {
                screen.search(COURSE_QUERY);
                for (Map<String, Object> c : screen.courseCards()) if (str(c, "num").equals(num)) after = str(c, "enrolment");
            }
            String seen = "Course " + num + " '" + title + "' opened at '" + url + "' (" + Math.min(text.length(), 9999) + " characters of content); enrolment count before '" + before + "', after '" + after + "'";
            if (!opened) return defect("the course did not open | " + seen);
            if (!content) return defect("the course opened without content | " + seen);
            return passed(seen);
        });
    }

    // AS_FT1_UI_0016 - FT-05 Download Your Certificate (OPT-IN: posts an e-mail address, may download a file)
    @Test @Order(16) @DisplayName("Verify Download Your Certificate")
    void verifyDownloadYourCertificate() {
        final String id = "AS_FT1_UI_0016", name = "Verify Download Your Certificate";
        final String steps = "Open Ancillary Services > MicroLearning; click [ENTER] on the " + GROUP + " card; scroll to the footer; enter the e-mail of a user who has completed a course and click [Search]; repeat with a user who completed none";
        final String expected = exp("A certificate is downloaded or shown for a user who has completed a course.",
                "A user who has completed no course sees a clear message and no empty file is produced.");
        if (!com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.certificateDownloadAllowed()) {
            blocked(id, name, steps, expected, "the certificate lookup posts an e-mail address to the live SANCY101 platform and may download a file; run with -Ddevhis.microlearning.allowCertificateDownload=true to enable");
            return;
        }
        if (com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.certificateEmail().isEmpty() || com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.noCertificateEmail().isEmpty()) {
            blocked(id, name, steps, expected, "allowCertificateDownload is on but the two test e-mails are missing; also set -Ddevhis.microlearning.certificateEmail=<user with a completed course> and -Ddevhis.microlearning.noCertificateEmail=<user with none>");
            return;
        }
        tc(id, name, steps, expected, () -> {
            String[] notReady = freshCourseList();
            if (notReady != null) return notReady;
            if (!screen.certificateFooterShown()) return defect("the Download Your Certificate footer (e-mail box and SEARCH) is not shown");
            com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.CertificateOutcome done = screen.lookupCertificate(com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.certificateEmail());
            boolean shown = done.downloaded || done.popupOpened || (done.reloaded && !done.textAfter.equals(done.textBefore));
            String first = "completed-course user: download " + done.downloaded + (done.downloaded ? " '" + done.fileName + "'" : "") + ", new tab " + done.popupOpened
                    + ", page reloaded " + done.reloaded + ", page text changed " + !done.textAfter.equals(done.textBefore);
            String[] again = freshCourseList();
            if (again != null) return again;
            com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.CertificateOutcome none = screen.lookupCertificate(com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.noCertificateEmail());
            boolean message = none.reloaded && !none.textAfter.equals(none.textBefore);
            String second = "no-course user: download " + none.downloaded + ", new tab " + none.popupOpened + ", message shown " + message + " (page text now: '"
                    + (none.textAfter.length() > 160 ? none.textAfter.substring(0, 160) + "..." : none.textAfter) + "')";
            List<String> wrong = new ArrayList<>();
            if (!shown) wrong.add("no certificate was downloaded or shown for the completed-course user");
            if (none.downloaded) wrong.add("a file was produced for the user who completed no course");
            if (!message) wrong.add("no clear message for the user who completed no course");
            return wrong.isEmpty() ? passed(first + " | " + second) : defect(String.join("; ", wrong) + " | " + first + " | " + second);
        });
    }

    // ================================================================================================
    // End-to-end
    // ================================================================================================

    // AS_FT1_UI_0017 - FT-05 End-to-end happy path
    @Test @Order(17) @DisplayName("Verify Browse Groups and Courses End To End")
    void verifyBrowseGroupsAndCoursesEndToEnd() {
        tc("AS_FT1_UI_0017", "Verify Browse Groups and Courses End To End",
                "Log in; Ancillary Services > MicroLearning; search " + GROUP_QUERY + " in Search Group; [ENTER] on " + GROUP + "; search " + COURSE_QUERY + " in Search Courses; [Back]; clear Search Group and [Search]",
                exp("The group list, filtered list, course list, filtered course list and full group list are displayed in order.",
                        "Each step completes without a browser console error or a nHIS error message.",
                        "The nHIS session remains active throughout (user is not logged out)."),
                () -> {
                    int console = screen.consoleErrors.size(), api = screen.apiFailures.size();
                    String[] notReady = freshGroupList();
                    if (notReady != null) return notReady;
                    console = screen.consoleErrors.size();
                    String marker = screen.stampHost();
                    List<String> all = screen.groupNames(), trail = new ArrayList<>(), wrong = new ArrayList<>();
                    trail.add("1 group list " + all);
                    if (!all.containsAll(DEFAULT_GROUPS)) wrong.add("the group list lacks " + DEFAULT_GROUPS);

                    screen.search(GROUP_QUERY);
                    List<String> filtered = screen.groupNames();
                    trail.add("2 filtered " + filtered);
                    if (!filtered.equals(List.of("cliniSENSE"))) wrong.add("the group search did not filter to cliniSENSE");

                    boolean entered = screen.enterGroup(GROUP);
                    int courses = entered ? screen.courseCards().size() : 0;
                    trail.add("3 course list " + (entered ? courses + " courses" : "NOT OPENED"));
                    if (!entered || courses == 0) {
                        wrong.add("the course list did not open");
                    } else {
                        screen.search(COURSE_QUERY);
                        List<String> hits = screen.courseCards().stream().map(c -> str(c, "title")).collect(Collectors.toList());
                        trail.add("4 filtered courses " + hits);
                        if (hits.isEmpty() || hits.size() >= courses) wrong.add("the course search did not filter");
                        screen.clickBack();
                        List<String> back = screen.groupNames();
                        trail.add("5 back to " + back);
                        if (!back.equals(all)) wrong.add("Back did not restore the group list");
                    }
                    if (!screen.courseListShown()) {
                        screen.search("");
                        List<String> full = screen.groupNames();
                        trail.add("6 full list " + full);
                        if (!full.equals(all)) wrong.add("the cleared search did not restore the full group list");
                    }

                    List<String> newConsole = new ArrayList<>(screen.consoleErrors.subList(Math.min(console, screen.consoleErrors.size()), screen.consoleErrors.size()));
                    String error = hostError();
                    boolean sessionAlive = !page.url().toLowerCase(Locale.ROOT).contains("login") && screen.headerText().toUpperCase(Locale.ROOT).contains("MICROLEARNING")
                            && screen.hostMarkerIntact(marker);
                    trail.add("console errors " + newConsole + ", nHIS error '" + error + "', session active " + sessionAlive);
                    if (!newConsole.isEmpty()) wrong.add("console errors were raised");
                    if (!error.isBlank()) wrong.add("a nHIS error message was displayed");
                    if (!sessionAlive) wrong.add("the nHIS session or screen did not stay active");
                    String seen = String.join(" ; ", trail);
                    return wrong.isEmpty() ? passed(seen) : defect(String.join("; ", wrong) + " | " + seen);
                });
    }

    // AS_FT1_UI_0018 - FT-05 SANCY101 unavailable
    @Test @Order(18) @DisplayName("Verify Screen Survives SANCY101 Outage")
    void verifyScreenSurvivesSancy101Outage() {
        tc("AS_FT1_UI_0018", "Verify Screen Survives SANCY101 Outage",
                "Block only the sancy101.com domain in the browser (Playwright network route); log in; open Ancillary Services > MicroLearning; observe the screen; leave and reopen the menu; then remove the block",
                exp("The nHIS screen itself still opens and the menu remains usable.",
                        "The embedded area shows a clear message or an empty frame without breaking the rest of nHIS."),
                () -> {
                    String[] notReady = freshGroupList();          // proves the site is reachable BEFORE it is blocked
                    if (notReady != null) return notReady;
                    int console = screen.consoleErrors.size(), apiMark = screen.apiLog.size();
                    List<String> wrong = new ArrayList<>();
                    String during, after;
                    try {
                        screen.blockSancy101();
                        boolean opened = screen.reopen();
                        page.waitForTimeout(3000);
                        boolean headerOk = screen.headerText().toUpperCase(Locale.ROOT).contains("MICROLEARNING");
                        boolean hostFrame = screen.hostIframeVisible(), button = screen.openInNewTabVisible();
                        boolean emptyFrame = screen.frameIsEmptyOrError();
                        boolean nhisOk = hostOf(page.url()).equals(hostOf(BASE));
                        List<String> hostCalls = new ArrayList<>(screen.apiLog.subList(Math.min(apiMark, screen.apiLog.size()), screen.apiLog.size()));
                        boolean hostLoaded = hostCalls.stream().anyMatch(s -> s.contains("MicroLearning") && s.endsWith("-> 200"));
                        // the menu still works while the site is down: leave, expand, come back
                        screen.goHome();
                        boolean menuUsable = screen.expandAncillaryMenu() && screen.menuEntryUnderAncillary();
                        boolean reopened = screen.open();
                        List<String> newConsole = new ArrayList<>(screen.consoleErrors.subList(Math.min(console, screen.consoleErrors.size()), screen.consoleErrors.size()));
                        boolean uncaught = newConsole.stream().anyMatch(s -> s.startsWith("Uncaught"));
                        boolean onlySancy = screen.outageBlocked.stream().allMatch(s -> com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.SANCY_HOST.matcher(s.substring(s.indexOf(' ') + 1)).find());
                        during = "While blocked: screen opened " + opened + " (header '" + screen.headerText() + "'), Open in New Tab shown " + button + ", frame element present " + hostFrame
                                + ", frame empty / error page " + emptyFrame + " (frame URL '" + screen.sancyFrameUrl() + "'); nHIS host calls answered OK " + hostLoaded + "; menu usable " + menuUsable
                                + ", reopened " + reopened + "; " + screen.outageBlocked.size() + " SANCY101 requests aborted (all on the sancy101.com domain: " + onlySancy
                                + "); uncaught page errors " + uncaught;
                        if (!opened || !headerOk) wrong.add("the nHIS MicroLearning screen did not open while SANCY101 was blocked");
                        if (!nhisOk) wrong.add("nHIS left its own domain");
                        if (!hostLoaded) wrong.add("the nHIS screen's own requests did not complete normally");
                        if (!menuUsable || !reopened) wrong.add("the menu is not usable while SANCY101 is blocked");
                        if (!hostFrame) wrong.add("the embedded area is missing instead of showing an empty frame or message");
                        if (!emptyFrame) wrong.add("SANCY101 content is still shown although the domain was blocked (the block did not take effect)");
                        if (screen.outageBlocked.isEmpty()) wrong.add("no SANCY101 request was intercepted");
                        if (!onlySancy) wrong.add("a request outside the SANCY101 domain was blocked");
                        if (uncaught) wrong.add("the host page raised uncaught errors");
                    } finally {
                        screen.restoreSancy101();                  // the route is always removed again
                    }
                    String[] restored = freshGroupList();          // the site is reachable again after the route is removed
                    after = restored == null ? "After removing the block the SANCY101 group list loads again (" + screen.groupNames().size() + " groups)"
                            : "After removing the block: " + restored[1];
                    if (restored != null) wrong.add("the site did not load again after the block was removed");
                    return wrong.isEmpty() ? passed(during + " | " + after) : defect(String.join("; ", wrong) + " | " + during + " | " + after);
                });
    }

    // ---- report extras ---------------------------------------------------------------------------

    /** Runs before the base class writes the report (subclass @AfterAll first), so these rows are included. */
    @AfterAll
    void addMicroLearningReportDetails() {
        addSummary("Original test case mapping", mapping.isEmpty() ? "no scenario ran" : String.join(" ; ", mapping));
        addSummary("Blocked by safety restriction", blockedScenarios.isEmpty() ? "none" : String.join(" ; ", blockedScenarios));
        addSummary("Opt-in switches", "allowEnrollment=" + com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.enrollmentAllowed() + ", allowCertificateDownload=" + com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.certificateDownloadAllowed()
                + ", certificate e-mails supplied=" + (!com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.certificateEmail().isEmpty() && !com.kpj.pages.AncillaryServices_page.MicroLearning_page.MicroLearning.noCertificateEmail().isEmpty()));
        if (screen != null) {
            addSummary("Failed SANCY101 network requests", screen.sancyRequestFailures.isEmpty() ? "none" : String.join(" ; ", screen.sancyRequestFailures));
            addSummary("Native dialogs raised by the page", screen.dialogs.isEmpty() ? "none" : String.join(" ; ", screen.dialogs));
        }
    }
}
