package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.ChargeConversionPage;
import com.kpj.pages.Billing_page.ChargeConversionPage.ConvertCheck;
import com.kpj.pages.Billing_page.ChargeConversionPage.Lookup;
import com.kpj.pages.Billing_page.ChargeConversionPage.PopupSearch;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.kpj.pages.Billing_page.ChargeConversionPage.*;

/**
 * Billing &gt; Charge Conversion - READ-ONLY functional scenarios derived from the live inspection of 2026-12-08 (devhis build
 * v2026.12.07.637) and the screen's controller source. The screen has <b>no tab control</b>: patient block, services grid, Convert and
 * Cancel. One JUnit test per behaviour, one report row each; report {@code test-output/reports/Billing_Charge_Conversion.html}.
 *
 * <p><b>Safety.</b> The framework write guard is installed and proven before login; this class adds the screen allow-list (only
 * {@code /api/ChargeConversion/Fetch GetServices} may reach the screen's API; {@code IUD} is aborted). Convert is clicked only for its
 * three client-side checks, and only after the page proves the controller will stop before the write. Converting charges is BLOCKED.</p>
 *
 * <p><b>Data</b> (override with -D or environment): {@code cc.mrn} / CC_MRN = 1100338643 (OPD visit OP-00000627, payors AIA BHD.
 * (INDIVIDUAL) and SELFPAY, 2 services under AIA); {@code cc.selfMrn} / CC_SELF_MRN = 1100339667 (one payor, service MR1000 with tax);
 * {@code cc.largeMrn} / CC_LARGE_MRN = PRN-1000-1338525 (39 services); {@code cc.invalidMrn} / CC_INVALID_MRN = 9999999999.</p>
 */
@DisplayName("Billing - Charge Conversion (read-only)")
public class ChargeConversionTest extends ReadOnlyScenarioTestBase<ChargeConversionPage> {

    private static final String BLOCK = "BLOCKED – Financial write action restricted";
    private static final String MRN_MAIN = cfg("cc.mrn", "CC_MRN", "1100338643");
    private static final String MRN_SELF = cfg("cc.selfMrn", "CC_SELF_MRN", "1100338959");
    private static final String MRN_LARGE = cfg("cc.largeMrn", "CC_LARGE_MRN", "PRN-1000-1338525");
    private static final String MRN_INVALID = cfg("cc.invalidMrn", "CC_INVALID_MRN", "9999999999");

    private String openProblem = "not opened yet";
    private final Map<String, String> results = new LinkedHashMap<>();
    private final List<String> inspection = new ArrayList<>();
    private final List<String> calc = new ArrayList<>();

    public ChargeConversionTest() {
        super("Billing_Charge Conversion");
        // plain report: descriptive names only - no row numbers, "Step N" captions or step_N.png labels
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",Billing_Charge_Conversion");
        useTemplateReport("Charge Conversion - live inspection 2026-12-08 (patient block, services grid, Convert checks)");
        registerKnownDefects();
    }

    private static String cfg(String prop, String env, String dflt) {
        String v = cfgValue(prop, env);
        return v == null || v.isBlank() ? dflt : v.trim();
    }

    @Override protected ChargeConversionPage createScreen(Page page) { return new ChargeConversionPage(page); }
    @Override protected String reportTitle() { return "Billing - Charge Conversion"; }
    @Override protected String reportModule() { return "Billing > Charge Conversion (#/ChargeConversion, ChargeConversionController)"; }
    @Override protected String reportNote() {
        return "Read-only checks of patient lookup (MRN, Enter, Search Patient window, Reg. Type), Payor / Convert Sponsor, the services grid"
                + " (columns, amounts, ticks, Select All, long list), Convert's three client-side checks and Cancel. No charge is converted:"
                + " the conversion (UpdateChargeConversion) is BLOCKED.";
    }
    @Override protected String dataSummary() {
        return "patients: main " + MRN_MAIN + ", single-payor " + MRN_SELF + ", large " + MRN_LARGE + ", unknown " + MRN_INVALID;
    }

    @BeforeAll
    void installScreenAllowList() {
        if (screen != null) screen.installScreenAllowList();
    }

    @AfterAll
    void addResultBreakdown() {
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios.");
        addSummary("Inspection summary", "No tab control. Patient block: banner, MRN (Enter searches), Find Patient, Search Patient window,"
                + " Reg. Type OPD/IPD (clears the form), OPD / IPD No. (from the visit), Payor and Convert Sponsor (the visit's payors). Hidden:"
                + " Rate Modify / Bill Modify. Grid: Select All + 12 columns, all amount inputs disabled, no sorting or paging. Buttons:"
                + " Convert (3 client checks, then IUD UpdateChargeConversion with no confirmation), Cancel (clears in the browser)."
                + (inspection.isEmpty() ? "" : " This run: " + String.join("; ", inspection)));
        addSummary("Calculation checks", calc.isEmpty() ? "none ran" : String.join(" ; ", calc));
        addSummary("API classification", "READ (allowed): /api/patientregistration/FetchPatientData [GetPatientInfo, GetReceivableByOPDNo],"
                + " /api/patientregistration/Fetch [GetSponserByVisit], /api/ChargeConversion/Fetch [GetServices], CommonDropdown lists."
                + " WRITE (aborted): /api/ChargeConversion/IUD [UpdateChargeConversion]. Screen API calls this run: "
                + (screen == null || screen.screenApiCalls.isEmpty() ? "none" : trim(String.join(" ; ", distinct(screen.screenApiCalls)), 900)));
        addSummary("Blocked / unverified workflow steps", results.entrySet().stream().filter(e -> "BLOCKED".equals(e.getValue()))
                .map(Map.Entry::getKey).reduce((a, b) -> a + " ; " + b).orElse("none"));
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

    private void notExecuted(String name, String steps, String expected, String reason) {
        step(page, name, "Steps: " + steps, expected, BLOCK + ": " + reason, "BLOCKED");
        results.put(name, "BLOCKED");
        Assumptions.abort(BLOCK + ": " + reason);
    }

    /** Record a scenario that was not executed for a reason other than a write restriction (status BLOCKED or SKIPPED). */
    private void pending(String name, String steps, String expected, String status, String reason) {
        step(page, name, "Steps: " + steps, expected, status + " - " + reason, status);
        results.put(name, status);
        Assumptions.abort(status + " - " + reason);
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    private String[] requireScreen() {
        if (screen.onScreen()) { screen.dismissModals(); return null; }
        openProblem = screen.navigate();
        return openProblem.isEmpty() ? null : blocked("Charge Conversion is not open - " + openProblem);
    }

    private String[] requireFresh() {
        String p = screen.reopen();
        return p.isEmpty() ? null : blocked("Charge Conversion did not reopen - " + p);
    }

    /** Fresh screen with a patient loaded; null when ready, else the result to return. */
    private String[] requirePatient(String mrn) {
        String[] b = requireFresh(); if (b != null) return b;
        Lookup l = screen.findPatient(mrn);
        if (l.patientStatus == 200 && screen.rowCount() == 0 && l.alerts.stream().anyMatch(x -> x.toLowerCase().contains("not found"))) {
            // the same patient may have loaded earlier in this run: look once more from a fresh screen and keep the evidence
            String first = l.toString();
            b = requireFresh(); if (b != null) return b;
            l = screen.findPatient(mrn);
            inspection.add("MRN " + mrn + " first lookup: " + first + "; second lookup from a fresh screen: " + l);
        }
        if (l.patientStatus != 200) return dataMissing("patient " + mrn + " could not be loaded - " + l);
        if (screen.rowCount() == 0) return dataMissing("patient " + mrn + " has no services under the default payor - " + l);
        return null;
    }

    private static double num(String s) {
        try { return Double.parseDouble(s == null ? "" : s.replace(",", "").trim()); } catch (Exception e) { return Double.NaN; }
    }

    // =====================================================================================================
    // screen
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the Charge Conversion screen opens")
    void screenLoad() {
        check("Verify the Charge Conversion screen opens",
                "1. Open Billing > Charge Conversion.",
                "CHARGE CONVERSION opens at #/ChargeConversion with MRN, Find Patient, Search Patient, OPD/IPD, OPD / IPD No., Payor,"
                        + " Convert Sponsor, Select All, Convert and Cancel, without a message.",
                () -> {
                    openProblem = screen.navigate();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    // right after login the dashboard can still write its own heading over the first screen opened: open the screen once more then
                    if (!screen.waitForHeader("CHARGE CONVERSION", 10000)) { screen.navigate(); screen.waitForHeader("CHARGE CONVERSION", 10000); }
                    List<String> missing = new ArrayList<>();
                    screen.controls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> alerts = screen.alerts();
                    String detail = "title '" + screen.title() + "' at " + screen.routeHash() + ", labels " + screen.labels()
                            + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
                    if (!screen.title().equalsIgnoreCase("CHARGE CONVERSION")) return defect("Unexpected title - " + detail);
                    if (!missing.isEmpty()) return defect("Missing: " + missing + " - " + detail);
                    return alerts.isEmpty() ? passed(detail) : defect("A message was raised on load - " + detail);
                });
    }

    @Test @Order(2) @DisplayName("Verify the default values")
    void defaults() {
        check("Verify the default values",
                "1. Open the screen fresh. 2. Read Reg. Type, MRN, OPD / IPD No., Payor, Convert Sponsor, the grid and Select All.",
                "OPD is selected; MRN, OPD / IPD No., Payor and Convert Sponsor are empty; the grid has no rows; Select All is unticked.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    String detail = "Reg. Type '" + screen.regType() + "', MRN '" + screen.mrn() + "', OPD No. '" + screen.opdNo() + "', Payor '"
                            + screen.selectedOf(PAYOR) + "', Convert Sponsor '" + screen.selectedOf(CONVERT_SPONSOR) + "', rows " + screen.rowCount()
                            + ", Select All " + screen.selectAllTicked();
                    boolean ok = "0".equals(screen.regType()) && screen.mrn().isEmpty() && screen.opdNo().isEmpty() && screen.selectedOf(PAYOR).isEmpty()
                            && screen.selectedOf(CONVERT_SPONSOR).isEmpty() && screen.rowCount() == 0 && !screen.selectAllTicked();
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(3) @DisplayName("Verify the services grid columns")
    void gridColumns() {
        check("Verify the services grid columns",
                "1. Look at the services grid headers.",
                "Select All checkbox and columns " + GRID_HEADERS + ".",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> h = screen.gridHeaders();
                    boolean selectAll = screen.exists(SELECT_ALL);
                    return h.containsAll(GRID_HEADERS) && selectAll ? passed("headers " + h + ", Select All present") : defect("headers " + h + ", Select All " + selectAll);
                });
    }

    @Test @Order(4) @DisplayName("Verify OPD / IPD No. is read from the visit, not typed")
    void opdNoField() {
        check("Verify OPD / IPD No. is read from the visit, not typed",
                "1. Search " + MRN_MAIN + ". 2. Read OPD / IPD No. and its maximum length.",
                "OPD / IPD No. shows the visit number returned for the patient (it has no search action); maxlength 14.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    String no = screen.opdNo();
                    Object max = page.evaluate("(root) => { const e=document.querySelector(root+\" input[ng-model='ChargeConversion.OPDNo']\"); return e ? e.getAttribute('maxlength') : null; }", ROOT);
                    String detail = "OPD / IPD No. '" + no + "', maxlength " + max;
                    inspection.add(MRN_MAIN + " visit " + no);
                    return !no.isEmpty() && "14".equals(String.valueOf(max)) ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // patient lookup
    // =====================================================================================================

    @Test @Order(10) @DisplayName("Verify Find Patient with a blank MRN is refused")
    void blankMrn() {
        check("Verify Find Patient with a blank MRN is refused",
                "1. Leave MRN empty. 2. Click Find Patient.",
                "'Please Enter MRN No.' and no patient request is sent.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    Lookup l = screen.findPatient("");
                    boolean msg = l.alerts.stream().anyMatch(a -> a.toLowerCase().contains("please enter") && a.toLowerCase().contains("mrn"));
                    return msg && l.patientStatus == 0 ? passed(l.toString()) : defect(l.toString());
                });
    }

    @Test @Order(11) @DisplayName("Verify an unknown MRN shows Patient Not Found")
    void unknownMrn() {
        check("Verify an unknown MRN shows Patient Not Found",
                "1. Enter MRN " + MRN_INVALID + ". 2. Click Find Patient.",
                "'Patient Not Found'; no services are listed.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    Lookup l = screen.findPatient(MRN_INVALID);
                    boolean msg = l.alerts.stream().anyMatch(a -> a.toLowerCase().contains("patient not found"));
                    String detail = l + ", rows " + screen.rowCount();
                    return msg && screen.rowCount() == 0 && l.servicesStatus == 0 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(12) @DisplayName("Verify Find Patient loads the patient, payor and services")
    void findPatient() {
        check("Verify Find Patient loads the patient, payor and services",
                "1. Enter MRN " + MRN_MAIN + ". 2. Click Find Patient.",
                "The banner shows the patient's MRN; OPD / IPD No. is filled; Payor shows the visit's first payor; the grid lists the services"
                        + " returned for that payor.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    Lookup l = screen.findPatient(MRN_MAIN);
                    String banner = screen.bannerText();
                    String detail = l + ", banner '" + trim(banner, 120) + "', OPD No. '" + screen.opdNo() + "', Payor '" + screen.selectedOf(PAYOR)
                            + "', grid rows " + screen.rowCount();
                    inspection.add("Find Patient " + MRN_MAIN + ": " + l);
                    if (l.patientStatus != 200) return defect(detail);
                    if (l.services == 0) return dataMissing("no services for " + MRN_MAIN + " - " + detail);
                    boolean ok = banner.contains(MRN_MAIN) && !screen.opdNo().isEmpty() && !screen.selectedOf(PAYOR).isEmpty()
                            && l.servicesStatus == 200 && screen.rowCount() == l.services;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(13) @DisplayName("Verify pressing Enter in MRN searches")
    void enterKey() {
        check("Verify pressing Enter in MRN searches",
                "1. Type " + MRN_MAIN + " in MRN. 2. Press Enter.",
                "The patient and services load as with Find Patient.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    Lookup l = screen.findPatientWithEnter(MRN_MAIN);
                    String detail = l + ", banner MRN shown " + screen.bannerText().contains(MRN_MAIN) + ", rows " + screen.rowCount();
                    return l.patientStatus == 200 && screen.bannerText().contains(MRN_MAIN) && screen.rowCount() > 0 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(14) @DisplayName("Verify the Search Patient window opens and closes")
    void patientWindowOpens() {
        check("Verify the Search Patient window opens and closes",
                "1. Click Search Patient. 2. Close the window with ×.",
                "The 'Patient Search' window opens with its search fields and Search button, and closes again.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    String title = screen.openPatientSearch();
                    boolean open = screen.patientSearchOpen();
                    screen.closePatientSearch();
                    boolean closed = !screen.patientSearchOpen();
                    String detail = "heading '" + title + "', open " + open + ", closed afterwards " + closed;
                    return title.toLowerCase().contains("patient search") && open && closed ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(15) @DisplayName("Verify the Search Patient window finds a patient by MRN")
    void patientWindowSearch() {
        check("Verify the Search Patient window finds a patient by MRN",
                "1. Click Search Patient. 2. Untick the Visit Date filter (it defaults to today). 3. Enter MRN " + MRN_MAIN + ". 4. Search.",
                "The patient is listed with a Select button.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    if (screen.openPatientSearch().isEmpty()) return defect("the Patient Search window did not open");
                    PopupSearch s = screen.searchInPatientWindow(MRN_MAIN, true);
                    screen.closePatientSearch();
                    inspection.add("Patient Search window: " + s);
                    boolean ok = s.status == 200 && s.rows > 0 && s.rowTexts.stream().allMatch(t -> t.contains(MRN_MAIN));
                    return ok ? passed(s + " " + s.rowTexts) : defect(s + " " + s.rowTexts);
                });
    }

    @Test @Order(16) @DisplayName("Verify the Search Patient window with its default Visit Date filter")
    void patientWindowDefaultFilter() {
        check("Verify the Search Patient window with its default Visit Date filter",
                "1. Click Search Patient. 2. Enter MRN " + MRN_MAIN + " leaving the default Visit Date filter (today) ticked. 3. Search.",
                "The search runs; a patient without a visit today is not listed and a 'Record not found' message is shown.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    if (screen.openPatientSearch().isEmpty()) return defect("the Patient Search window did not open");
                    PopupSearch s = screen.searchInPatientWindow(MRN_MAIN, false);
                    screen.closePatientSearch();
                    if (!s.visitDateWasTicked) return passed("Visit Date filter not ticked by default - " + s);
                    boolean ok = s.status == 200 && (s.rows > 0 || s.alerts.stream().anyMatch(a -> a.toLowerCase().contains("not found")));
                    return ok ? passed(s.toString()) : defect(s.toString());
                });
    }

    @Test @Order(17) @DisplayName("Verify the Search Patient window lists each visit once")
    void patientWindowDuplicates() {
        check("Verify the Search Patient window lists each visit once",
                "1. Search Patient window, Visit Date unticked, MRN " + MRN_MAIN + ". 2. Compare the result rows.",
                "No two result rows are identical.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    if (screen.openPatientSearch().isEmpty()) return defect("the Patient Search window did not open");
                    PopupSearch s = screen.searchInPatientWindow(MRN_MAIN, true);
                    screen.closePatientSearch();
                    if (s.rows <= 0) return dataMissing("no result rows - " + s);
                    long distinct = s.rowTexts.stream().distinct().count();
                    String detail = s.rows + " row(s), " + distinct + " distinct: " + s.rowTexts;
                    return distinct == s.rowTexts.size() ? passed(detail) : defect("duplicate result rows - " + detail);
                });
    }

    @Test @Order(18) @DisplayName("Verify selecting a patient in the Search Patient window fills the screen")
    void patientWindowSelect() {
        check("Verify selecting a patient in the Search Patient window fills the screen",
                "1. Search Patient window, Visit Date unticked, MRN " + MRN_MAIN + ", Search. 2. Click Select on the first row.",
                "The window closes; MRN, banner, OPD / IPD No. and Payor are filled and the services are listed.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    if (screen.openPatientSearch().isEmpty()) return defect("the Patient Search window did not open");
                    PopupSearch s = screen.searchInPatientWindow(MRN_MAIN, true);
                    if (s.rows <= 0) { screen.closePatientSearch(); return dataMissing("no result rows - " + s); }
                    Lookup l = screen.selectFirstFromPatientWindow();
                    boolean bannerShown = screen.waitForBanner(MRN_MAIN, 8000);
                    String detail = l + ", banner shows MRN " + bannerShown + ", window open " + screen.patientSearchOpen() + ", MRN '" + screen.mrn() + "', OPD No. '" + screen.opdNo()
                            + "', Payor '" + screen.selectedOf(PAYOR) + "', rows " + screen.rowCount();
                    boolean ok = !screen.patientSearchOpen() && MRN_MAIN.equals(screen.mrn()) && screen.bannerText().contains(MRN_MAIN)
                            && !screen.opdNo().isEmpty() && !screen.selectedOf(PAYOR).isEmpty() && l.servicesStatus == 200 && screen.rowCount() == l.services;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(19) @DisplayName("Verify switching Reg. Type clears the form")
    void regTypeClears() {
        check("Verify switching Reg. Type clears the form",
                "1. Load " + MRN_MAIN + ". 2. Click IPD. 3. Click OPD.",
                "Each switch empties MRN, banner, OPD / IPD No., Payor, Convert Sponsor and the grid; the clicked radio stays selected.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    screen.clickRegType("1");
                    String ipd = "IPD: radio '" + screen.regType() + "', MRN '" + screen.mrn() + "', OPD No. '" + screen.opdNo() + "', Payor '"
                            + screen.selectedOf(PAYOR) + "', rows " + screen.rowCount();
                    boolean ipdOk = "1".equals(screen.regType()) && screen.mrn().isEmpty() && screen.opdNo().isEmpty() && screen.bannerText().isEmpty()
                            && screen.selectedOf(PAYOR).isEmpty() && screen.rowCount() == 0;
                    screen.clickRegType("0");
                    boolean opdOk = "0".equals(screen.regType()) && screen.rowCount() == 0 && screen.mrn().isEmpty();
                    String detail = ipd + "; back to OPD: radio '" + screen.regType() + "', rows " + screen.rowCount();
                    return ipdOk && opdOk ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // payor and convert sponsor
    // =====================================================================================================

    @Test @Order(20) @DisplayName("Verify Payor and Convert Sponsor list the visit's payors")
    void payorLists() {
        check("Verify Payor and Convert Sponsor list the visit's payors",
                "1. Load " + MRN_MAIN + ". 2. Read the Payor and Convert Sponsor options.",
                "Payor lists the visit's payors with the first one selected; Convert Sponsor offers the same payors after an empty entry,"
                        + " with nothing selected.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    List<String> p = screen.optionsOf(PAYOR).stream().filter(x -> !x.isEmpty()).toList(), c = screen.optionsOf(CONVERT_SPONSOR);
                    List<String> cNoBlank = c.stream().filter(x -> !x.isEmpty()).toList();
                    String detail = "Payor " + p + " (selected '" + screen.selectedOf(PAYOR) + "'), Convert Sponsor " + c + " (selected '"
                            + screen.selectedOf(CONVERT_SPONSOR) + "')";
                    inspection.add("payors of " + MRN_MAIN + ": " + p);
                    if (p.size() < 2) return dataMissing("the visit has fewer than two payors - " + detail);
                    boolean ok = !screen.selectedOf(PAYOR).isEmpty() && cNoBlank.equals(p) && screen.selectedOf(CONVERT_SPONSOR).isEmpty();
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(21) @DisplayName("Verify changing Payor reloads the services of that payor")
    void payorChange() {
        check("Verify changing Payor reloads the services of that payor",
                "1. Load " + MRN_MAIN + ". 2. Choose the other payor in Payor.",
                "The services are fetched again for the chosen payor and the grid shows exactly the returned services.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    List<String> p = screen.optionsOf(PAYOR);
                    String current = screen.selectedOf(PAYOR);
                    String other = p.stream().filter(x -> !x.isEmpty() && !x.equals(current)).findFirst().orElse("");
                    if (other.isEmpty()) return dataMissing("no second payor - " + p);
                    int before = screen.rowCount();
                    Lookup l = screen.choosePayor(other);
                    String detail = current + " (" + before + " rows) -> " + screen.selectedOf(PAYOR) + ": " + l + ", grid rows " + screen.rowCount();
                    return other.equals(screen.selectedOf(PAYOR)) && l.servicesStatus == 200 && screen.rowCount() == l.services ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(22) @DisplayName("Verify choosing a Convert Sponsor")
    void convertSponsorChoice() {
        check("Verify choosing a Convert Sponsor",
                "1. Load " + MRN_MAIN + ". 2. Choose the payor that is not the current Payor in Convert Sponsor.",
                "The sponsor stays selected; the grid and Payor are unchanged; no request is needed.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    String payor = screen.selectedOf(PAYOR);
                    String target = screen.optionsOf(CONVERT_SPONSOR).stream().filter(x -> !x.isEmpty() && !x.equals(payor)).findFirst().orElse("");
                    if (target.isEmpty()) return dataMissing("no other sponsor");
                    int rows = screen.rowCount(), calls = screen.screenApiCalls.size();
                    String got = screen.chooseConvertSponsor(target);
                    String detail = "Convert Sponsor '" + got + "', Payor '" + screen.selectedOf(PAYOR) + "', rows " + rows + " -> " + screen.rowCount()
                            + ", screen API calls added " + (screen.screenApiCalls.size() - calls);
                    return target.equals(got) && payor.equals(screen.selectedOf(PAYOR)) && rows == screen.rowCount() ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // services grid
    // =====================================================================================================

    @Test @Order(30) @DisplayName("Verify service amounts cannot be edited")
    void amountsLocked() {
        check("Verify service amounts cannot be edited",
                "1. Load " + MRN_MAIN + ". 2. Check Unit Purchase Price, Self Amt. and Company Amt. in every row and the Rate Modify / Bill"
                        + " Modify options.",
                "As inspected: every amount input is disabled and Rate Modify / Bill Modify are not shown.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    List<String> editable = new ArrayList<>();
                    for (Map<String, String> r : screen.rows()) {
                        for (String h : List.of("Unit Purchase Price", "Self Amt.", "Company Amt."))
                            if (!r.get("__disabled").contains(h)) editable.add(r.get("Service Code") + " " + h);
                    }
                    boolean rm = screen.isShown(RATE_MODIFY), bm = screen.isShown(BILL_MODIFY);
                    String detail = "editable amount inputs " + editable + ", Rate Modify shown " + rm + ", Bill Modify shown " + bm;
                    return editable.isEmpty() && !rm && !bm ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(31) @DisplayName("Verify Total Amount equals Unit Purchase Price times Quantity")
    void totalCalc() {
        check("Verify Total Amount equals Unit Purchase Price times Quantity",
                "1. Load " + MRN_LARGE + " (many services). 2. Compare Total Amount with Unit Purchase Price x Quantity per row.",
                "Every row matches to 0.01.",
                () -> rowRule(MRN_LARGE, "Total = Price x Qty", r -> num(r.get("Unit Purchase Price")) * num(r.get("Quantity")), "Total Amount"));
    }

    @Test @Order(32) @DisplayName("Verify Net Amount equals Total minus Discount plus Tax")
    void netCalc() {
        check("Verify Net Amount equals Total minus Discount plus Tax",
                "1. Load " + MRN_SELF + " and " + MRN_LARGE + ". 2. Compare Net Amount with Total Amount - Discount Amount + Tax Amount per row"
                        + " (the screen's own ServiceRowTotal formula).",
                "Every row matches to 0.01.",
                () -> {
                    String[] a = rowRule(MRN_SELF, "Net = Total - Discount + Tax",
                            r -> num(r.get("Total Amount")) - num(r.get("Discount Amount")) + num(r.get("Tax Amount")), "Net Amount");
                    String[] c = rowRule(MRN_LARGE, "Net = Total - Discount + Tax",
                            r -> num(r.get("Total Amount")) - num(r.get("Discount Amount")) + num(r.get("Tax Amount")), "Net Amount");
                    if ("FAIL".equals(a[0]) || "FAIL".equals(c[0])) return new String[]{"FAIL", a[1] + " || " + c[1]};
                    if ("SKIPPED".equals(a[0]) && "SKIPPED".equals(c[0])) return a;
                    return passed(a[1] + " || " + c[1]);
                });
    }

    @Test @Order(33) @DisplayName("Verify Self Amt. plus Company Amt. equals Net Amount")
    void splitCalc() {
        check("Verify Self Amt. plus Company Amt. equals Net Amount",
                "1. Load " + MRN_LARGE + ". 2. Compare Self Amt. + Company Amt. with Net Amount per row.",
                "Every row matches to 0.01.",
                () -> rowRule(MRN_LARGE, "Self + Company = Net", r -> num(r.get("Self Amt.")) + num(r.get("Company Amt.")), "Net Amount"));
    }

    private String[] rowRule(String mrn, String rule, java.util.function.Function<Map<String, String>, Double> f, String column) {
        String[] b = requirePatient(mrn); if (b != null) return b;
        List<Map<String, String>> rows = screen.rows();
        List<String> bad = new ArrayList<>();
        for (Map<String, String> r : rows) {
            double want = f.apply(r), got = num(r.get(column));
            if (Double.isNaN(want) || Double.isNaN(got) || Math.abs(want - got) > 0.005)
                bad.add(r.get("Service Code") + " " + column + " " + r.get(column) + " vs " + String.format(java.util.Locale.ROOT, "%.2f", want));
        }
        String detail = mrn + " " + rule + ": " + rows.size() + " row(s), " + bad.size() + " mismatch(es)" + (bad.isEmpty() ? "" : " " + bad);
        calc.add(detail);
        return bad.isEmpty() ? passed(detail) : defect(detail);
    }

    @Test @Order(34) @DisplayName("Verify ticking a service selects only that service")
    void rowTick() {
        check("Verify ticking a service selects only that service",
                "1. Load " + MRN_MAIN + ". 2. Tick the first service. 3. Untick it.",
                "After ticking: only that row is ticked, one service is selected, Select All stays unticked. After unticking: nothing is selected.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    if (screen.rowCount() < 2) return dataMissing("fewer than two services");
                    screen.tickRow(0);
                    List<Boolean> t1 = screen.ticks(); int s1 = screen.selectedServiceCount(); boolean all1 = screen.selectAllTicked();
                    screen.tickRow(0);
                    int s2 = screen.selectedServiceCount();
                    String detail = "after tick " + t1 + " selected " + s1 + " Select All " + all1 + "; after untick selected " + s2;
                    boolean ok = Boolean.TRUE.equals(t1.get(0)) && t1.stream().filter(x -> x).count() == 1 && s1 == 1 && !all1 && s2 == 0;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(35) @DisplayName("Verify Select All ticks and clears every service")
    void selectAll() {
        check("Verify Select All ticks and clears every service",
                "1. Load " + MRN_MAIN + ". 2. Tick Select All. 3. Untick Select All.",
                "Ticking selects every row; unticking clears every row and the selection.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    int n = screen.rowCount();
                    screen.clickSelectAll();
                    List<Boolean> on = screen.ticks(); int s1 = screen.selectedServiceCount();
                    screen.clickSelectAll();
                    List<Boolean> off = screen.ticks(); int s2 = screen.selectedServiceCount();
                    String detail = n + " row(s); ticked " + on + " selected " + s1 + "; cleared " + off + " selected " + s2;
                    boolean ok = on.stream().allMatch(x -> x) && s1 == n && off.stream().noneMatch(x -> x) && s2 == 0;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(36) @DisplayName("Verify a long services list is shown in full")
    void longList() {
        check("Verify a long services list is shown in full",
                "1. Load " + MRN_LARGE + ". 2. Count the grid rows; look for sorting headers and a pager; check the horizontal scroll.",
                "As inspected: plain table without sorting or pager; every returned service is rendered; the grid scrolls sideways when wider"
                        + " than the page.",
                () -> {
                    String[] b = requireFresh(); if (b != null) return b;
                    Lookup l = screen.findPatient(MRN_LARGE);
                    if (l.services <= 0) return dataMissing("no services for " + MRN_LARGE + " - " + l);
                    List<Number> sz = screen.gridScrollSize();
                    String detail = l + ", rows rendered " + screen.rowCount() + ", sorting headers " + screen.sortableHeaders() + ", pagers "
                            + screen.pagers() + ", scroll width/client width " + sz;
                    inspection.add("long list " + MRN_LARGE + ": " + screen.rowCount() + " rows");
                    boolean ok = screen.rowCount() == l.services && screen.sortableHeaders() == 0 && screen.pagers() == 0;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // Convert - client-side checks only
    // =====================================================================================================

    @Test @Order(40) @DisplayName("Verify Convert refuses the same sponsor as the payor")
    void convertSameSponsor() {
        check("Verify Convert refuses the same sponsor as the payor",
                "1. Load " + MRN_MAIN + ". 2. Choose the current Payor as Convert Sponsor. 3. Click Convert (only after the page proves the"
                        + " controller stops at this check).",
                "'Please Select Another Convert Sponsor'; no write request.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    screen.chooseConvertSponsor(screen.selectedOf(PAYOR));
                    ConvertCheck c = screen.clickConvertForValidation("same");
                    if (!c.clicked) return automationFailure("state not proven, Convert not clicked - " + c);
                    boolean msg = c.alerts.stream().anyMatch(a -> a.toLowerCase().contains("another convert sponsor"));
                    return msg && c.writesAttempted == 0 ? passed(c.toString()) : defect(c.toString());
                });
    }

    @Test @Order(41) @DisplayName("Verify Convert refuses an empty Convert Sponsor")
    void convertNoSponsor() {
        check("Verify Convert refuses an empty Convert Sponsor",
                "1. Load " + MRN_MAIN + ". 2. Leave Convert Sponsor empty. 3. Click Convert (only after the page proves the controller stops"
                        + " at this check).",
                "'Please Select Another Convert Sponsor'; no write request.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    ConvertCheck c = screen.clickConvertForValidation("none");
                    if (!c.clicked) return automationFailure("state not proven, Convert not clicked - " + c);
                    boolean msg = c.alerts.stream().anyMatch(a -> a.toLowerCase().contains("another convert sponsor"));
                    return msg && c.writesAttempted == 0 ? passed(c.toString()) : defect(c.toString());
                });
    }

    @Test @Order(42) @DisplayName("Verify Convert refuses when no service is ticked")
    void convertNoServices() {
        check("Verify Convert refuses when no service is ticked",
                "1. Load " + MRN_MAIN + ". 2. Choose the other payor as Convert Sponsor; tick nothing. 3. Click Convert (only after the page"
                        + " proves the controller stops at this check).",
                "'Please Select At least One Services'; no write request.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    String payor = screen.selectedOf(PAYOR);
                    String target = screen.optionsOf(CONVERT_SPONSOR).stream().filter(x -> !x.isEmpty() && !x.equals(payor)).findFirst().orElse("");
                    if (target.isEmpty()) return dataMissing("no other sponsor");
                    screen.chooseConvertSponsor(target);
                    ConvertCheck c = screen.clickConvertForValidation("noservices");
                    if (!c.clicked) return automationFailure("state not proven, Convert not clicked - " + c);
                    boolean msg = c.alerts.stream().anyMatch(a -> a.toLowerCase().contains("at least one service"));
                    return msg && c.writesAttempted == 0 ? passed(c.toString()) : defect(c.toString());
                });
    }

    // =====================================================================================================
    // Cancel
    // =====================================================================================================

    @Test @Order(50) @DisplayName("Verify Cancel clears the form")
    void cancelClears() {
        check("Verify Cancel clears the form",
                "1. Load " + MRN_MAIN + ", choose a Convert Sponsor and tick Select All. 2. Click Cancel.",
                "MRN, banner, OPD / IPD No., Payor, Convert Sponsor, the grid and Select All are all cleared; no request is sent.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    String payor = screen.selectedOf(PAYOR);
                    screen.optionsOf(CONVERT_SPONSOR).stream().filter(x -> !x.isEmpty() && !x.equals(payor)).findFirst().ifPresent(screen::chooseConvertSponsor);
                    screen.clickSelectAll();
                    int calls = screen.screenApiCalls.size();
                    screen.clickCancel();
                    Map<String, String> left = new LinkedHashMap<>();
                    if (!screen.mrn().isEmpty()) left.put("MRN", screen.mrn());
                    if (!screen.bannerText().isEmpty()) left.put("banner", trim(screen.bannerText(), 60));
                    if (!screen.opdNo().isEmpty()) left.put("OPD No.", screen.opdNo());
                    if (!screen.selectedOf(PAYOR).isEmpty()) left.put("Payor", screen.selectedOf(PAYOR));
                    if (!screen.selectedOf(CONVERT_SPONSOR).isEmpty()) left.put("Convert Sponsor", screen.selectedOf(CONVERT_SPONSOR));
                    if (screen.rowCount() > 0) left.put("rows", String.valueOf(screen.rowCount()));
                    if (screen.selectAllTicked()) left.put("Select All", "ticked");
                    String detail = "left after Cancel: " + (left.isEmpty() ? "nothing" : left) + "; screen API calls added " + (screen.screenApiCalls.size() - calls);
                    return left.isEmpty() ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(51) @DisplayName("Verify a patient can be searched again after Cancel")
    void searchAfterCancel() {
        check("Verify a patient can be searched again after Cancel",
                "1. Load " + MRN_MAIN + ". 2. Cancel. 3. Search " + MRN_SELF + ".",
                "The second patient's banner, payor and services are shown.",
                () -> {
                    String[] b = requirePatient(MRN_MAIN); if (b != null) return b;
                    screen.clickCancel();
                    Lookup l = screen.findPatient(MRN_SELF);
                    String detail = l + ", banner MRN shown " + screen.bannerText().contains(MRN_SELF) + ", Payor '" + screen.selectedOf(PAYOR) + "', rows " + screen.rowCount();
                    return l.patientStatus == 200 && screen.bannerText().contains(MRN_SELF) && screen.rowCount() == l.services ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // the conversion itself - never executed
    // =====================================================================================================

    @Test @Order(60) @DisplayName("Verify converting selected services to another sponsor")
    void convert() {
        notExecuted("Verify converting selected services to another sponsor",
                "Load a patient, choose another Convert Sponsor, tick services, click Convert.",
                "'Charges Coverted/updated Sucessfully' and the services move to the new sponsor.",
                "Convert would post POST /api/ChargeConversion/IUD (UpdateChargeConversion) and change the patient's charges.");
    }

    @Test @Order(61) @DisplayName("Verify the converted amounts and the services list after converting")
    void convertedAmounts() {
        notExecuted("Verify the converted amounts and the services list after converting",
                "After a conversion, compare Self Amt. / Company Amt. / Net and re-search the patient.",
                "Amounts follow the new sponsor's tariff and the converted services appear under the new payor.",
                "needs a completed conversion, which is never performed.");
    }

    @Test @Order(62) @DisplayName("Verify Convert asks for confirmation before converting")
    void convertConfirmation() {
        notExecuted("Verify Convert asks for confirmation before converting",
                "Load a patient, choose another sponsor, tick a service, click Convert.",
                "A confirmation dialog appears before the charges are changed.",
                "with valid input Convert goes straight to the write (the controller has no confirmation step); clicking it would convert"
                        + " the charges.");
    }

    // =====================================================================================================
    // safety
    // =====================================================================================================

    @Test @Order(23) @DisplayName("Verify an inpatient MRN loads the IPD No., payor and IPD services")
    void searchIpd() {
        pending("Verify an inpatient MRN loads the IPD No., payor and IPD services",
                "1. Select IPD. 2. Enter MRN. 3. Search.",
                "IPD No., payor and IPD charges listed.", "SKIPPED",
                "TEST DATA NOT AVAILABLE: no IPD MRN with unconverted charges has been supplied or confirmed as a test record.");
    }

    @Test @Order(24) @DisplayName("Verify a patient with no charges shows an empty grid and a message")
    void patientWithoutCharges() {
        pending("Verify a patient with no charges shows an empty grid and a message",
                "1. Search MRN.",
                "Empty grid; informative message.", "SKIPPED",
                "TEST DATA NOT AVAILABLE: no patient known to have no charges has been supplied.");
    }

    @Test @Order(63) @DisplayName("Verify an already billed charge cannot be converted")
    void alreadyBilledCharge() {
        pending("Verify an already billed charge cannot be converted",
                "1. Try converting it.",
                "Blocked or excluded per rule.", "BLOCKED",
                "no already-billed charge has been supplied, and attempting the conversion would change a patient's charges. Needs your approval and a test record.");
    }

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
                "Review the requests the framework guard and the screen allow-list blocked, and every call to /api/ChargeConversion/",
                "No write request was attempted; every call to the screen's API was GetServices",
                () -> {
                    List<String> blockedNow, calls;
                    synchronized (screen.blockedWrites) { blockedNow = new ArrayList<>(screen.blockedWrites); }
                    synchronized (screen.screenApiCalls) { calls = distinct(screen.screenApiCalls); }
                    String detail = "screen API calls " + calls;
                    return blockedNow.isEmpty() ? passed("No write request was attempted; no charge was converted. " + detail)
                            : defect("Write request(s) attempted, all aborted in the browser: " + String.join(" ; ", blockedNow) + ". " + detail);
                });
    }

    // =====================================================================================================
    // known defects and observations (seen on devhis, 2026-12-08)
    // =====================================================================================================

    private Supplier<String> statusOf(String scenario) { return () -> results.getOrDefault(scenario, "NOT RUN"); }

    private void registerKnownDefects() {
        addKnownDefect("Convert has no confirmation step (Medium)",
                "Charge Conversion > Convert. Steps: load a patient, choose another sponsor, tick services, Convert. Expected: confirmation"
                        + " before charges change. Actual (controller source; not executed): FnChargeConvert posts UpdateChargeConversion at once.",
                "Verify Convert asks for confirmation before converting", statusOf("Verify Convert asks for confirmation before converting"));
        addKnownDefect("Cancel leaves Payor selected (Low)",
                "Patient block > Cancel. Steps: load 1100338643, Cancel. Expected: the whole form clears. Actual (seen live): MRN, banner,"
                        + " OPD No. and grid clear, Payor still shows 'AIA BHD. (INDIVIDUAL)' (CancelForm does not reset receivableid).",
                "Verify Cancel clears the form", statusOf("Verify Cancel clears the form"));
        addKnownDefect("Patient Search lists the same visit twice (Low)",
                "Search Patient window > MRN 1100338643, Visit Date unticked. Expected: one row per visit. Actual (seen live): two identical"
                        + " rows, both for visit OP-00000627 (id 4746).",
                "Verify the Search Patient window lists each visit once", statusOf("Verify the Search Patient window lists each visit once"));
        addKnownDefect("Net Amount does not include Tax Amount (needs confirmation)",
                "Services grid, MRN 1100339667, MR1000: Total 10, Discount 0, Tax 0.65, Net 10. The screen's own formula (ServiceRowTotal) is"
                        + " Total - Discount + Tax = 10.65. May be tax-inclusive pricing; needs a business decision.",
                "Verify Net Amount equals Total minus Discount plus Tax", statusOf("Verify Net Amount equals Total minus Discount plus Tax"));
        addKnownDefect("Self + Company differs from Net by 0.01 (Low)",
                "Services grid, MRN PRN-1000-1338525, DIA0110: Total 422.94, Company 422.94, Self 0, Net 422.95 (seen live).",
                "Verify Self Amt. plus Company Amt. equals Net Amount", statusOf("Verify Self Amt. plus Company Amt. equals Net Amount"));
        addKnownDefect("Rate Modify / Bill Modify never enable editing (observation)",
                "Both radios are hidden; their handler compares item.ChargeModify == true although the radio values are 1 and 2, so Unit"
                        + " Purchase Price could never be enabled even if they were shown (controller source).",
                "Verify service amounts cannot be edited", statusOf("Verify service amounts cannot be edited"));
        addKnownDefect("Patient Search defaults to today's visits (observation)",
                "The window's Visit Date filter is ticked with today's date, so a patient without a visit today returns 'Record not found'"
                        + " until the filter is unticked.",
                "Verify the Search Patient window with its default Visit Date filter", statusOf("Verify the Search Patient window with its default Visit Date filter"));
    }

    private static List<String> distinct(List<String> l) { return new ArrayList<>(new java.util.LinkedHashSet<>(l)); }
}
