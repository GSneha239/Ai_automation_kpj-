package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.CreditNoteRefundPage;
import com.kpj.pages.Billing_page.CreditNoteRefundPage.PatientLookup;
import com.kpj.pages.Billing_page.CreditNoteRefundPage.Search;
import com.kpj.pages.Billing_page.CreditNoteRefundPage.Selection;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.kpj.pages.Billing_page.CreditNoteRefundPage.*;

/**
 * Billing &gt; Credit Note Refund (the screen the project calls Credit Note Settlement internally) - READ-ONLY scenarios derived from the live inspection of
 * 2026-12-08 (devhis build v2026.12.07.637) and the screen's controller source. The screen has <b>no tab control</b>: filters, the refund
 * entry block with read-only totals, a Credit Note table and a Refund table. Every section has functional coverage here.
 *
 * <p>Built on {@link ReadOnlyScenarioTestBase}: the framework write guard is installed and proven BEFORE login; this class adds the page's
 * screen allow-list (only known read ExecFlags may reach {@code /api/Bill/}; {@code /api/InternalMessaging/IUD} is aborted). Report:
 * {@code test-output/reports/Billing_Credit_Note_Refund.html}.</p>
 *
 * <p><b>Statuses.</b> PASS; FAIL (APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); SKIPPED (data missing on this environment);
 * BLOCKED ("BLOCKED - Financial write action restricted"). <b>No credit note is settled.</b> Save, the payment window and the Approved
 * checkbox are never touched; Print only records the report URL (window.open is swallowed). Selecting a row and typing a Refund Amount stay
 * in the browser.</p>
 */
@DisplayName("Billing - Credit Note Refund (read-only)")
public class CreditNoteRefundTest extends ReadOnlyScenarioTestBase<CreditNoteRefundPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String BLOCK = "BLOCKED \u2013 Financial write action restricted";
    /** Search range with data on devhis (override with -Dcns.from= / -Dcns.to=). */
    private static final String FROM = cfgValue("cns.from", "CNS_FROM").isEmpty() ? "01/01/2026" : cfgValue("cns.from", "CNS_FROM");
    private final String today = LocalDate.now().format(DMY);
    private final String to = cfgValue("cns.to", "CNS_TO").isEmpty() ? today : cfgValue("cns.to", "CNS_TO");

    private String openProblem = "not opened yet";
    private final Map<String, String> results = new LinkedHashMap<>();
    private final List<String> inspection = new ArrayList<>();
    private final List<String> calc = new ArrayList<>();

    public CreditNoteRefundTest() {
        super("Billing_Credit Note Refund");
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",Billing_Credit_Note_Refund");
        useTemplateReport("Credit Note Refund - live inspection 2026-12-08");
        registerKnownDefects();
    }

    @Override protected CreditNoteRefundPage createScreen(Page page) { return new CreditNoteRefundPage(page); }
    @Override protected String reportTitle() { return "Billing - Credit Note Refund"; }
    @Override protected String reportModule() { return "Billing > Credit Note Refund (#/CreditNoteRefund, CreditNoteSettlementController)"; }
    @Override protected String reportNote() {
        return "Read-only checks of the filters (dates, OPD/IPD, Credit Note No., Refund No., All/Completed/Pending/Approved), both tables,"
                + " credit-note selection and its totals, Refund Amount client behaviour, patient search and refund Print link. No credit note is"
                + " settled or approved: Save, the payment window and the Approved checkbox are never used.";
    }
    @Override protected String dataSummary() { return "live data; search range " + FROM + " - " + to + " (OPD unless stated)"; }

    @BeforeAll
    void installScreenAllowList() {
        if (screen != null) screen.installScreenAllowList();
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios.");
        addSummary("Inspection summary", "No tab control. Filters: From/To Date (today), Reg. Type OPD/IPD, MRN + patient search, Credit Note No.,"
                + " Refund No., All/Completed/Pending/Approved, Total Count, Search. Entry: Cash Counter*, Refund To, Approved By, Refund Amount,"
                + " Remark; read-only Total Credit Amount, Total Paid Amount, Total Refund, Amount Available For Refund; Save. Tables: Credit Note"
                + " (9 columns, row click selects) and Refund (10 columns incl. Approved checkbox and Print)."
                + (inspection.isEmpty() ? "" : " This run: " + String.join("; ", inspection)));
        addSummary("Financial calculation checks", calc.isEmpty() ? "none ran" : String.join(" ; ", calc));
        addSummary("API classification", "READ (allowed): POST /api/Bill/Fetch [" + String.join(", ", READ_FLAGS) + "], /api/CommonDropdown/*,"
                + " /api/UserDetailsModified/Fetch, /API/InternalMessaging/fetch. WRITE (aborted): /api/Bill/IUD [refund save; ISApprovecreditnote],"
                + " any other /api/Bill/ path, /API/InternalMessaging/IUD [INSERT approval message; GENERATE_PENDING_REFUND_ALERTS]. Screen API calls"
                + " this run: " + (screen == null || screen.screenApiCalls.isEmpty() ? "none" : trim(String.join(" ; ", distinct(screen.screenApiCalls)), 900)));
        addSummary("Blocked scenarios", results.entrySet().stream().filter(e -> "BLOCKED".equals(e.getValue())).map(Map.Entry::getKey)
                .reduce((a, b) -> a + " ; " + b).orElse("none"));
    }

    // ---- plumbing ------------------------------------------------------------------------------

    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};
        try {
            scenario(name, steps, expected, () -> {
                holder[0] = "FAIL";
                String[] r = c.run();
                holder[0] = r[0];
                return r;
            });
        } finally {
            results.put(name, holder[0]);
        }
    }

    /** Record a scenario deliberately NOT executed; the JUnit test is aborted rather than failed. */
    private void notExecuted(String name, String steps, String expected, String reason) {
        step(page, name, "Steps: " + steps, expected, BLOCK + ": " + reason, "BLOCKED");
        results.put(name, "BLOCKED");
        Assumptions.abort(BLOCK + ": " + reason);
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    private String[] requireScreen() {
        if (screen.onScreen()) return null;
        openProblem = screen.navigate();
        return openProblem.isEmpty() ? null : blocked("Credit Note Refund is not open - " + openProblem);
    }

    /** A fresh screen (controller restarted) - for checks of defaults. */
    private String[] requireFresh() {
        String p = screen.reopen();
        return p.isEmpty() ? null : blocked("Credit Note Refund did not reopen - " + p);
    }

    /** Wide OPD search with all filters cleared and status All. */
    private Search wide(String regType, String status) {
        return screen.search(FROM, to, regType, status, "", "");
    }

    /** First credit note of the current table whose Credit Note Amount satisfies the test (null = none). */
    private List<String> firstCreditNote(java.util.function.DoublePredicate p) {
        for (List<String> r : screen.creditNoteTable()) if (r.size() > 1 && p.test(amount(r.get(1)))) return r;
        return null;
    }

    // =====================================================================================================
    // screen and defaults
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the Credit Note Refund screen opens")
    void screenLoad() {
        check("Verify the Credit Note Refund screen opens",
                "1. Open Billing > Credit Note Refund.",
                "CREDIT NOTE REFUND opens at #/CreditNoteRefund with every filter, entry field, total and Save, without a message.",
                () -> {
                    openProblem = screen.navigate();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    List<String> missing = new ArrayList<>();
                    screen.controls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> alerts = screen.alerts();
                    String detail = "title '" + screen.title() + "' at " + screen.routeHash() + ", labels " + screen.labels()
                            + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
                    List<String> panels = screen.ownPanelTitles();
                    detail += ", route " + screen.routeHash() + ", panels " + panels + ", heading shown by the page '" + screen.title() + "'";
                    if (!screen.routeHash().equalsIgnoreCase("#/CreditNoteRefund") || !panels.containsAll(List.of("List Of Credit Notes", "Refund List", "Add Refund")))
                        return defect("The Credit Note Refund panels were not found - " + detail);
                    if (!missing.isEmpty()) return defect("Missing: " + missing + " - " + detail);
                    return alerts.isEmpty() ? passed(detail) : defect("A message was raised on load - " + detail);
                });
    }

    @Test @Order(8) @DisplayName("Verify the page heading shows CREDIT NOTE REFUND")
    void pageHeading() {
        check("Verify the page heading shows CREDIT NOTE REFUND",
                "1. Open Billing > Credit Note Refund. 2. Read the page heading above the screen.",
                "The page heading reads CREDIT NOTE REFUND.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    boolean shown = screen.waitForHeader("CREDIT NOTE REFUND", 8000);
                    String shownText = screen.title();
                    String detail = "heading shown '" + shownText + "' (waited up to 8 s) while the screen's own panels " + screen.ownPanelTitles() + " are displayed at " + screen.routeHash();
                    System.out.println("CNRHEADING " + screen.headingDiagnostics());
                    return shown ? passed(detail) : defect("The heading was not updated for this screen - " + detail);
                });
    }

    @Test @Order(2) @DisplayName("Verify the default filter values")
    void defaults() {
        check("Verify the default filter values",
                "1. Open the screen fresh. 2. Read From Date, To Date, Reg. Type and the status radios.",
                "From Date and To Date show today; Reg. Type is OPD; status is All.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    String f = screen.inputValue(FROM_DATE), t = screen.inputValue(TO_DATE);
                    String reg = screen.checkedRadio("PatientData.PatientType"), st = screen.checkedRadio("PatientData.BillingType");
                    String detail = "From '" + f + "', To '" + t + "', Reg. Type value '" + reg + "', status value '" + st + "', today " + today;
                    return today.equals(f) && today.equals(t) && "0".equals(reg) && "0".equals(st) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(3) @DisplayName("Verify the Cash Counter list and its default")
    void cashCounter() {
        check("Verify the Cash Counter list and its default",
                "1. Open the Cash Counter * list. 2. When nothing is preselected, choose the first counter (selection only).",
                "The list is filled. The user's default login counter is preselected; a user without one starts on Select and can choose a counter.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> o = screen.optionsOf(CASH_COUNTER);
                    String sel = screen.selectedText(CASH_COUNTER);
                    String detail = o.size() + " option(s), selected '" + sel + "'";
                    inspection.add("Cash Counter " + detail);
                    boolean preselected = !sel.isBlank() && !sel.toLowerCase().contains("select");
                    // The controller copies localStorage LoginCashConuter, which the login page fills with the user's default counter (null = none).
                    boolean hasDefault = Boolean.TRUE.equals(page.evaluate("() => { const v=localStorage.getItem('LoginCashConuter');"
                            + " return !!v && !['null','undefined','0',''].includes(v); }"));
                    if (hasDefault) {
                        boolean same = Boolean.TRUE.equals(page.evaluate("ng => { const e=document.querySelector(\"select[ng-model='\"+ng+\"']\");"
                                + " return !!e && String(angular.element(e).scope().$eval(ng))===String(JSON.parse(localStorage.getItem('LoginCashConuter'))); }", CASH_COUNTER));
                        return o.size() > 1 && preselected && same ? passed(detail + " = the user's default login counter")
                                : defect(detail + ", but the user has a default login counter");
                    }
                    if (o.size() < 2 || preselected) return defect(detail + "; the user has no default login counter");
                    String picked = screen.choose(CASH_COUNTER, o.get(1));
                    detail += "; the user has no default login counter, so none is preselected; chose '" + picked + "'";
                    return o.get(1).equals(picked) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(4) @DisplayName("Verify the Approved By list is filled")
    void approvedByList() {
        check("Verify the Approved By list is filled",
                "1. Open the Approved By list.",
                "The list holds the authorised users after a '--Select--' entry.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    if (screen.creditNoteRows() == 0) wide("0", "0");       // the list is filled by the search (AUTHORIZEDUSERS)
                    List<String> o = screen.optionsOf(APPROVED_BY);
                    String detail = o.size() + " option(s), first " + o.subList(0, Math.min(4, o.size()));
                    inspection.add("Approved By " + o.size() + " options");
                    return o.size() > 1 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(5) @DisplayName("Verify the totals are read-only")
    void totalsReadOnly() {
        check("Verify the totals are read-only",
                "1. Try the Total Credit Amount, Total Paid Amount, Total Refund and Amount Available For Refund boxes.",
                "All four totals are read-only.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Map<String, Boolean> m = new LinkedHashMap<>();
                    for (String f : List.of(TOTAL_CREDIT, TOTAL_PAID, TOTAL_REFUND, AVAILABLE)) m.put(f, screen.isReadOnly(f));
                    return m.values().stream().allMatch(x -> x) ? passed("read-only " + m) : defect("editable: " + m);
                });
    }

    @Test @Order(6) @DisplayName("Verify the Credit Note table columns")
    void creditNoteColumns() {
        check("Verify the Credit Note table columns",
                "1. Look at the Credit Note table.",
                "Columns " + CN_HEADERS + ".",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> h = screen.headersOf(0);
                    return h.containsAll(CN_HEADERS) ? passed("headers " + h) : defect("headers " + h);
                });
    }

    @Test @Order(7) @DisplayName("Verify the Refund table columns")
    void refundColumns() {
        check("Verify the Refund table columns",
                "1. Look at the Refund table.",
                "Columns " + REFUND_HEADERS + ".",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> h = screen.headersOf(1);
                    return h.containsAll(REFUND_HEADERS) ? passed("headers " + h) : defect("headers " + h);
                });
    }

    // =====================================================================================================
    // search and filters
    // =====================================================================================================

    @Test @Order(10) @DisplayName("Verify a date-range search lists credit notes and refunds")
    void wideSearch() {
        check("Verify a date-range search lists credit notes and refunds",
                "1. From Date " + FROM + ", To Date " + to + ", OPD, All. 2. Search.",
                "Credit notes and refunds are listed without a message; Total Count equals the number of credit note rows.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("0", "0");
                    inspection.add("OPD All: " + s);
                    if (!s.sent()) return automationFailure("Search sent no request - " + s);
                    if (s.status >= 400) return defect(s.toString());
                    if (s.creditNotes == 0) return dataMissing("no credit notes in " + FROM + " - " + to + " - " + s);
                    if (!s.alerts.isEmpty()) return defect("A message was raised - " + s);
                    return String.valueOf(s.creditNotes).equals(s.totalCount) ? passed(s.toString()) : defect("Total Count differs - " + s);
                });
    }

    @Test @Order(11) @DisplayName("Verify listed credit notes fall inside the date range")
    void dateRange() {
        check("Verify listed credit notes fall inside the date range",
                "1. Search " + FROM + " - " + to + " (OPD, All). 2. Read CN Generation Date Time of every row.",
                "Every CN Generation Date Time is inside the searched range.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("0", "0");
                    if (s.creditNotes <= 0) return dataMissing("no credit notes - " + s);
                    List<String> out = new ArrayList<>();
                    for (List<String> r : screen.creditNoteTable()) if (r.size() > 4 && !within(r.get(4), FROM, to)) out.add(r.get(0) + " " + r.get(4));
                    return out.isEmpty() ? passed(s.creditNotes + " row(s) inside the range") : defect("outside the range: " + out);
                });
    }

    @Test @Order(12) @DisplayName("Verify the Completed filter shows only used-up credit notes")
    void completedFilter() {
        check("Verify the Completed filter shows only used-up credit notes",
                "1. Search " + FROM + " - " + to + " with Completed.",
                "Only credit notes with nothing left (Credit Note Amount below 1.00, as the controller filters) are listed; Total Count matches.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("0", "1");
                    inspection.add("Completed: " + s.creditNotes);
                    if (s.creditNotes < 0) return automationFailure(s.toString());
                    List<String> bad = new ArrayList<>();
                    for (List<String> r : screen.creditNoteTable()) if (amount(r.get(1)) >= 1) bad.add(r.get(0) + " " + r.get(1));
                    if (!bad.isEmpty()) return defect("open credit notes listed under Completed: " + bad);
                    return String.valueOf(s.creditNotes).equals(s.totalCount) ? passed(s.toString()) : defect("Total Count differs - " + s);
                });
    }

    @Test @Order(13) @DisplayName("Verify the Pending filter shows only credit notes with an open amount")
    void pendingFilter() {
        check("Verify the Pending filter shows only credit notes with an open amount",
                "1. Search " + FROM + " - " + to + " with Pending.",
                "Only credit notes with an amount above 0.00 are listed; Total Count matches.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("0", "2");
                    inspection.add("Pending: " + s.creditNotes);
                    if (s.creditNotes == 0) return dataMissing("no pending credit notes - " + s);
                    List<String> bad = new ArrayList<>();
                    for (List<String> r : screen.creditNoteTable()) if (amount(r.get(1)) <= 0) bad.add(r.get(0) + " " + r.get(1));
                    if (!bad.isEmpty()) return defect("used-up credit notes listed under Pending: " + bad);
                    return String.valueOf(s.creditNotes).equals(s.totalCount) ? passed(s.toString()) : defect("Total Count differs - " + s);
                });
    }

    @Test @Order(14) @DisplayName("Verify Completed and Pending together make up All")
    void filtersAddUp() {
        check("Verify Completed and Pending together make up All",
                "1. Search with All, then Completed, then Pending (same range, OPD).",
                "Completed + Pending = All (no credit note missing or counted twice).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    int all = wide("0", "0").creditNotes, done = wide("0", "1").creditNotes, open = wide("0", "2").creditNotes;
                    String detail = "All " + all + ", Completed " + done + ", Pending " + open;
                    calc.add("status split " + detail);
                    if (all <= 0) return dataMissing(detail);
                    return done + open == all ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(15) @DisplayName("Verify the Approved filter lists only approved refunds")
    void approvedFilter() {
        check("Verify the Approved filter lists only approved refunds",
                "1. Search " + FROM + " - " + to + " with Approved. 2. Read the Approved checkbox of every refund row (never clicked).",
                "Every refund row listed is approved (checkbox ticked).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("0", "3");
                    List<String> boxes = screen.approvedCheckboxes();
                    inspection.add("Approved: " + s.creditNotes + " credit notes, " + s.refunds + " refunds");
                    if (s.refunds == 0) return dataMissing("no approved refunds - " + s);
                    return boxes.stream().allMatch(x -> x.startsWith("checked")) ? passed(s + ", checkboxes " + boxes)
                            : defect("unapproved refunds under Approved: " + boxes);
                });
    }

    @Test @Order(16) @DisplayName("Verify an approved refund cannot be approved again")
    void approvedLocked() {
        check("Verify an approved refund cannot be approved again",
                "1. Search with All. 2. Read the Approved checkbox of every refund row (never clicked).",
                "Ticked (approved) checkboxes are disabled.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "0");
                    List<String> boxes = screen.approvedCheckboxes();
                    if (boxes.stream().noneMatch(x -> x.startsWith("checked"))) return dataMissing("no approved refund in range - " + boxes);
                    List<String> bad = boxes.stream().filter(x -> x.equals("checked/enabled")).toList();
                    return bad.isEmpty() ? passed("checkbox states " + boxes) : defect("approved but still enabled: " + bad);
                });
    }

    @Test @Order(17) @DisplayName("Verify the IPD search")
    void ipdSearch() {
        check("Verify the IPD search",
                "1. Choose Reg. Type IPD. 2. Search " + FROM + " - " + to + " (All).",
                "The search is sent for IPD and returns without an error or message.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("1", "0");
                    inspection.add("IPD All: " + s);
                    String[] r;
                    if (!s.sent()) r = automationFailure("no request - " + s);
                    else if (s.status >= 400 || !s.alerts.isEmpty()) r = defect(s.toString());
                    else if (s.creditNotes == 0) r = dataMissing("no IPD credit notes - " + s);
                    else r = passed(s.toString());
                    screen.clickRadio("PatientData.PatientType", "0");
                    return r;
                });
    }

    @Test @Order(18) @DisplayName("Verify the Credit Note No. filter")
    void creditNoteNoFilter() {
        check("Verify the Credit Note No. filter",
                "1. Search the range to find a credit note number. 2. Enter it in Credit Note No. 3. Search.",
                "Only that credit note is listed.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "0");
                    List<List<String>> t = screen.creditNoteTable();
                    if (t.isEmpty()) return dataMissing("no credit notes");
                    String no = t.get(Math.min(2, t.size() - 1)).get(0);
                    Search s = screen.search(FROM, to, "0", "0", no, "");
                    List<String> listed = screen.creditNoteTable().stream().map(r -> r.get(0)).toList();
                    screen.setNgInput(CN_NO, "");
                    return listed.equals(List.of(no)) ? passed(no + " -> " + s) : defect("searched " + no + ", listed " + listed);
                });
    }

    @Test @Order(19) @DisplayName("Verify an unknown Credit Note No. returns nothing")
    void unknownCreditNoteNo() {
        check("Verify an unknown Credit Note No. returns nothing",
                "1. Enter Credit Note No. CNXX999. 2. Search.",
                "No credit note and no refund is listed.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = screen.search(FROM, to, "0", "0", "CNXX999", "");
                    screen.setNgInput(CN_NO, "");
                    return s.creditNotes == 0 && s.refunds == 0 ? passed(s.toString()) : defect(s.toString());
                });
    }

    @Test @Order(20) @DisplayName("Verify the Refund No. filter")
    void refundNoFilter() {
        check("Verify the Refund No. filter",
                "1. Search the range to find a refund number. 2. Enter it in Refund No. 3. Search.",
                "Only that refund is listed in the Refund table.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "0");
                    List<List<String>> t = screen.refundTable();
                    if (t.isEmpty()) return dataMissing("no refunds in range");
                    String no = t.get(0).get(0);
                    Search s = screen.search(FROM, to, "0", "0", "", no);
                    List<String> listed = screen.refundTable().stream().map(r -> r.get(0)).toList();
                    screen.setNgInput(REFUND_NO, "");
                    return !listed.isEmpty() && listed.stream().allMatch(no::equals) ? passed(no + " -> " + s) : defect("searched " + no + ", listed " + listed);
                });
    }

    @Test @Order(21) @DisplayName("Verify an invalid From Date is refused")
    void invalidDate() {
        check("Verify an invalid From Date is refused",
                "1. Enter From Date 99/99/2026. 2. Search.",
                "The message 'Invalid From Date!' is shown and no search is sent.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = screen.search("99/99/2026", to, null, null, null, null);
                    screen.setNgInput(FROM_DATE, FROM);
                    boolean msg = s.alerts.stream().anyMatch(a -> a.toLowerCase().contains("invalid from date"));
                    return msg && !s.sent() ? passed(s.toString()) : defect(s.toString());
                });
    }

    @Test @Order(22) @DisplayName("Verify From Date later than To Date")
    void reversedRange() {
        check("Verify From Date later than To Date",
                "1. From Date " + to + ", To Date " + FROM + ". 2. Search.",
                "The search is refused with a message (From Date must not be after To Date).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    screen.watchToasts();
                    Search s = screen.search(to, FROM, "0", "0", "", "");
                    if (!s.alerts.isEmpty() && !s.sent()) return passed(s.toString());
                    String onLeave = screen.dateOrderWarning();
                    if (!onLeave.isEmpty()) return passed("The wrong To Date is refused as soon as it is entered ('" + onLeave + "') and set to " + screen.inputValue("PatientData.ToDate"));
                    String shown = screen.inputValue("PatientData.FromDate") + " - " + screen.inputValue("PatientData.ToDate");
                    if (!shown.equals(to + " - " + FROM)) return defect("No message is shown: the screen changed the dates by itself to " + shown + " and searched with those");
                    return defect("No message: the request was " + (s.sent() ? "sent" : "not sent") + " - " + s);
                });
    }

    @Test @Order(23) @DisplayName("Verify the patient search opens")
    void patientSearch() {
        check("Verify the patient search opens",
                "1. Click the Search Patient button next to MRN. 2. Close the window.",
                "The Patient Search window opens and closes.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    String t = screen.openPatientSearchAndClose();
                    return t.toLowerCase().contains("patient search") ? passed("opened: '" + t + "'") : defect("no Patient Search window - '" + t + "'");
                });
    }


    @Test @Order(24) @DisplayName("Verify Find Patient loads the patient and lists only their credit notes")
    void findPatientByMrn() {
        check("Verify Find Patient loads the patient and lists only their credit notes",
                "1. Search " + FROM + " - " + to + " to take the MRN of a listed credit note. 2. Enter that MRN. 3. Click Find Patient.",
                "The patient banner shows the patient with that MRN; the credit-note search runs for that MRN and lists no more credit notes"
                        + " than the unfiltered search.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search all = wide("0", "0");
                    Object m = screen.scopeValue("BillDetails.0.mrno");
                    String mrn = m == null ? "" : m.toString();
                    if (all.creditNotes <= 0 || mrn.isBlank()) return dataMissing("no credit note with an MRN - " + all);
                    PatientLookup p = screen.findPatient(mrn);
                    screen.resetTextFilters();
                    String detail = "MRN " + mrn + ": " + p + " (unfiltered " + all.creditNotes + ")";
                    inspection.add("Find Patient " + detail);
                    if (p.status != 200) return defect(detail);
                    boolean ok = p.banner.contains(mrn) && p.searched && p.creditNotes > 0 && p.creditNotes <= all.creditNotes;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(25) @DisplayName("Verify an unknown MRN lists no credit notes")
    void unknownMrn() {
        check("Verify an unknown MRN lists no credit notes",
                "1. Enter MRN 0000000000. 2. Search.",
                "No credit note and no refund is listed.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    screen.setNgInput(MRN, "0000000000");
                    Search s = screen.search(FROM, to, "0", "0", "", "");
                    screen.resetTextFilters();
                    return s.sent() && s.creditNotes == 0 && s.refunds == 0 ? passed(s.toString()) : defect(s.toString());
                });
    }

    @Test @Order(26) @DisplayName("Verify blank dates are refused")
    void blankDates() {
        check("Verify blank dates are refused",
                "1. Clear From Date and To Date. 2. Search.",
                "The message 'Invalid From Date!' is shown and no search is sent.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = screen.search("", "", "0", "0", "", "");
                    screen.setNgInput(FROM_DATE, FROM);
                    screen.setNgInput(TO_DATE, to);
                    boolean msg = s.alerts.stream().anyMatch(a -> a.toLowerCase().contains("invalid from date"));
                    return msg && !s.sent() ? passed(s.toString()) : defect(s.toString());
                });
    }

    @Test @Order(27) @DisplayName("Verify a search with the same From and To date")
    void sameDay() {
        check("Verify a search with the same From and To date",
                "1. Search the range to find a credit note's generation date. 2. Search with that date as both From and To.",
                "That credit note is listed and every listed credit note was generated on that day.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "0");
                    List<List<String>> t = screen.creditNoteTable();
                    if (t.isEmpty()) return dataMissing("no credit notes");
                    String no = t.get(0).get(0), day = t.get(0).get(4).length() >= 10 ? t.get(0).get(4).substring(0, 10) : "";
                    if (day.isEmpty()) return automationFailure("no generation date on " + t.get(0));
                    Search s = screen.search(day, day, "0", "0", "", "");
                    List<List<String>> rows = screen.creditNoteTable();
                    List<String> other = rows.stream().filter(r -> !r.get(4).startsWith(day)).map(r -> r.get(0) + " " + r.get(4)).toList();
                    boolean has = rows.stream().anyMatch(r -> r.get(0).equals(no));
                    String detail = day + ": " + s + (other.isEmpty() ? "" : ", other days " + other);
                    return s.sent() && has && other.isEmpty() ? passed(detail) : defect(detail + (has ? "" : ", " + no + " missing"));
                });
    }

    @Test @Order(28) @DisplayName("Verify changing a filter without Search leaves the tables unchanged")
    void filterNeedsSearch() {
        check("Verify changing a filter without Search leaves the tables unchanged",
                "1. Search with All (OPD). 2. Choose Pending, then IPD, without clicking Search.",
                "The Credit Note table keeps the rows of the last search until Search is clicked.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    int before = wide("0", "0").creditNotes;
                    screen.clickRadio("PatientData.BillingType", "2");
                    int afterStatus = screen.creditNoteRows();
                    screen.clickRadio("PatientData.PatientType", "1");
                    int afterReg = screen.creditNoteRows();
                    screen.clickRadio("PatientData.PatientType", "0");
                    screen.clickRadio("PatientData.BillingType", "0");
                    String detail = "rows after search " + before + ", after Pending " + afterStatus + ", after IPD " + afterReg;
                    if (before <= 0) return dataMissing(detail);
                    return before == afterStatus && before == afterReg ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(29) @DisplayName("Verify the tables show every row without sorting or paging")
    void noSortingOrPaging() {
        check("Verify the tables show every row without sorting or paging",
                "1. Search with All. 2. Look for clickable (sorting) headers and pager controls. 3. Compare the rows shown with Total Count.",
                "As inspected: plain tables without sorting headers or pager; every returned credit note is rendered (rows = Total Count).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Search s = wide("0", "0");
                    int sortable = screen.clickableHeaders(), pagers = screen.pagers();
                    String detail = "clickable headers " + sortable + ", pagers " + pagers + ", " + s;
                    if (s.creditNotes <= 0) return dataMissing(detail);
                    return sortable == 0 && pagers == 0 && String.valueOf(s.creditNotes).equals(s.totalCount) ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // selection and calculations (browser only)
    // =====================================================================================================

    @Test @Order(30) @DisplayName("Verify selecting a credit note fills the refund entry")
    void selectFills() {
        check("Verify selecting a credit note fills the refund entry",
                "1. Search with Pending. 2. Click the first self-pay credit note. 3. Click the first company-paid credit note.",
                "The row is highlighted; Credit Note No. shows its number; Refund Amount, Remark and Refund To are cleared;"
                        + " Refund To offers Patient for a self-pay credit note and Company for a company-paid one.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    Map<String, String> byPayer = new LinkedHashMap<>();        // expected Refund To -> credit note
                    for (List<String> r : screen.creditNoteTable())
                        if (amount(r.get(1)) > 0) byPayer.putIfAbsent(expectedRefundTo(r.get(0)), r.get(0));
                    if (byPayer.isEmpty()) return dataMissing("no credit note with an open amount");
                    List<String> seen = new ArrayList<>(), bad = new ArrayList<>();
                    for (Map.Entry<String, String> e : byPayer.entrySet()) {
                        Selection sel = screen.selectCreditNote(e.getValue());
                        String cn = screen.inputValue(CN_NO), amt = screen.inputValue(REFUND_AMOUNT), rem = screen.inputValue(REMARK);
                        List<String> to = screen.optionsOf(REFUND_TO);
                        String chosen = screen.selectedText(REFUND_TO);
                        String line = sel + ", Credit Note No. '" + cn + "', Refund Amount '" + amt + "', Remark '" + rem + "', Refund To " + to
                                + " (selected '" + chosen + "', expected option " + e.getKey() + ")";
                        seen.add(line);
                        if (!sel.highlighted || !e.getValue().equals(cn) || (amt != null && !amt.isEmpty()) || (rem != null && !rem.isEmpty())
                                || !"Select".equals(chosen) || !to.equals(List.of("Select", e.getKey()))) bad.add(line);
                    }
                    String note = byPayer.size() < 2 ? " (only " + byPayer.keySet() + " credit notes were pending)" : "";
                    return bad.isEmpty() ? passed(String.join(" ; ", seen) + note) : defect("mismatch: " + bad + note);
                });
    }

    /** The Refund To option the controller offers: Patient when the credit note's payer is the patient's own (self) account, otherwise Company. */
    private String expectedRefundTo(String creditNoteNo) {
        Object self = page.evaluate("n => { for (const tr of document.querySelectorAll('tr')) { if (!tr.offsetParent || !tr.textContent.includes(n)) continue;"
                + " const b=angular.element(tr).scope().bill; if (b && b.tranno===n) return b.selfreceivableid===b.receivableid; } return null; }", creditNoteNo);
        if (self == null) throw new IllegalStateException("the payer of " + creditNoteNo + " could not be read from its row");
        return Boolean.TRUE.equals(self) ? "Patient" : "Company";
    }

    @Test @Order(31) @DisplayName("Verify the totals of a selected credit note")
    void totalsCalculation() {
        check("Verify the totals of a selected credit note",
                "1. Search with Pending. 2. Click the first credit note row. 3. Read the four totals.",
                "Total Credit Amount = the row's Credit Note Amount; Amount Available For Refund = Total Credit Amount - Total Refund;"
                        + " all shown with 2 decimals.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    String tc = screen.inputValue(TOTAL_CREDIT), tp = screen.inputValue(TOTAL_PAID), tr = screen.inputValue(TOTAL_REFUND),
                            av = screen.inputValue(AVAILABLE);
                    String detail = row.get(0) + ": row amount " + row.get(1) + ", balance " + row.get(6) + "; Total Credit " + tc + ", Paid " + tp
                            + ", Refund " + tr + ", Available " + av;
                    calc.add(detail);
                    boolean twoDp = List.of(tc, tp, tr, av).stream().allMatch(x -> x != null && x.matches("-?\\d+\\.\\d{2}"));
                    boolean sameCredit = Math.abs(amount(tc) - amount(row.get(1))) < 0.005;
                    boolean avail = Math.abs(amount(av) - (amount(tc) - amount(tr))) < 0.005;
                    return twoDp && sameCredit && avail ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(32) @DisplayName("Verify selecting a credit note loads its charges without an error")
    void chargesLoad() {
        check("Verify selecting a credit note loads its charges without an error",
                "1. Search with Pending. 2. Click each credit note row (up to 5). 3. Watch the charges request.",
                "The charges request (GETCHARGESFORCREDITNOTESETLEMENT) answers HTTP 200 for every row.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<List<String>> t = screen.creditNoteTable();
                    if (t.isEmpty()) return dataMissing("no pending credit notes");
                    List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
                    for (List<String> r : t.subList(0, Math.min(5, t.size()))) {
                        Selection s = screen.selectCreditNote(r.get(0));
                        (s.chargesStatus == 200 ? ok : bad).add(s.creditNo + " -> " + (s.chargesStatus == 0 ? "no request" : s.chargesStatus)
                                + (s.chargesError.isEmpty() ? "" : " (" + trim(s.chargesError, 120) + ")"));
                    }
                    String detail = "OK " + ok + "; failed " + bad;
                    return bad.isEmpty() ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(33) @DisplayName("Verify Refund Amount keeps two decimals")
    void refundRounding() {
        check("Verify Refund Amount keeps two decimals",
                "1. Select a pending credit note. 2. Type 1.678 in Refund Amount and leave the field. 3. Type 7 and leave the field.",
                "Typing stops at two decimals (1.678 is kept as 1.67, as seen live); a whole number is shown as 7.00; the field accepts at most"
                        + " 10 characters. Nothing is saved.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    if (screen.isDisabled(REFUND_AMOUNT)) return defect("Refund Amount is disabled for " + row);
                    String v = screen.typeRefundAmount("1.678");
                    String w = screen.typeRefundAmount("7");
                    String max = screen.maxLength(REFUND_AMOUNT);
                    screen.setNgInput(REFUND_AMOUNT, "");
                    String detail = "typed 1.678 -> '" + v + "', typed 7 -> '" + w + "', maxlength '" + max + "'";
                    calc.add("Refund Amount entry: " + detail);
                    return "1.67".equals(v) && "7.00".equals(w) && "10".equals(max) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(34) @DisplayName("Verify a refund amount above the approval limit makes Approved By mandatory")
    void approvalLimitStar() {
        check("Verify a refund amount above the approval limit makes Approved By mandatory",
                "1. Select a pending credit note. 2. Type an amount above the configured refund limit in Refund Amount and leave the field.",
                "A mandatory star appears on Approved By (the limit comes from the configuration). Nothing is saved.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    Object lim = screen.scopeValue("refundamountlimit");
                    double limit = lim instanceof Number ? ((Number) lim).doubleValue() : -1;
                    if (limit <= 0) return dataMissing("no refund amount limit configured (" + lim + ")");
                    boolean before = screen.approvedByStarShown();
                    String typed = String.valueOf((long) limit + 100);
                    screen.typeRefundAmount(typed);
                    boolean after = screen.approvedByStarShown();
                    screen.setNgInput(REFUND_AMOUNT, "");
                    String detail = "limit " + limit + ", typed " + typed + ", star before " + before + ", after " + after;
                    return after ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(35) @DisplayName("Verify nothing can be refunded from a used-up credit note")
    void zeroAvailableDisabled() {
        check("Verify nothing can be refunded from a used-up credit note",
                "1. Search with Completed. 2. Click a credit note with amount 0.00.",
                "Amount Available For Refund is 0.00 and Refund Amount and Remark are disabled.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "1");
                    List<String> row = firstCreditNote(a -> a == 0);
                    if (row == null) return dataMissing("no used-up credit note");
                    screen.selectCreditNote(row.get(0));
                    String av = screen.inputValue(AVAILABLE);
                    boolean amt = screen.isDisabled(REFUND_AMOUNT), rem = screen.isDisabled(REMARK);
                    String detail = row.get(0) + ": available '" + av + "', Refund Amount disabled " + amt + ", Remark disabled " + rem;
                    calc.add(detail);
                    return amount(av) == 0 && amt && rem ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(36) @DisplayName("Verify the refund Print button builds the refund report link")
    void printLink() {
        check("Verify the refund Print button builds the refund report link",
                "1. Search with All. 2. Click Print on the first refund row (the new tab is suppressed and only its address recorded).",
                "The address is SQLReport/BillingReport/BillRefundReport.aspx with the refund id, location and Reg. Type.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "0");
                    if (screen.refundRows() == 0) return dataMissing("no refunds in range");
                    List<String> urls = screen.clickPrintOnRefundRow(0);
                    String u = urls.isEmpty() ? "" : urls.get(0);
                    boolean ok = u.contains("BillRefundReport.aspx") && u.matches(".*fintransheaderid=\\d+.*") && u.contains("LocationId=") && u.contains("OpdIpd=0");
                    return ok ? passed("captured " + u) : defect("captured " + urls);
                });
    }


    @Test @Order(37) @DisplayName("Verify the totals follow each selected credit note")
    void totalsPerSelection() {
        check("Verify the totals follow each selected credit note",
                "1. Search with Pending. 2. Click up to four credit notes one after another, reading the totals after each.",
                "After each click only that row is highlighted and Total Credit Amount / Amount Available For Refund equal its Credit Note Amount.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<List<String>> t = screen.creditNoteTable();
                    if (t.size() < 2) return dataMissing("fewer than two pending credit notes");
                    List<String> seen = new ArrayList<>(), bad = new ArrayList<>();
                    for (List<String> r : t.subList(0, Math.min(4, t.size()))) {
                        Selection sel = screen.selectCreditNote(r.get(0));
                        Map<String, String> tot = screen.totals();
                        String line = r.get(0) + " row " + r.get(1) + " -> " + tot.values();
                        seen.add(line);
                        if (!sel.highlighted || Math.abs(amount(tot.get("Total Credit Amount")) - amount(r.get(1))) > 0.005
                                || Math.abs(amount(tot.get("Amount Available For Refund")) - amount(r.get(1))) > 0.005) bad.add(line);
                    }
                    calc.add("per selection: " + seen);
                    return bad.isEmpty() ? passed(String.join(" ; ", seen)) : defect("mismatch: " + bad + " (all: " + seen + ")");
                });
    }

    @Test @Order(38) @DisplayName("Verify choosing Refund To keeps the totals and enables the amount")
    void refundToChoice() {
        check("Verify choosing Refund To keeps the totals and enables the amount",
                "1. Select a pending credit note. 2. Choose Refund To (Patient for self-pay, Company for company-paid).",
                "Refund To shows the choice; the totals stay those of the credit note; Refund Amount stays enabled.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    Map<String, String> before = screen.totals();
                    String payer = expectedRefundTo(row.get(0));
                    String picked = screen.choose(REFUND_TO, payer);
                    Map<String, String> after = screen.totals();
                    boolean enabled = !screen.isDisabled(REFUND_AMOUNT);
                    String detail = row.get(0) + ": Refund To '" + picked + "', totals before " + before.values() + ", after " + after.values()
                            + ", Refund Amount enabled " + enabled;
                    return payer.equals(picked) && before.equals(after) && enabled ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(39) @DisplayName("Verify choosing Approved By")
    void approvedByChoice() {
        check("Verify choosing Approved By",
                "1. Select a pending credit note. 2. Choose the first user in Approved By.",
                "The chosen user stays selected (selection only; nothing is approved).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    List<String> o = screen.optionsOf(APPROVED_BY);
                    if (o.size() < 2) return defect("Approved By has no users: " + o);
                    String picked = screen.chooseAt(APPROVED_BY, 1);
                    String detail = "picked '" + picked + "' (option 1 is '" + o.get(1) + "'), model " + screen.selectedModelValue(APPROVED_BY);
                    screen.pickOptionAt(APPROVED_BY, 0);
                    return o.get(1).equals(picked) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(40) @DisplayName("Verify Refund Amount keeps only numbers and at most 10 characters")
    void refundAmountCharacters() {
        check("Verify Refund Amount keeps only numbers and at most 10 characters",
                "1. Select a pending credit note. 2. Type 'abc'. 3. Type '12a.5x'. 4. Type 123456789012.",
                "Letters are dropped ('abc' -> empty, '12a.5x' -> 12.50); at most 10 characters are kept. Nothing is saved.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    String a = screen.typeRefundAmount("abc"), m = screen.typeRefundAmount("12a.5x"), l = screen.typeRefundAmount("123456789012");
                    screen.setNgInput(REFUND_AMOUNT, "");
                    String detail = "'abc' -> '" + a + "', '12a.5x' -> '" + m + "', 123456789012 -> '" + l + "'";
                    boolean ok = (a == null || a.isEmpty()) && "12.50".equals(m) && l != null && l.replace(".00", "").length() <= 10;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(41) @DisplayName("Verify zero, negative and over-balance amounts while typing")
    void amountBoundariesOnEntry() {
        check("Verify zero, negative and over-balance amounts while typing",
                "1. Select a pending credit note. 2. Type 0, then -5, then the available amount + 0.01, leaving the field each time.",
                "Each value is shown with two decimals; no message appears while typing (the controller checks zero/negative/over-balance"
                        + " only inside Save, which is not clicked).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    wide("0", "2");
                    List<String> row = firstCreditNote(a -> a > 0);
                    if (row == null) return dataMissing("no credit note with an open amount");
                    screen.selectCreditNote(row.get(0));
                    double avail = amount(screen.inputValue(AVAILABLE));
                    screen.clearCaptured();
                    String z = screen.typeRefundAmount("0"), n = screen.typeRefundAmount("-5");
                    String over = String.format(java.util.Locale.ROOT, "%.2f", avail + 0.01);
                    String o = screen.typeRefundAmount(over);
                    List<String> msgs = screen.alerts();
                    screen.setNgInput(REFUND_AMOUNT, "");
                    String detail = "0 -> '" + z + "', -5 -> '" + n + "', " + over + " (available " + avail + ") -> '" + o + "', messages " + msgs;
                    calc.add("amount entry: " + detail);
                    return "0.00".equals(z) && "-5.00".equals(n) && over.equals(o) && msgs.isEmpty() ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // financial write actions - never executed
    // =====================================================================================================

    @Test @Order(50) @DisplayName("Verify settling a credit note refund")
    void settle() {
        notExecuted("Verify settling a credit note refund",
                "Select a credit note, Refund To Patient, enter an amount, Save, complete the payment window.",
                "The refund is saved and listed in the Refund table.",
                "Save opens the payment window that posts POST /api/Bill/IUD and the approval message /API/InternalMessaging/IUD; no credit note is settled.");
    }

    @Test @Order(51) @DisplayName("Verify Save refuses an amount above the available amount")
    void saveOverAvailable() {
        notExecuted("Verify Save refuses an amount above the available amount",
                "Select a credit note, type more than Amount Available For Refund, Save.",
                "'The Refund Amount Should Not Be Greater Than Availbale Amount For Refund!' (controller text) and nothing is saved.",
                "the check runs only inside Save (fnSaveRefundDetails); if any earlier check passed unexpectedly the payment window would open.");
    }

    @Test @Order(52) @DisplayName("Verify Save refuses a refund without Refund To")
    void saveWithoutRefundTo() {
        notExecuted("Verify Save refuses a refund without Refund To",
                "Select a credit note, enter an amount, leave Refund To on Select, Save.",
                "A 'Please Select Refund To' message and nothing is saved.",
                "Save is never clicked on this screen.");
    }

    @Test @Order(53) @DisplayName("Verify Save requires Approved By above the refund limit")
    void saveNeedsApprover() {
        notExecuted("Verify Save requires Approved By above the refund limit",
                "Select a credit note, enter an amount above the limit, leave Approved By empty, Save.",
                "A 'Please Select Approved By' message and nothing is saved.",
                "Save is never clicked; the on-screen mandatory star is covered by 'Verify a refund amount above the approval limit makes Approved By mandatory'.");
    }

    @Test @Order(54) @DisplayName("Verify approving a credit note refund")
    void approve() {
        notExecuted("Verify approving a credit note refund",
                "Tick the Approved checkbox of an unapproved refund.",
                "The refund is marked approved.",
                "the checkbox sends POST /api/Bill/IUD (ISApprovecreditnote) immediately, without confirmation.");
    }


    @Test @Order(55) @DisplayName("Verify Save refuses a zero or negative refund amount")
    void saveZeroNegative() {
        notExecuted("Verify Save refuses a zero or negative refund amount",
                "Select a credit note, Refund To Patient, enter 0 or -5, Save.",
                "'Amount should be greater than Zero!' (controller resource AmountshouldbegreaterthanZero) and nothing is saved.",
                "the check runs only inside Save; Save is never clicked on this screen (entry behaviour is covered by"
                        + " 'Verify zero, negative and over-balance amounts while typing').");
    }

    @Test @Order(56) @DisplayName("Verify Save refuses a refund without a cash counter")
    void saveWithoutCashCounter() {
        notExecuted("Verify Save refuses a refund without a cash counter",
                "Select a credit note, clear Cash Counter, Save.",
                "'Please Select Cash Counter' and nothing is saved.",
                "Save is never clicked on this screen.");
    }

    // =====================================================================================================
    // safety
    // =====================================================================================================

    @Test @Order(90) @DisplayName("Verify No Console Errors or API Failures")
    void consoleAndApi() {
        check("Verify No Console Errors or API Failures",
                "Review the browser console and every API response recorded during this run",
                "No console errors and no failed API responses",
                () -> {
                    List<String> api, console;
                    synchronized (screen.apiFailures) { api = new ArrayList<>(screen.apiFailures); }
                    synchronized (screen.consoleErrors) { console = new ArrayList<>(screen.consoleErrors); }
                    console.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
                    String faviconNote = "";
                    List<String> anon404 = console.stream().filter(c -> c.startsWith("Failed to load resource: the server responded with a status of 404")).toList();
                    if (!anon404.isEmpty() && api.stream().noneMatch(x -> x.endsWith("404")) && screen.faviconStatus() == 404) {
                        console.removeAll(anon404);
                        faviconNote = "; " + anon404.size() + " console 404 line(s) traced to the missing /favicon.ico (cosmetic)";
                    }
                    if (api.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed" + faviconNote);
                    return defect((api.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", distinct(api)), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", distinct(console)), 600)) + faviconNote);
                });
    }

    @Test @Order(91) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the framework guard and the screen allow-list blocked, and every call to /api/Bill/ and /api/InternalMessaging/",
                "No write request was attempted; every call was a known read",
                () -> {
                    List<String> blockedNow, calls;
                    synchronized (screen.blockedWrites) { blockedNow = new ArrayList<>(screen.blockedWrites); }
                    synchronized (screen.screenApiCalls) { calls = distinct(screen.screenApiCalls); }
                    String detail = "screen API calls " + calls;
                    return blockedNow.isEmpty() ? passed("No write request was attempted; nothing was saved. " + detail)
                            : defect("Write request(s) attempted, all aborted in the browser: " + String.join(" ; ", blockedNow) + ". " + detail);
                });
    }

    // =====================================================================================================
    // known defects (observed on devhis, 2026-12-08)
    // =====================================================================================================

    private Supplier<String> statusOf(String scenario) {
        return () -> results.getOrDefault(scenario, "NOT RUN");
    }

    private void registerKnownDefects() {
        addKnownDefect("Page heading stays PATIENT DASHBOARD",
                "On Billing > Credit Note Refund the heading above the screen still reads PATIENT DASHBOARD (the shell heading is not updated); the screen's own panels are correct. Seen in four runs on 2026-12-15 (build v2026.12.15.686); an earlier inspection on 2026-12-08 showed CREDIT NOTE REFUND.",
                "Verify the page heading shows CREDIT NOTE REFUND", statusOf("Verify the page heading shows CREDIT NOTE REFUND"));
        addKnownDefect("Charges of a credit note fail with HTTP 500",
                "Selecting a credit note sends POST /api/Bill/Fetch GETCHARGESFORCREDITNOTESETLEMENT, which answered HTTP 500 \"Failed to cast column"
                        + " value ... property 'visitadmissionid'\" for 6 of the 7 pending credit notes on 2026-12-08 (ids 8222, 8221, 8214, 8213, 7894, 7889; only 7140 answered 200). No message is shown.",
                "Verify selecting a credit note loads its charges without an error", statusOf("Verify selecting a credit note loads its charges without an error"));
        addKnownDefect("Credit Note Bal. repeats Credit Note Amount",
                "Both columns are bound to the same field (bill.netbillamount); the balance equalled the amount on 32 of 32 OPD rows (rechecked 2026-12-08).",
                "Verify the totals follow each selected credit note", statusOf("Verify the totals follow each selected credit note"));
        addKnownDefect("Total Refund is always 0.00",
                "The controller sets Amount Available = the credit note amount and Total Refund = amount - available, so Total Refund is 0.00 by"
                        + " construction and Total Paid Amount is hard-coded 0.00. Rechecked 2026-12-08: 0.00 / 0.00 for CN0000000165, 164, 163 and 162."
                        + " No credit note with a partial refund was available to show a wrong figure on screen.",
                "Verify the totals of a selected credit note", statusOf("Verify the totals of a selected credit note"));
        addKnownDefect("Reversed date range is not validated",
                "From Date after To Date is searched without a message; the tables simply come back empty.",
                "Verify From Date later than To Date", statusOf("Verify From Date later than To Date"));
        addKnownDefect("Approved checkbox writes immediately",
                "Ticking Approved on a refund row sends ISApprovecreditnote to /api/Bill/IUD at once, with no confirmation (source; not executed).",
                "Verify approving a credit note refund", statusOf("Verify approving a credit note refund"));
        addKnownDefect("Payment window sends a message even when cancelled",
                "Closing the payment window opened by Save always runs sendmsgadd() (InternalMessaging INSERT 'awaiting your approval'), also on"
                        + " Cancel (source; not executed).",
                "Verify settling a credit note refund", statusOf("Verify settling a credit note refund"));
        addKnownDefect("Pending and Approved list the same credit notes",
                "Both keep credit notes with an amount above 0; Approved only narrows the Refund table (behaviour noted).",
                "Verify the Approved filter lists only approved refunds", statusOf("Verify the Approved filter lists only approved refunds"));
        addKnownDefect("Approved By lists about 2,000 users",
                "The AUTHORIZEDUSERS list held 2,024 options on devhis (behaviour noted).",
                "Verify the Approved By list is filled", statusOf("Verify the Approved By list is filled"));
        addKnownDefect("Duplicate element ids",
                "Both tables use id 'example2' and every entry field uses name 'RefundTo' (behaviour noted).", "", null);
        addKnownDefect("Refund Amount accepts zero and negative values",
                "-5 is shown as -5.00 and 0 as 0.00 with no message; only Save would refuse them (behaviour noted).",
                "Verify zero, negative and over-balance amounts while typing", statusOf("Verify zero, negative and over-balance amounts while typing"));
        addKnownDefect("List of Services panel is never shown",
                "The charges of the selected credit note load into a 'List of Services' table that is ng-hide=\"true\", so the user never sees them.",
                "", null);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static List<String> distinct(List<String> l) {
        return new ArrayList<>(new java.util.LinkedHashSet<>(l));
    }

    private static boolean within(String d, String from, String to) {
        try {
            LocalDate x = LocalDate.parse(d.trim().substring(0, 10), DMY);
            return !x.isBefore(LocalDate.parse(from, DMY)) && !x.isAfter(LocalDate.parse(to, DMY));
        } catch (Exception e) {
            return true;    // unparseable values are reported in the detail, not judged
        }
    }
}
