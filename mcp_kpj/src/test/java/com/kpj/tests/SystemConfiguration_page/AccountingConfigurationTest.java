package com.kpj.tests.SystemConfiguration_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.SystemConfiguration_page.AccountingConfigurationPage;
import com.kpj.pages.SystemConfiguration_page.AccountingConfigurationPage.SearchResult;
import com.kpj.pages.SystemConfiguration_page.AccountingConfigurationPage.WriteGate;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * System Configuration &gt; Accounting - FT1 scenarios ({@code ACC1_Accounting_Configuration_FT1_Test_Case_Script.docx}, 39 cases, ACC_FT1_UI_0001 - 0039).
 * One JUnit method per case; the case ID is carried by {@code @Tag} and the Javadoc of each method, while the HTML report uses descriptive scenario names
 * only. The Expected Result text of every case is the script's text, word for word.
 *
 * <p><b>Write protection.</b> Accounting Configuration holds the live ledger mapping for billing and inventory postings. This suite never clicks
 * Save: the network write guard of {@code ReadOnlyScreen} aborts every write request, the page object has no working Save method, and every
 * scenario whose expected result needs a Save is reported BLOCKED - WRITE ACTION RESTRICTED. Browser-side edits (radios, checkboxes, ledger search and
 * selection) are discarded by re-opening the screen with a fresh controller before each scenario; [Clear] is exercised because it only re-reads the
 * saved configuration.</p>
 *
 * <p>Optional data: DEVHIS_NOACCESS_USER / DEVHIS_NOACCESS_PASS (role check; not set = SKIPPED). Save gate (reporting only):
 * DEVHIS_ALLOW_ACCOUNTING_WRITE, DEVHIS_TEST_ENV_HOST, DEVHIS_TEST_LOCATION, DEVHIS_TEST_SAVE_AUTHORISED.</p>
 */
public class AccountingConfigurationTest extends ReadOnlyScenarioTestBase<AccountingConfigurationPage> {

    private static final String SAVE = AccountingConfigurationPage.SAVE_NG;
    private static final String CLEAR = AccountingConfigurationPage.CLEAR_NG;
    private static final String LOC = AccountingConfigurationPage.LOCATION;

    private static final String TECHNICAL_ID = "SystemConfiguration_Accounting_Configuration_Technical";
    private final List<AccountingConfigurationReport.Row> rows = new ArrayList<>();
    private final LocalDateTime startedAt = LocalDateTime.now();
    private final Map<String, String> statusByName = new LinkedHashMap<>();
    private final List<String> dev = new ArrayList<>();
    private final List<String> knownIssues = new ArrayList<>();
    private int blocked;

    public AccountingConfigurationTest() { super(TECHNICAL_ID); }

    @Override protected AccountingConfigurationPage createScreen(Page page) { return new AccountingConfigurationPage(page); }
    @Override protected String reportTitle() { return "System Configuration - Accounting Configuration"; }
    @Override protected String reportModule() { return "System Configuration > Accounting"; }
    @Override protected String reportNote() {
        return "Layout, field, dependent-field, ledger-search and Clear checks run in the browser without saving. Scenarios whose expected result needs [Save] are BLOCKED - "
                + "WRITE ACTION RESTRICTED because Save changes the live ledger mapping. Expected results are the wording of the test case script; each row shows the actual result, status and screenshot.";
    }
    @Override protected String dataSummary() {
        addSummary("Known defects and observations", knownIssues.isEmpty() ? "none confirmed in this run" : String.join(" ;; ", knownIssues)
                + " ;; Code-observed, not browser-confirmed: when a location has no saved row the screen replaces the whole form object, which can also clear the Location selection; "
                + "fnIUDConfigAccount() has no explicit validation call; a ledger typed without choosing from the list keeps its previous ledger id (clarification C-04); "
                + "security: the user-details API response includes the signed-in user's password in plain text - report to the application owner.");
        addSummary("Save protection", "Save clicks by the automation: " + (screen == null ? 0 : screen.saveClicks) + "; write requests aborted by the guard: "
                + (screen == null ? 0 : screen.blockedWrites.size()) + "; save gate: " + (saveBlockReason().isEmpty() ? "all conditions configured, write path still not implemented" : "CLOSED - " + saveBlockReason()));
        return "Scenarios BLOCKED (write restricted): " + blocked + "; location(s): " + (screen == null ? "-" : screen.locationOptions());
    }
    @Override protected String readOnlyNote() { return "READ-ONLY - [Save] is never clicked; write requests are aborted in the browser; browser-side edits are discarded on every re-open"; }


    // ---- plain-language report --------------------------------------------------------------------------------------------

    private AccountingConfigurationReport.Row reportRow(String group, String name, String expected, String actualRaw, String status) {
        AccountingConfigurationReport.Row r = new AccountingConfigurationReport.Row();
        r.group = group; r.name = name; r.expected = expected; r.status = status;
        String a = actualRaw == null ? "" : actualRaw;
        int d = a.lastIndexOf(" | duration ");
        if (d >= 0) a = a.substring(0, d);
        switch (status) {
            case "PASS":
                r.actual = a.replace(" | ", "\n"); r.remarks = ""; break;
            case "BLOCKED":
                r.actual = "Not executed - [Save] was not clicked.";
                r.remarks = "WRITE ACTION RESTRICTED. " + a.replaceFirst("^BLOCKED - WRITE ACTION RESTRICTED: ", ""); break;
            case "SKIPPED":
                r.actual = "Not executed.";
                r.remarks = a.replaceFirst("^SKIPPED - ", ""); break;
            default:
                boolean app = a.startsWith(APP_DEFECT);
                r.actual = a.replace(APP_DEFECT, "").replace(AUTOMATION, "").replace(" | confirmed: ", "\nWorking as expected: ").replace("; ", ";\n");
                r.remarks = app ? "Application defect: the screen did not behave as expected." : "Automation or locator problem: the check could not be completed.";
        }
        try { r.screenshotBase64 = java.util.Base64.getEncoder().encodeToString(page.screenshot(new Page.ScreenshotOptions())); } catch (Exception ignore) { }
        return r;
    }

    private List<String> knownDefectList() {
        List<String> k = new ArrayList<>(knownIssues);
        for (AccountingConfigurationReport.Row r : rows) if ("FAIL".equals(r.status) && r.remarks.startsWith("Application defect")) k.add(r.name + ": " + r.actual.replace("\n", " "));
        k.add("Code-observed, not confirmed in the browser: when a location has no saved row, the screen replaces the whole form object, which can also clear the Location selection.");
        k.add("Code-observed, not confirmed in the browser: the Save routine has no explicit validation call, so whether [Save] shows the Location required prompt is unverified.");
        k.add("Code-observed, not confirmed in the browser: a ledger typed without choosing from the list keeps its previous ledger id (open question C-04).");
        k.add("Security observation: the user-details API response includes the signed-in user's password in plain text. Report to the application owner.");
        return k;
    }

    @AfterAll
    void writeAccountingReport() {
        try {
            List<String> tech = new ArrayList<>(dev);
            if (screen != null) {
                tech.add("Save button clicks by the automation: " + screen.saveClicks);
                tech.add("Write requests aborted by the guard: " + (screen.blockedWrites.isEmpty() ? "none - no write request was attempted" : String.join(" ; ", screen.blockedWrites)));
                tech.add("Failed API responses: " + (screen.apiFailures.isEmpty() ? "none" : String.join(" ; ", screen.apiFailures)));
                tech.add("Console errors: " + (screen.consoleErrors.isEmpty() ? "none" : String.join(" ; ", screen.consoleErrors)));
                tech.add("Ledger-search requests sent: " + screen.searchRequests.size());
                tech.add("Locations on screen: " + screen.locationOptions());
            }
            String save = "[Save] never clicked (clicks: " + (screen == null ? 0 : screen.saveClicks) + "); write requests aborted by the guard: "
                    + (screen == null ? 0 : screen.blockedWrites.size()) + "; save gate " + (saveBlockReason().isEmpty() ? "configured but write path not implemented" : "closed");
            Path f = AccountingConfigurationReport.write(AccountingConfigurationReport.defaultFile(), rows, startedAt, BASE, cfgValue("devhis.user", "DEVHIS_USER"), reportNote(), save, knownDefectList(), tech, TECHNICAL_ID + ".html");
            System.out.println("Accounting report: " + f.toAbsolutePath());
        } catch (Exception e) {
            System.out.println("Accounting report could not be written: " + e);
        }
    }

    // ---- plumbing -----------------------------------------------------------------------------------------------------------

    private String saveBlockReason() { return WriteGate.evaluate(BASE); }

    private static String[] blockedResult(String why) {
        return new String[]{"BLOCKED", "BLOCKED - WRITE ACTION RESTRICTED: " + why};
    }

    private static String[] notLocated(String why) {
        return new String[]{"SKIPPED", "SKIPPED - UNVERIFIED LOCATOR: " + why};
    }

    private void run(String group, String name, String steps, String expected, Check c) {
        long t0 = System.currentTimeMillis();
        String status, actual;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else {
            try {
                String[] r = c.run();
                status = r[0];
                actual = r[1];
            } catch (Throwable e) {
                status = "FAIL";
                actual = AUTOMATION + "exception - " + String.valueOf(e.getMessage()).replaceAll("\\s+", " ").trim();
                if (actual.length() > 320) actual = actual.substring(0, 320);
            }
        }
        actual += " | duration " + String.format("%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " s";
        step(page, name, "Steps: " + steps, expected, actual, status);
        statusByName.put(name, status);
        rows.add(reportRow(group, name, expected, actual, status));
        if ("PASS".equals(status)) pass++;
        else if ("SKIPPED".equals(status)) skipped++;
        else if ("BLOCKED".equals(status)) blocked++;
        else fail++;
        Assumptions.assumeFalse("SKIPPED".equals(status) || "BLOCKED".equals(status), actual);
        if (!"PASS".equals(status)) Assertions.fail(name + ": " + actual);
    }

    /** Open a fresh controller (in-app navigation) so no unsaved browser-side edit of an earlier scenario survives. */
    private boolean fresh() {
        boolean ok = screen.isOnRoute(AccountingConfigurationPage.ROUTE) ? screen.leaveAndReturn() : screen.open();
        if (!ok) ok = screen.open();
        return ok;
    }

    private static String join(List<String> l) { return String.join("; ", l); }

    private static String[] verdict(List<String> ok, List<String> bad) {
        return bad.isEmpty() ? passed(join(ok)) : defect(join(bad) + (ok.isEmpty() ? "" : " | confirmed: " + join(ok)));
    }

    private static String[] verdict(List<String> ok, List<String> bad, String note) {
        return bad.isEmpty() ? passed(join(ok) + " | " + note) : defect(join(bad) + " | confirmed: " + join(ok) + " | " + note);
    }

    /** First two characters of the field's own saved value (a ledger that exists on this environment), or "ca". */
    private String seed(String model) {
        String v = screen.value(model);
        v = v == null ? "" : v.trim();
        return v.length() >= 2 ? v.substring(0, 2) : "ca";
    }

    private void labelsCheck(List<String> ok, List<String> bad, String... labels) {
        for (String l : labels) (screen.hasLabel(l) ? ok : bad).add("label '" + l + "'");
    }

    /** spec rows: {model, radio | checkbox | text | ledger}; ledger = text box with ledger search. Also asserts non-mandatory. */
    private void kindsCheck(List<String> ok, List<String> bad, String[][] spec) {
        for (String[] s : spec) {
            String k = screen.kind(s[0]);
            boolean want = s[1].equals("ledger") ? k.equals("text") && screen.isLedgerSearch(s[0]) : k.equals(s[1]);
            String text = s[1].equals("ledger") ? "text box with ledger search" : s[1];
            (want ? ok : bad).add(s[0] + " is " + (want ? text : "'" + k + "'" + (s[1].equals("ledger") ? " (ledger search " + screen.isLedgerSearch(s[0]) + ")" : "") + ", expected " + text));
            if (screen.hasRequiredRule(s[0])) bad.add(s[0] + " is marked mandatory, expected non-mandatory");
        }
    }

    private void enabledRule(List<String> ok, List<String> bad, String model, boolean shouldBeEnabled, String what) {
        boolean e = screen.enabled(model);
        (e == shouldBeEnabled ? ok : bad).add(what + " (" + model + " enabled=" + e + ", expected " + shouldBeEnabled + ")");
    }

    /** Radio group with value 1 = enabling choice: 0 disables the target, 1 enables it, and exactly one radio stays selected. */
    private void radioDependent(List<String> ok, List<String> bad, String radio, String target, String targetLabel) {
        screen.selectRadio(radio, "0");
        boolean offOk = !screen.enabled(target) && screen.checkedRadios(radio) == 1;
        screen.selectRadio(radio, "1");
        boolean onOk = screen.enabled(target) && screen.checkedRadios(radio) == 1;
        (offOk ? ok : bad).add(targetLabel + " (" + target + ") disabled for the multiple choice");
        (onOk ? ok : bad).add(targetLabel + " (" + target + ") enabled for the single choice");
    }

    private void checkDependent(List<String> ok, List<String> bad, String checkbox, String target, String targetLabel) {
        screen.setChecked(checkbox, false);
        boolean offOk = !screen.enabled(target);
        screen.setChecked(checkbox, true);
        boolean onOk = screen.enabled(target);
        (offOk ? ok : bad).add(targetLabel + " (" + target + ") disabled while unticked");
        (onOk ? ok : bad).add(targetLabel + " (" + target + ") enabled while ticked");
    }

    /** Compare what the screen shows with the saved configuration read from the same API call the screen makes (read-only). */
    private void savedMatches(List<String> ok, List<String> bad, String area, String[] flags, String[] texts) {
        Map<String, String> saved = screen.savedConfiguration();
        if (saved.isEmpty()) { bad.add("saved configuration could not be read for comparison"); return; }
        Map<String, String> ui = screen.snapshot();
        List<String> mism = new ArrayList<>();
        for (String f : flags) {
            String u = ui.getOrDefault(f, "");
            String shown = u.startsWith("check=") ? (u.contains("true") ? "1" : "0") : u.replace("radio=", "");
            if (!shown.equals(AccountingConfigurationPage.flag(saved.get(f)))) mism.add(f + " shows " + shown + ", saved " + saved.get(f));
        }
        for (String t : texts) {
            String u = ui.getOrDefault(t, "").replaceFirst("^text=", "").replace(" (disabled)", "");
            String s = saved.getOrDefault(t, "");
            if (!u.trim().equals(s.trim())) mism.add(t + " shows '" + u + "', saved '" + s + "'");
        }
        (mism.isEmpty() ? ok : bad).add(area.toUpperCase(Locale.ROOT) + " values match the saved configuration" + (mism.isEmpty() ? "" : ": " + mism));
    }

    private Map<String, String> enabledMap() {
        Map<String, String> m = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : screen.snapshot().entrySet()) if (e.getValue().startsWith("text=")) m.put(e.getKey(), e.getValue().contains("(disabled)") ? "disabled" : "enabled");
        return m;
    }

    private static String diffMaps(Map<String, String> a, Map<String, String> b) {
        List<String> d = new ArrayList<>();
        for (String k : a.keySet()) if (!a.get(k).equals(b.get(k))) d.add(k + ": " + a.get(k) + " -> " + b.get(k));
        return d.isEmpty() ? "none" : String.join(", ", d);
    }

    /** ACC_FT1_UI_0001 - FT-01: Screen Title & Layout */
    @Test @Order(1) @Tag("ACC_01")
    void titleAndLayout() {
        run("Layout and Location", "Accounting - Title and Layout", "Open System Configuration > Accounting from the sidebar; Observe the screen title, Location field, panels, sections and buttons",
            "1. Screen title displayed as Accounting.\n2. Location dropdown displayed at the top of the screen.\n3. Panels displayed: Billing and Inventory.\n4. Billing panel is expanded; Inventory panel is collapsed.\n5. Buttons [Save] and [Clear] displayed.\n6. Layout is stable with no overlapping components.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open from System Configuration in the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            String t = screen.title();
            (t.equalsIgnoreCase("Accounting") ? ok : bad).add("title '" + t + "'");
            (screen.isVisible(AccountingConfigurationPage.LOCATION_SELECT) ? ok : bad).add("Location dropdown");
            List<String> ph = screen.panelHeadings();
            (ph.contains("Billing") && ph.contains("Inventory") ? ok : bad).add("panels " + ph);
            (screen.panelOpen("Billing") && !screen.panelOpen("Inventory") ? ok : bad).add("Billing open=" + screen.panelOpen("Billing") + ", Inventory open=" + screen.panelOpen("Inventory"));
            boolean btn = screen.buttonVisible(SAVE) && screen.buttonVisible(CLEAR);
            (btn ? ok : bad).add("buttons '" + screen.buttonLabel(SAVE) + "' / '" + screen.buttonLabel(CLEAR) + "'");
            List<String> ov = screen.overlappingControls();
            (ov.isEmpty() ? ok : bad).add("overlapping controls " + ov);
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0002 - FT-01: Screen Title & Layout */
    @Test @Order(2) @Tag("ACC_02")
    void billingPanelSections() {
        run("Layout and Location", "Accounting - Billing Panel Sections", "Open System Configuration > Accounting from the sidebar; Observe the Billing panel",
            "1. Sections displayed in the Billing panel: OPD, IPD, General, Doctor Bill, Referring Doctor Bill.\n2. Each section shows its labels and inputs aligned with no overlapping components.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            List<String> h = screen.sectionHeadings();
            for (String s : List.of("OPD", "IPD", "General", "Doctor Bill", "Referring Doctor Bill")) (h.contains(s) ? ok : bad).add("section " + s);
            for (String m : List.of("opdcash", "ipdcash", "tdsaccount", "doctorbillexpense", "refdoctorbillexpense")) (screen.visible(m) ? ok : bad).add(m + " visible");
            List<String> ov = screen.overlappingControls();
            (ov.isEmpty() ? ok : bad).add("overlapping controls " + ov);
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0003 - FT-01: Screen Title & Layout */
    @Test @Order(3) @Tag("ACC_03")
    void inventoryPanelSections() {
        run("Layout and Location", "Accounting - Inventory Panel Sections", "Open System Configuration > Accounting from the sidebar; Click the Inventory panel heading to expand it > Observe the Inventory panel",
            "1. Inventory panel expands.\n2. Sections displayed in the Inventory panel: Purchase, Sale.\n3. Each section shows its labels and inputs aligned with no overlapping components.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Inventory");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (screen.panelOpen("Inventory") ? ok : bad).add("Inventory expanded");
            List<String> h = screen.sectionHeadings();
            for (String s : List.of("Purchase", "Sale")) (h.contains(s) ? ok : bad).add("section " + s);
            for (String m : List.of("purchasepayable", "invpurchasediscount", "salepayable", "scrapsale")) (screen.visible(m) ? ok : bad).add(m + " visible");
            List<String> ov = screen.overlappingControls();
            (ov.isEmpty() ? ok : bad).add("overlapping controls " + ov);
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0004 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(4) @Tag("ACC_04")
    void locationField() {
        run("Layout and Location", "Accounting - Location Field", "Open System Configuration > Accounting from the sidebar; Observe the Location field > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Location = Dropdown (Mandatory).\n2. Location is identified as mandatory on the screen.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (screen.kind(LOC).equals("select") ? ok : bad).add("Location control type '" + screen.kind(LOC) + "'");
            (screen.hasLabel("Location") ? ok : bad).add("label Location");
            (screen.isLocationRequired() ? ok : bad).add("Location carries the required rule validate[required]");
            (screen.locationMarked() ? ok : bad).add("mandatory marker on the label (" + screen.locationMarker() + ")");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0005 - FT-03: Default & Dropdown */
    @Test @Order(5) @Tag("ACC_05")
    void locationDefaultAndOptions() {
        run("Layout and Location", "Accounting - Location Default and Options", "Open System Configuration > Accounting from the sidebar; Click the Location dropdown > Observe and verify all Default & Dropdown Value in the screen",
            "1. Location dropdown lists the placeholder option Select, followed by the configured hospital locations (e.g., KPJ KLANG).\n2. The saved account configuration of the selected location is loaded into the fields below.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            List<String> o = screen.locationOptions();
            (o.size() >= 2 && o.get(0).equalsIgnoreCase("Select") ? ok : bad).add("options " + o);
            (o.size() >= 2 && !o.get(1).isBlank() ? ok : bad).add("a configured location follows the placeholder");
            Map<String, String> snap = screen.snapshot();
            long filled = snap.entrySet().stream().filter(e -> e.getValue().startsWith("text=") && e.getValue().length() > 5).count();
            (filled > 0 ? ok : bad).add("saved configuration loaded for '" + screen.locationText() + "' (" + filled + " ledger fields filled)");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0006 - FT-05: Button & Role Behaviour */
    @Test @Order(6) @Tag("ACC_06")
    void locationChangeReloadsData() {
        run("Layout and Location", "Accounting - Location Change Reloads Data", "Open System Configuration > Accounting from the sidebar; Select a location in the Location dropdown > Observe the fields in the Billing and Inventory panels > If more than one location is available, change to another location and observe the fields again",
            "1. Account configuration of the selected location is loaded in all fields.\n2. Radios, checkboxes and ledger names reflect the saved values of the selected location.\n3. Values of the previous location are not retained.\n4. Location selection remains displayed after the data loads.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            List<String> opts = screen.locationOptions();
            List<String> real = new ArrayList<>(opts);
            if (!real.isEmpty()) real.remove(0);
            Map<String, String> first = screen.snapshot();
            String firstLoc = screen.locationText();
            if (real.size() < 2) {
                // only one location: prove the reload on re-selection, but the "previous location values are not retained" part needs a second location
                screen.chooseLocationAt(0);
                screen.chooseLocationAt(1);
                page.waitForTimeout(1200);
                Map<String, String> again = screen.snapshot();
                dev.add("Location change: only " + real + " is configured; re-selecting it reloaded identical values: " + first.equals(again));
                return dataMissing("only one location (" + firstLoc + ") is configured, so a change to a different location and the check that the previous location's values are not retained cannot be made; re-selection reloaded the same values: " + first.equals(again));
            }
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            screen.clearCaptured();
            int n0 = screen.apiLog.size();
            screen.chooseLocationAt(2);
            page.waitForTimeout(1500);
            boolean fetched = screen.apiLog.stream().skip(n0).anyMatch(x -> x.contains("AccountConfiguration/Fetch"));
            Map<String, String> second = screen.snapshot();
            (fetched ? ok : bad).add("configuration requested for '" + screen.locationText() + "'");
            (!second.equals(first) ? ok : bad).add("values differ from '" + firstLoc + "' (previous values not retained)");
            screen.chooseLocationAt(1);
            page.waitForTimeout(1500);
            (screen.snapshot().equals(first) ? ok : bad).add("returning to '" + firstLoc + "' shows its own saved values again");
            (screen.locationText().equals(firstLoc) ? ok : bad).add("Location stays selected after the data loads");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0007 - FT-04: Validation & Negative */
    @Test @Order(7) @Tag("ACC_07")
    void locationNotSelected() {
        run("Layout and Location", "Accounting - Location Not Selected", "Open System Configuration > Accounting from the sidebar; Select the placeholder option Select in the Location dropdown > Click [Save]",
            "1. Validation message displayed and Location is highlighted.\n2. Action not executed; account configuration is not saved.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.chooseLocationAt(0);
            page.waitForTimeout(800);
            List<String> prompts = screen.engineValidate();
            dev.add("Location not selected: validationEngine on #" + AccountingConfigurationPage.FORM_ID + " returned " + prompts + "; fnIUDConfigAccount() contains no explicit validate call, so whether [Save] shows this prompt is unverified");
            return blockedResult("the expected result is produced by clicking [Save], which persists live accounting mappings and is never clicked here (Save clicks: " + screen.saveClicks
                + "). Observed without Save: Location set to the placeholder, validation engine result " + prompts + ". " + saveBlockReason());
        });
    }

    /** ACC_FT1_UI_0008 - FT-05: Button & Role Behaviour */
    @Test @Order(8) @Tag("ACC_08")
    void accordionExpandAndCollapse() {
        run("Layout and Location", "Accounting - Accordion Expand and Collapse", "Open System Configuration > Accounting from the sidebar; Click the Inventory panel heading > Click the Billing panel heading > Click the Inventory panel heading again",
            "1. Inventory panel expands and shows its fields.\n2. Billing panel collapse/expand state follows the click.\n3. Values already entered in a collapsed panel are retained.\n4. Layout is stable with no overlapping components.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            boolean bill0 = screen.panelOpen("Billing"), inv0 = screen.panelOpen("Inventory");
            String before = screen.snapshot().get("opdsinglevoucherperday");
            screen.togglePanel("Inventory");
            (screen.panelOpen("Inventory") == !inv0 ? ok : bad).add("Inventory " + inv0 + " -> " + screen.panelOpen("Inventory"));
            // accordion: opening one panel closes the other
            (!screen.panelOpen("Billing") ? ok : bad).add("Billing closes when Inventory opens: open=" + screen.panelOpen("Billing"));
            screen.togglePanel("Billing");
            (screen.panelOpen("Billing") && !screen.panelOpen("Inventory") ? ok : bad).add("Billing opens again and Inventory closes: Billing open=" + screen.panelOpen("Billing") + ", Inventory open=" + screen.panelOpen("Inventory"));
            screen.togglePanel("Billing");
            (!screen.panelOpen("Billing") ? ok : bad).add("a second click collapses Billing: open=" + screen.panelOpen("Billing"));
            screen.ensurePanelOpen("Billing");
            (java.util.Objects.equals(before, screen.snapshot().get("opdsinglevoucherperday")) ? ok : bad).add("values retained across collapse/expand");
            List<String> ov = screen.overlappingControls();
            (ov.isEmpty() ? ok : bad).add("overlapping controls " + ov);
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0009 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(9) @Tag("ACC_09")
    void opdFieldLabelsAndTypes() {
        run("Billing", "Accounting - OPD Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Observe the OPD section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Single Voucher/Day = Radio button; Multiple Voucher/Day = Radio button.\n2. Single Ledger = Radio button; Multiple Ledger = Radio button.\n3. Income = Text box with ledger search (Non-mandatory).\n4. Show Concession Ledger = Checkbox; Concession ledger = Text box with ledger search (Non-mandatory).\n5. Cr(Debtor) = Text box with ledger search (Non-mandatory).\n6. Cash = Text box with ledger search (Non-mandatory).\n7. Seperate Refund/Expense A/c = Checkbox; Refund = Text box with ledger search (Non-mandatory).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Single Voucher/Day", "Multiple Voucher/Day", "Single Ledger", "Multiple Ledger", "Income", "Show Concession Ledger", "Cr(Debtor)", "Cash", "Seperate Refund/Expense A/c", "Refund");
            kindsCheck(ok, bad, new String[][]{{"opdsinglevoucherperday", "radio"}, {"opdsingleledger", "radio"}, {"opdincome", "ledger"}, {"isopdshowconledger", "checkbox"}, {"opdconledger", "ledger"}, {"opdcredit", "ledger"}, {"opdcash", "ledger"}, {"isopdrefundaccount", "checkbox"}, {"opdrefund", "ledger"}});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0010 - FT-03: Default & Dropdown */
    @Test @Order(10) @Tag("ACC_10")
    void opdDefaultStateAndDependentFields() {
        run("Billing", "Accounting - OPD Default State and Dependent Fields", "Open System Configuration > Accounting from the sidebar; Select a location that has saved account configuration > Observe the OPD section > Observe and verify all Default & Dropdown Value in the screen",
            "1. Radio buttons, checkboxes and ledger names show the saved values of the location.\n2. Income is disabled when Multiple Ledger is selected and enabled when Single Ledger is selected.\n3. Concession ledger is disabled when Show Concession Ledger is unchecked.\n4. Refund is disabled when Seperate Refund/Expense A/c is unchecked.\n5. Cr(Debtor) and Cash are enabled.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            savedMatches(ok, bad, "opd", new String[]{"opdsinglevoucherperday", "opdsingleledger", "isopdshowconledger", "isopdrefundaccount"}, new String[]{"opdincome", "opdconledger", "opdcredit", "opdcash", "opdrefund"});
            enabledRule(ok, bad, "opdincome", screen.radioValue("opdsingleledger").equals("1"), "Income follows Single Ledger");
            enabledRule(ok, bad, "opdconledger", screen.checked("isopdshowconledger"), "Concession ledger follows Show Concession Ledger");
            enabledRule(ok, bad, "opdrefund", screen.checked("isopdrefundaccount"), "Refund follows Seperate Refund/Expense A/c");
            enabledRule(ok, bad, "opdcredit", true, "Cr(Debtor) enabled");
            enabledRule(ok, bad, "opdcash", true, "Cash enabled");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0011 - FT-04: Validation & Negative */
    @Test @Order(11) @Tag("ACC_11")
    void opdSingleMultipleLedgerToggle() {
        run("Billing", "Accounting - OPD Single/Multiple Ledger Toggle", "Open System Configuration > Accounting from the sidebar; Select Multiple Ledger in the OPD section > Observe the Income field > Select Single Ledger > Observe the Income field",
            "1. Income field is disabled (cannot be edited) when Multiple Ledger is selected.\n2. Income field is enabled when Single Ledger is selected.\n3. Only one of Single Ledger / Multiple Ledger can be selected at a time.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            radioDependent(ok, bad, "opdsingleledger", "opdincome", "Income");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0012 - FT-04: Validation & Negative */
    @Test @Order(12) @Tag("ACC_12")
    void opdConcessionAndRefundCheckboxInteraction() {
        run("Billing", "Accounting - OPD Concession and Refund Checkbox Interaction", "Open System Configuration > Accounting from the sidebar; Tick Show Concession Ledger > Observe the Seperate Refund/Expense A/c checkbox and the Refund field > Tick Seperate Refund/Expense A/c > Observe the Show Concession Ledger checkbox and the Concession ledger field > Untick Seperate Refund/Expense A/c and observe Show Concession Ledger",
            "1. Ticking Show Concession Ledger unticks Seperate Refund/Expense A/c; Concession ledger is enabled and Refund is disabled.\n2. Ticking Seperate Refund/Expense A/c unticks Show Concession Ledger; Refund is enabled and Concession ledger is disabled.\n3. Unticking one checkbox ticks the other.\n4. The two OPD checkboxes are never ticked together.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            screen.setChecked("isopdrefundaccount", false);
            screen.setChecked("isopdshowconledger", true);
            (screen.checked("isopdshowconledger") && !screen.checked("isopdrefundaccount") ? ok : bad).add("Show Concession Ledger ticked -> Seperate Refund/Expense A/c unticked (" + screen.checked("isopdrefundaccount") + ")");
            (screen.enabled("opdconledger") && !screen.enabled("opdrefund") ? ok : bad).add("Concession ledger enabled, Refund disabled");
            screen.setChecked("isopdrefundaccount", true);
            (screen.checked("isopdrefundaccount") && !screen.checked("isopdshowconledger") ? ok : bad).add("Seperate Refund/Expense A/c ticked -> Show Concession Ledger unticked (" + screen.checked("isopdshowconledger") + ")");
            (screen.enabled("opdrefund") && !screen.enabled("opdconledger") ? ok : bad).add("Refund enabled, Concession ledger disabled");
            screen.setChecked("isopdrefundaccount", false);
            (screen.checked("isopdshowconledger") && !screen.checked("isopdrefundaccount") ? ok : bad).add("Unticking one OPD checkbox ticks the other");
            (!(screen.checked("isopdshowconledger") && screen.checked("isopdrefundaccount")) ? ok : bad).add("the two OPD checkboxes are never ticked together");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0013 - FT-05: Button & Role Behaviour */
    @Test @Order(13) @Tag("ACC_13")
    void opdSingleMultipleVoucherPerDay() {
        run("Billing", "Accounting - OPD Single/Multiple Voucher Per Day", "Open System Configuration > Accounting from the sidebar; Select Single Voucher/Day, then Multiple Voucher/Day > Observe the OPD section after each selection",
            "1. Only one of Single Voucher/Day / Multiple Voucher/Day can be selected at a time.\n2. Selection is kept until the form is saved or cleared.\n3. No other OPD field changes state.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            Map<String, String> before = enabledMap();
            screen.selectRadio("opdsinglevoucherperday", "1");
            (screen.radioValue("opdsinglevoucherperday").equals("1") && screen.checkedRadios("opdsinglevoucherperday") == 1 ? ok : bad).add("Single Voucher/Day selected, one radio checked");
            Map<String, String> mid = enabledMap();
            screen.selectRadio("opdsinglevoucherperday", "0");
            (screen.radioValue("opdsinglevoucherperday").equals("0") && screen.checkedRadios("opdsinglevoucherperday") == 1 ? ok : bad).add("Multiple Voucher/Day selected, one radio checked");
            Map<String, String> after = enabledMap();
            (mid.equals(after) ? ok : bad).add("no other OPD field changed state (" + diffMaps(mid, after) + ")");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0014 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(14) @Tag("ACC_14")
    void ipdFieldLabelsAndTypes() {
        run("Billing", "Accounting - IPD Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Observe the IPD section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Single Voucher/Day = Radio button; Multiple Voucher/Day = Radio button.\n2. Single Ledger = Radio button; Multiple Ledger = Radio button.\n3. Income = Text box with ledger search (Non-mandatory).\n4. Show Concession Ledger = Checkbox; Concession ledger = Text box with ledger search (Non-mandatory).\n5. Cr(Debtor) = Text box with ledger search (Non-mandatory).\n6. Cash = Text box with ledger search (Non-mandatory).\n7. Seperate Refund/Expense A/c = Checkbox; Refund = Text box with ledger search (Non-mandatory).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Single Voucher/Day", "Multiple Voucher/Day", "Single Ledger", "Multiple Ledger", "Income", "Show Concession Ledger", "Cr(Debtor)", "Cash", "Seperate Refund/Expense A/c", "Refund");
            kindsCheck(ok, bad, new String[][]{{"ipdsinglevoucherperday", "radio"}, {"ipdsingleledger", "radio"}, {"ipdincome", "ledger"}, {"isipdshowconledger", "checkbox"}, {"ipdconledger", "ledger"}, {"ipdcredit", "ledger"}, {"ipdcash", "ledger"}, {"isipdrefundaccount", "checkbox"}, {"ipdrefund", "ledger"}});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0015 - FT-03: Default & Dropdown */
    @Test @Order(15) @Tag("ACC_15")
    void ipdDefaultStateAndDependentFields() {
        run("Billing", "Accounting - IPD Default State and Dependent Fields", "Open System Configuration > Accounting from the sidebar; Select a location that has saved account configuration > Observe the IPD section > Observe and verify all Default & Dropdown Value in the screen",
            "1. Radio buttons, checkboxes and ledger names show the saved values of the location.\n2. Income is disabled when Multiple Ledger is selected and enabled when Single Ledger is selected.\n3. Concession ledger is disabled when Show Concession Ledger is unchecked.\n4. Refund is disabled when Seperate Refund/Expense A/c is unchecked.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            savedMatches(ok, bad, "ipd", new String[]{"ipdsinglevoucherperday", "ipdsingleledger", "isipdshowconledger", "isipdrefundaccount"}, new String[]{"ipdincome", "ipdconledger", "ipdcredit", "ipdcash", "ipdrefund"});
            enabledRule(ok, bad, "ipdincome", screen.radioValue("ipdsingleledger").equals("1"), "Income follows Single Ledger");
            enabledRule(ok, bad, "ipdconledger", screen.checked("isipdshowconledger"), "Concession ledger follows Show Concession Ledger");
            enabledRule(ok, bad, "ipdrefund", screen.checked("isipdrefundaccount"), "Refund follows Seperate Refund/Expense A/c");
            enabledRule(ok, bad, "ipdcredit", true, "Cr(Debtor) enabled");
            enabledRule(ok, bad, "ipdcash", true, "Cash enabled");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0016 - FT-04: Validation & Negative */
    @Test @Order(16) @Tag("ACC_16")
    void ipdSingleMultipleLedgerToggle() {
        run("Billing", "Accounting - IPD Single/Multiple Ledger Toggle", "Open System Configuration > Accounting from the sidebar; Select Multiple Ledger in the IPD section > Observe the Income field > Select Single Ledger > Observe the Income field",
            "1. Income field is disabled when Multiple Ledger is selected.\n2. Income field is enabled when Single Ledger is selected.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            radioDependent(ok, bad, "ipdsingleledger", "ipdincome", "Income");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0017 - FT-04: Validation & Negative */
    @Test @Order(17) @Tag("ACC_17")
    void ipdConcessionAndRefundCheckboxes() {
        run("Billing", "Accounting - IPD Concession and Refund Checkboxes", "Open System Configuration > Accounting from the sidebar; Tick Show Concession Ledger > Observe Seperate Refund/Expense A/c, Concession ledger and Refund > Tick Seperate Refund/Expense A/c > Observe Show Concession Ledger, Concession ledger and Refund",
            "1. Concession ledger is enabled only while Show Concession Ledger is ticked.\n2. Refund is enabled only while Seperate Refund/Expense A/c is ticked.\n3. Whether the two IPD checkboxes exclude each other is confirmed against Clarification C-03.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            screen.setChecked("isipdshowconledger", false);
            screen.setChecked("isipdrefundaccount", false);
            screen.setChecked("isipdshowconledger", true);
            boolean refundAfterConcession = screen.checked("isipdrefundaccount");
            (screen.enabled("ipdconledger") ? ok : bad).add("Concession ledger enabled while Show Concession Ledger is ticked");
            screen.setChecked("isipdrefundaccount", true);
            boolean concessionAfterRefund = screen.checked("isipdshowconledger");
            (screen.enabled("ipdrefund") ? ok : bad).add("Refund enabled while Seperate Refund/Expense A/c is ticked");
            screen.setChecked("isipdshowconledger", false);
            (!screen.enabled("ipdconledger") ? ok : bad).add("Concession ledger disabled when Show Concession Ledger is unticked");
            screen.setChecked("isipdrefundaccount", false);
            (!screen.enabled("ipdrefund") ? ok : bad).add("Refund disabled when Seperate Refund/Expense A/c is unticked");
            String rule = "IPD checkboxes observed: ticking Show Concession Ledger left Seperate Refund/Expense A/c " + (refundAfterConcession ? "ticked" : "unticked") + "; ticking Seperate Refund/Expense A/c left Show Concession Ledger " + (concessionAfterRefund ? "ticked" : "unticked") + " (open question C-03)";
            dev.add(rule);
            if (!refundAfterConcession && !concessionAfterRefund) {
                // OPD excludes the pair, IPD does not: recorded as a known observation, not asserted as a defect (the IPD rule is an open clarification)
                knownIssues.add("IPD: Show Concession Ledger and Seperate Refund/Expense A/c can be ticked together (OPD unticks the other). Intended IPD rule is open question C-03.");
            }
            return verdict(ok, bad, rule);
        });
    }

    /** ACC_FT1_UI_0018 - FT-05: Button & Role Behaviour */
    @Test @Order(18) @Tag("ACC_18")
    void ipdSingleMultipleVoucherPerDay() {
        run("Billing", "Accounting - IPD Single/Multiple Voucher Per Day", "Open System Configuration > Accounting from the sidebar; Select Single Voucher/Day, then Multiple Voucher/Day > Observe the IPD section after each selection",
            "1. Only one of Single Voucher/Day / Multiple Voucher/Day can be selected at a time.\n2. No other IPD field changes state.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            Map<String, String> before = enabledMap();
            screen.selectRadio("ipdsinglevoucherperday", "1");
            (screen.radioValue("ipdsinglevoucherperday").equals("1") && screen.checkedRadios("ipdsinglevoucherperday") == 1 ? ok : bad).add("Single Voucher/Day selected, one radio checked");
            Map<String, String> mid = enabledMap();
            screen.selectRadio("ipdsinglevoucherperday", "0");
            (screen.radioValue("ipdsinglevoucherperday").equals("0") && screen.checkedRadios("ipdsinglevoucherperday") == 1 ? ok : bad).add("Multiple Voucher/Day selected, one radio checked");
            Map<String, String> after = enabledMap();
            (mid.equals(after) ? ok : bad).add("no other IPD field changed state (" + diffMaps(mid, after) + ")");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0019 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(19) @Tag("ACC_19")
    void generalSectionFieldLabelsAndTypes() {
        run("Billing", "Accounting - General Section Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Observe the General section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Deposit / Receipt = Text box with ledger search (Non-mandatory).\n2. TDS = Text box with ledger search (Non-mandatory).\n3. Both fields enabled and show the saved ledger names of the location.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Deposit / Receipt", "TDS");
            kindsCheck(ok, bad, new String[][]{{"advanceledger", "ledger"}, {"tdsaccount", "ledger"}});
            enabledRule(ok, bad, "advanceledger", true, "Deposit / Receipt enabled");
            enabledRule(ok, bad, "tdsaccount", true, "TDS enabled");
            savedMatches(ok, bad, "general", new String[]{}, new String[]{"advanceledger", "tdsaccount"});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0020 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(20) @Tag("ACC_20")
    void doctorBillFieldLabelsAndTypes() {
        run("Billing", "Accounting - Doctor Bill Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Observe the Doctor Bill section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Single Voucher/Day = Radio button; Multiple Voucher/Day = Radio button.\n2. Payable = Text box with ledger search (Non-mandatory).\n3. Single = Radio button; Multiple = Radio button.\n4. Expense = Text box with ledger search (Non-mandatory).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Single Voucher/Day", "Multiple Voucher/Day", "Payable", "Single", "Multiple", "Expense");
            kindsCheck(ok, bad, new String[][]{{"doctorbillsinglevoucherperday", "radio"}, {"doctorbillpayable", "ledger"}, {"doctorbillsingleledger", "radio"}, {"doctorbillexpense", "ledger"}});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0021 - FT-04: Validation & Negative */
    @Test @Order(21) @Tag("ACC_21")
    void doctorBillDependentFields() {
        run("Billing", "Accounting - Doctor Bill Dependent Fields", "Open System Configuration > Accounting from the sidebar; Select Multiple Voucher/Day and observe Payable > Select Single Voucher/Day and observe Payable > Select Multiple and observe Expense > Select Single and observe Expense",
            "1. Payable is disabled when Multiple Voucher/Day is selected and enabled when Single Voucher/Day is selected.\n2. Expense is disabled when Multiple is selected and enabled when Single is selected.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            radioDependent(ok, bad, "doctorbillsinglevoucherperday", "doctorbillpayable", "Payable");
            radioDependent(ok, bad, "doctorbillsingleledger", "doctorbillexpense", "Expense");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0022 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(22) @Tag("ACC_22")
    void referringDoctorBillFieldLabelsAndTypes() {
        run("Billing", "Accounting - Referring Doctor Bill Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Observe the Referring Doctor Bill section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Single Voucher/Day = Radio button; Multiple Voucher/Day = Radio button.\n2. Payable = Text box with ledger search (Non-mandatory).\n3. Single = Radio button; Multiple = Radio button.\n4. Expense = Text box with ledger search (Non-mandatory).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Single Voucher/Day", "Multiple Voucher/Day", "Payable", "Single", "Multiple", "Expense");
            kindsCheck(ok, bad, new String[][]{{"refdoctorbillsinglevoucherperday", "radio"}, {"refdoctorbillpayable", "ledger"}, {"refdoctorbillsingleledger", "radio"}, {"refdoctorbillexpense", "ledger"}});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0023 - FT-04: Validation & Negative */
    @Test @Order(23) @Tag("ACC_23")
    void referringDoctorBillDependentFields() {
        run("Billing", "Accounting - Referring Doctor Bill Dependent Fields", "Open System Configuration > Accounting from the sidebar; Select Multiple Voucher/Day and observe Payable > Select Single Voucher/Day and observe Payable > Select Multiple and observe Expense > Select Single and observe Expense",
            "1. Payable is disabled when Multiple Voucher/Day is selected and enabled when Single Voucher/Day is selected.\n2. Expense is disabled when Multiple is selected and enabled when Single is selected.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            radioDependent(ok, bad, "refdoctorbillsinglevoucherperday", "refdoctorbillpayable", "Payable");
            radioDependent(ok, bad, "refdoctorbillsingleledger", "refdoctorbillexpense", "Expense");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0024 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(24) @Tag("ACC_24")
    void purchaseFieldLabelsAndTypes() {
        run("Inventory", "Accounting - Purchase Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Expand the Inventory panel > Observe the Purchase section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Single Voucher/Day = Radio button; Multiple Voucher/Day = Radio button.\n2. Payable = Text box with ledger search (Non-mandatory).\n3. Single = Radio button; Multiple = Radio button; Expense = Text box with ledger search (Non-mandatory).\n4. Seperate Ledger For Return = Checkbox; Supplier Return Note = Text box with ledger search (Non-mandatory).\n5. Discount = Text box with ledger search (Non-mandatory).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Inventory");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Single Voucher/Day", "Multiple Voucher/Day", "Payable", "Single", "Multiple", "Expense", "Seperate Ledger For Return", "Supplier Return Note", "Discount");
            kindsCheck(ok, bad, new String[][]{{"purchasesinglevoucherperday", "radio"}, {"purchasepayable", "ledger"}, {"purchasesingleledger", "radio"}, {"purchaseexpense", "ledger"}, {"purchaseseperateledgerforreturn", "checkbox"}, {"grnreturn", "ledger"}, {"invpurchasediscount", "ledger"}});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0025 - FT-04: Validation & Negative */
    @Test @Order(25) @Tag("ACC_25")
    void purchaseDependentFields() {
        run("Inventory", "Accounting - Purchase Dependent Fields", "Open System Configuration > Accounting from the sidebar; Expand the Inventory panel > Toggle Single Voucher/Day / Multiple Voucher/Day and observe Payable > Toggle Single / Multiple and observe Expense > Tick and untick Seperate Ledger For Return and observe Supplier Return Note",
            "1. Payable is enabled only when Single Voucher/Day is selected.\n2. Expense is enabled only when Single is selected.\n3. Supplier Return Note is enabled only while Seperate Ledger For Return is ticked.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Inventory");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            radioDependent(ok, bad, "purchasesinglevoucherperday", "purchasepayable", "Payable");
            radioDependent(ok, bad, "purchasesingleledger", "purchaseexpense", "Expense");
            checkDependent(ok, bad, "purchaseseperateledgerforreturn", "grnreturn", "Supplier Return Note");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0026 - FT-02: Field Label, Type & Mandatory */
    @Test @Order(26) @Tag("ACC_26")
    void saleFieldLabelsAndTypes() {
        run("Inventory", "Accounting - Sale Field Labels and Types", "Open System Configuration > Accounting from the sidebar; Expand the Inventory panel > Observe the Sale section > Observe and verify all Field Label, Type & Mandatory icon in the screen",
            "1. Single Voucher/Day = Radio button; Multiple Voucher/Day = Radio button.\n2. Payable = Text box with ledger search (Non-mandatory).\n3. Single = Radio button; Multiple = Radio button; Income = Text box with ledger search (Non-mandatory).\n4. Seperate Ledger For Return = Checkbox; Sale Return = Text box with ledger search (Non-mandatory).\n5. Discount, Cash and Write Off = Text boxes with ledger search (Non-mandatory).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Inventory");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            labelsCheck(ok, bad, "Single Voucher/Day", "Multiple Voucher/Day", "Payable", "Single", "Multiple", "Income", "Seperate Ledger For Return", "Sale Return", "Discount", "Cash", "Write Off");
            kindsCheck(ok, bad, new String[][]{{"salesinglevoucherperday", "radio"}, {"salepayable", "ledger"}, {"salesingleledger", "radio"}, {"saleexpense", "ledger"}, {"saleseperateledgerforreturn", "checkbox"}, {"salereturn", "ledger"}, {"invsalediscount", "ledger"}, {"invcash", "ledger"}, {"scrapsale", "ledger"}});
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0027 - FT-04: Validation & Negative */
    @Test @Order(27) @Tag("ACC_27")
    void saleDependentFields() {
        run("Inventory", "Accounting - Sale Dependent Fields", "Open System Configuration > Accounting from the sidebar; Expand the Inventory panel > Toggle Single Voucher/Day / Multiple Voucher/Day and observe Payable > Toggle Single / Multiple and observe Income > Tick and untick Seperate Ledger For Return and observe Sale Return",
            "1. Payable is enabled only when Single Voucher/Day is selected.\n2. Income is enabled only when Single is selected.\n3. Sale Return is enabled only while Seperate Ledger For Return is ticked.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Inventory");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            radioDependent(ok, bad, "salesinglevoucherperday", "salepayable", "Payable");
            radioDependent(ok, bad, "salesingleledger", "saleexpense", "Income");
            checkDependent(ok, bad, "saleseperateledgerforreturn", "salereturn", "Sale Return");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0028 - FT-04: Validation & Negative */
    @Test @Order(28) @Tag("ACC_28")
    void ledgerSearchMinimumCharacters() {
        run("Ledger search", "Accounting - Ledger Search Minimum Characters", "Open System Configuration > Accounting from the sidebar; Click an enabled ledger field (e.g., OPD Cash) > Clear the text and type 1 character > Type a second character",
            "1. No ledger suggestions shown after 1 character.\n2. Ledger suggestions shown after 2 characters.\n3. Suggestion list does not overlap other fields in a way that blocks selection.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            String field = "opdcash";
            if (!screen.enabled(field)) return automationFailure(field + " is not enabled");
            String two = seed(field);
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            SearchResult one = screen.search(field, two.substring(0, 1), 2500);
            (one.requestsSent == 0 && !one.containerVisible ? ok : bad).add("after 1 character: requests " + one.requestsSent + ", list visible " + one.containerVisible);
            SearchResult s2 = screen.search(field, two, 6000);
            (s2.requestsSent > 0 && s2.status == 200 ? ok : bad).add("after 2 characters '" + two + "': requests " + s2.requestsSent + ", status " + s2.status + ", ledgers returned " + s2.names.size());
            if (s2.requestsSent > 0 && s2.itemRows == 0 && !s2.names.isEmpty()) return notLocated("the search request was sent and returned " + s2.names.size() + " ledgers, but the suggestion rows could not be located in the DOM; " + String.join("; ", ok));
            // no ledger matching the text = no list to show
            if (s2.names.isEmpty()) return dataMissing("the ledger search for '" + two + "' answered normally but no ledger is set up for it; " + String.join("; ", ok));
            (s2.containerVisible ? ok : bad).add("suggestion list shown (" + s2.itemRows + " rows)");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0029 - FT-05: Button & Role Behaviour */
    @Test @Order(29) @Tag("ACC_29")
    void ledgerSearchSelectValue() {
        run("Ledger search", "Accounting - Ledger Search Select Value", "Open System Configuration > Accounting from the sidebar; Click an enabled ledger field > Type at least 2 characters of an existing ledger name > Select a ledger from the suggestion list",
            "1. Matching ledger names listed (page size 25 per the list).\n2. Selected ledger name is placed in the field.\n3. Other fields remain unchanged.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            String field = "opdcash";
            String text = seed(field);
            Map<String, String> before = screen.snapshot();
            SearchResult s = screen.search(field, text, 6000);
            if (s.requestsSent == 0) return automationFailure("no ledger search request was sent for '" + text + "'");
            if (s.names.isEmpty()) return dataMissing("the live ledger list returned no ledger for '" + text + "' (taken from the field's own saved value)");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (s.names.size() <= 25 ? ok : bad).add(s.names.size() + " ledgers returned (page size 25)");
            if (!screen.pickSuggestion(field, s.names)) return notLocated("search returned " + s.names.size() + " ledgers but no suggestion row could be clicked; the row markup is not verified");
            String picked = screen.value(field);
            if (picked != null && s.names.stream().anyMatch(n -> n.equalsIgnoreCase(picked.trim()))) ok.add("selected ledger '" + picked + "' is in the field"); else bad.add("field holds '" + picked + "' which is not one of the suggested ledgers");
            Map<String, String> after = screen.snapshot();
            List<String> changed = new ArrayList<>();
            for (String k : before.keySet()) if (!k.equals(field) && !before.get(k).equals(after.get(k))) changed.add(k);
            (changed.isEmpty() ? ok : bad).add("other fields changed: " + changed);
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0030 - FT-04: Validation & Negative */
    @Test @Order(30) @Tag("ACC_30")
    void ledgerSearchNoMatch() {
        run("Ledger search", "Accounting - Ledger Search No Match", "Open System Configuration > Accounting from the sidebar; Click an enabled ledger field > Type at least 2 characters that match no ledger (e.g., ZZZZ) > Observe the suggestion list",
            "1. No suggestions displayed for the non-matching text.\n2. Behaviour of the typed text on [Save] is confirmed against Clarification C-04.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            String field = "opdcash";
            String junk = "zzq" + (System.currentTimeMillis() % 100000);
            SearchResult s = screen.search(field, junk, 6000);
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (s.requestsSent > 0 ? ok : bad).add("search request sent for '" + junk + "'");
            (s.names.isEmpty() ? ok : bad).add("ledgers returned: " + s.names.size());
            (s.itemRows == 0 ? ok : bad).add("suggestion rows shown: " + s.itemRows);
            String held = screen.value(field);
            String tpa = screen.scopeValue(field, "tpaopdcashledgerid");
            ok.add("typed text stays in the field ('" + held + "'); linked ledger id after the search: '" + tpa + "' (Save behaviour not exercised - open question C-04)");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0031 - FT-05: Button & Role Behaviour */
    @Test @Order(31) @Tag("ACC_31")
    void ledgerSearchEachField() {
        run("Ledger search", "Accounting - Ledger Search Each Field", "Open System Configuration > Accounting from the sidebar; For each enabled ledger field in Billing and Inventory, type 2 characters of an existing ledger name > Observe the suggestion list for each field",
            "1. Suggestion list appears directly below the field being edited for every ledger field.\n2. Selecting a value fills only the field being edited.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            int tested = 0;
            for (String panel : List.of("Billing", "Inventory")) {
                screen.ensurePanelOpen(panel);
                for (String f : screen.enabledLedgerFields()) {
                    if (!screen.visible(f)) continue;
                    String t = seed(f);
                    SearchResult s = screen.search(f, t, 5000);
                    tested++;
                    if (s.requestsSent > 0 && s.status == 200) ok.add(f + ": search sent ('" + t + "', " + s.names.size() + " ledgers)");
                    else bad.add(f + ": no successful search for '" + t + "' (" + s);
                    if (s.itemRows > 0 && !s.containerBelowField) bad.add(f + ": suggestion list is not aligned under its own field");
                }
            }
            dev.add("Each-field search: tested " + tested + " enabled ledger fields of " + screen.allLedgerFields().size() + " total; disabled fields were skipped by design");
            if (tested == 0) return automationFailure("no enabled ledger field found");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0032 - FT-04: Validation & Negative */
    @Test @Order(32) @Tag("ACC_32")
    void ledgerSearchSpecialCharacters() {
        run("Ledger search", "Accounting - Ledger Search Special Characters", "Open System Configuration > Accounting from the sidebar; Click an enabled ledger field > Type special characters (e.g., %%, '', <>)  > Observe the screen",
            "1. Screen does not break or show an error page.\n2. No suggestions or only valid matches shown.", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            String field = "opdcash";
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            int errs0 = screen.consoleErrors.size(), fail0 = screen.apiFailures.size();
            for (String t : new String[]{"%%", "''", "<>"}) {
                SearchResult s = screen.search(field, t, 3000);
                boolean alive = screen.isVisible(AccountingConfigurationPage.LOCATION_SELECT) && screen.exists(field);
                (alive ? ok : bad).add("'" + t + "': screen still responsive; search requests " + s.requestsSent + ", status " + s.status);
                if (s.status >= 500) bad.add("'" + t + "': server error " + s.status);
            }
            (screen.consoleErrors.size() == errs0 ? ok : bad).add("new console errors: " + screen.consoleErrors.subList(errs0, screen.consoleErrors.size()));
            (screen.apiFailures.size() == fail0 ? ok : bad).add("new failed responses: " + screen.apiFailures.subList(fail0, screen.apiFailures.size()));
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0033 - FT-05: Button & Role Behaviour */
    @Test @Order(33) @Tag("ACC_33")
    void saveButton() {
        run("Save, Clear and access", "Accounting - Save Button", "Open System Configuration > Accounting from the sidebar; Select a test location > Change one ledger value by selecting a ledger from the suggestion list > Click [Save]",
            "1. Success message for account details updated displayed (message text per application resource file).\n2. Screen reloads the saved configuration of the location.\n3. The changed value is retained after the reload.", () -> {
            return blockedResult("changing a ledger value and clicking [Save] writes the live accounting mapping. " + saveBlockReason() + "");
        });
    }

    /** ACC_FT1_UI_0034 - FT-05: Button & Role Behaviour */
    @Test @Order(34) @Tag("ACC_34")
    void saveWithoutChanges() {
        run("Save, Clear and access", "Accounting - Save Without Changes", "Open System Configuration > Accounting from the sidebar; Select a test location > Click [Save] without changing any field",
            "1. Existing values are saved unchanged.\n2. Success message displayed and values remain as before.", () -> {
            return blockedResult("clicking [Save] without changes still rewrites the live accounting mapping. " + saveBlockReason() + "");
        });
    }

    /** ACC_FT1_UI_0035 - FT-05: Button & Role Behaviour */
    @Test @Order(35) @Tag("ACC_35")
    void saveRadioAndCheckboxChanges() {
        run("Save, Clear and access", "Accounting - Save Radio and Checkbox Changes", "Open System Configuration > Accounting from the sidebar; Select a test location > Change a voucher radio, a ledger radio and a checkbox in the OPD section > Click [Save] > Refresh the screen through System Configuration > Accounting and select the same location",
            "1. Success message displayed.\n2. Changed radio and checkbox values are shown after reopening the screen.\n3. Disabled/enabled states of the dependent fields match the saved values.", () -> {
            return blockedResult("saving radio and checkbox changes rewrites the live accounting mapping and the persisted state cannot be verified without it. " + saveBlockReason() + "");
        });
    }

    /** ACC_FT1_UI_0036 - FT-04: Validation & Negative */
    @Test @Order(36) @Tag("ACC_36")
    void saveFailureMessage() {
        run("Save, Clear and access", "Accounting - Save Failure Message", "Open System Configuration > Accounting from the sidebar; Select a test location > Trigger a save that the server rejects (as agreed with the application owner) > Observe the screen",
            "1. Failure message displayed (message text per application resource file).\n2. Entered values are not reported as saved.\n3. Screen remains usable.", () -> {
            return blockedResult("a save failure can only be provoked by sending a save request, and no way to cause a server-side failure has been agreed. " + saveBlockReason() + "");
        });
    }

    /** ACC_FT1_UI_0037 - FT-05: Button & Role Behaviour */
    @Test @Order(37) @Tag("ACC_37")
    void clearButton() {
        run("Save, Clear and access", "Accounting - Clear Button", "Open System Configuration > Accounting from the sidebar; Select a test location > Change several fields without saving > Click [Clear]",
            "1. Unsaved changes are discarded.\n2. Fields show the last saved configuration of the location.\n3. Location selection is retained (confirm against Clarification C-06).", () -> {
            if (!fresh()) return automationFailure("the Accounting screen did not open");
            screen.ensurePanelOpen("Billing");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            String loc = screen.locationText();
            Map<String, String> saved = screen.snapshot();
            int writes0 = screen.blockedWrites.size();
            boolean flip = screen.radioValue("opdsinglevoucherperday").equals("1");
            screen.selectRadio("opdsinglevoucherperday", flip ? "0" : "1");
            screen.selectRadio("ipdsingleledger", screen.radioValue("ipdsingleledger").equals("1") ? "0" : "1");
            Map<String, String> edited = screen.snapshot();
            (!edited.equals(saved) ? ok : bad).add("unsaved edits made in the browser (" + diffMaps(saved, edited) + ")");
            boolean reloaded = screen.clickClear();
            (reloaded ? ok : bad).add("[Clear] requested the saved configuration again");
            Map<String, String> cleared = screen.snapshot();
            (cleared.equals(saved) ? ok : bad).add("fields show the last saved configuration again (differences: " + diffMaps(saved, cleared) + ")");
            (screen.locationText().equals(loc) ? ok : bad).add("Location stays '" + screen.locationText() + "' (was '" + loc + "'; open question C-06)");
            (screen.blockedWrites.size() == writes0 ? ok : bad).add("Clear sent no write request (blocked writes " + (screen.blockedWrites.size() - writes0) + ")");
            return verdict(ok, bad);
        });
    }

    /** ACC_FT1_UI_0038 - FT-05: Button & Role Behaviour */
    @Test @Order(38) @Tag("ACC_38")
    void savePersistsPerLocation() {
        run("Save, Clear and access", "Accounting - Save Persists Per Location", "Open System Configuration > Accounting from the sidebar; Select location A and save a changed ledger value > Select location B > Select location A again",
            "1. Values saved for location A are shown again for location A.\n2. Location B values are not changed by the save made for location A.", () -> {
            return blockedResult("persistence per location needs a save on one location and a check on another; only one location exists and no dedicated test location is configured. " + saveBlockReason() + "");
        });
    }

    /** ACC_FT1_UI_0039 - FT-05: Button & Role Behaviour */
    @Test @Order(39) @Tag("ACC_39")
    void roleAccess() {
        run("Save, Clear and access", "Accounting - Role Access", "Observe the navigation menu > Attempt to open Accounting through the menu",
            "1. Role-based access is enforced.\n2. Only authorised roles can open and save the Accounting screen.\n3. Unauthorised user does not see the menu path or cannot open the screen.", () -> {
            String u = cfgValue("devhis.noaccess.user", "DEVHIS_NOACCESS_USER"), p = cfgValue("devhis.noaccess.pass", "DEVHIS_NOACCESS_PASS");
            if (u.isEmpty() || p.isEmpty()) return dataMissing("no restricted account configured - set DEVHIS_NOACCESS_USER and DEVHIS_NOACCESS_PASS (a user without System Configuration access)");
            com.microsoft.playwright.BrowserContext ctx = null;
            try {
                ctx = page.context().browser().newContext(DevHisBase.contextOptions());
                Page p2 = ctx.newPage();
                AccountingConfigurationPage other = new AccountingConfigurationPage(p2);
                other.installGuards();
                new LoginPage(p2).login(BASE, u, p);
                boolean link = other.accountingMenuVisible();
                if (link) return defect("the restricted account '" + u + "' can see the Accounting menu entry");
                return passed("restricted account: Accounting is not offered under System Configuration; Save was not clicked; blocked writes " + other.blockedWrites.size());
            } finally {
                if (ctx != null) try { ctx.close(); } catch (Exception ignore) { }
            }
        });
    }
}
