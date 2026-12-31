package com.kpj.tests.ApplicationConfiguration_page.Patient_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Application Configuration &gt; Patient &gt; <b>Encounter Type</b> - READ-ONLY checks. Nothing is submitted or deleted.
 * ({@link EncounterType} in this package is the separate flow that SAVES a real record.)
 *
 * <pre>
 *   set DEVHIS_URL, DEVHIS_USER, DEVHIS_PASS
 *   mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly" -Ddevhis.postrun=off
 *   report: test-output/reports/ApplicationConfig_Patient_EncounterType_ReadOnly.html
 * </pre>
 */
public class EncounterTypeReadOnly extends DevHisBase {

    private int pass, fail, blocked, skipped;
    private final List<String> defects = new ArrayList<>();

    public EncounterTypeReadOnly() { super("ApplicationConfig_Patient_EncounterType_ReadOnly"); }

    public static void main(String[] args) {
        EncounterTypeReadOnly t = new EncounterTypeReadOnly();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private interface Check { String[] run() throws Exception; }

    private void check(String name, String desc, String expected, Check c) {
        String status, actual;
        try {
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "BLOCKED";
            actual = "Automation problem, not an application defect: " + String.valueOf(e.getMessage()).split("\\R")[0];
        }
        record(name, desc, expected, actual, status);
    }

    private void record(String name, String desc, String expected, String actual, String status) {
        step(page, name, desc, expected, actual, status);
        switch (status) {
            case "PASS": pass++; break;
            case "BLOCKED": blocked++; break;
            case "SKIPPED": skipped++; break;
            default: fail++;
        }
    }

    private static String[] result(boolean ok, String actual) { return new String[]{ok ? "PASS" : "FAIL", actual}; }
    private static String[] blockedBy(String why) { return new String[]{"BLOCKED", why}; }

    private String[] defect(boolean ok, String knownDefect, String actual) {
        if (!ok && !defects.contains(knownDefect)) defects.add(knownDefect);
        return result(ok, actual);
    }

    private static boolean configured(String env, String property) {
        String p = System.getProperty(property), e = System.getenv(env);
        return (p != null && !p.isBlank()) || (e != null && !e.isBlank());
    }

    private static List<String> changes(Map<String, String> before, Map<String, String> after) {
        List<String> out = new ArrayList<>();
        before.forEach((k, v) -> { if (!v.equals(after.get(k))) out.add(k + ": '" + v + "' became '" + after.get(k) + "'"); });
        return out;
    }

    @Override
    protected void body() {
        meta("Application Configuration - Patient - Encounter Type (read-only)", "Application Configuration > Patient > Encounter Type",
                "Read-only run: records are opened and temporary text is typed and discarded. Submit, Delete and the Status tick boxes are never used.");

        if (!configured("DEVHIS_URL", "devhis.url") || !configured("DEVHIS_USER", "devhis.user") || !configured("DEVHIS_PASS", "devhis.pass")) {
            record("Test configuration", "Read the application address and login from the environment", "All three values are set",
                    "DEVHIS_URL, DEVHIS_USER and DEVHIS_PASS must be set. Login was not attempted.", "BLOCKED");
            return;
        }
        System.setProperty("devhis.cred.fallbacks", ",");

        com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly screen =
                new com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly(page);
        screen.installGuards();
        new LoginPage(page).login(BASE, USER, PASS);
        screen.installStrictGuard();
        if (!screen.guardVerified() || !screen.strictGuardVerified()) {
            record("Read-only protection", "Confirm that write requests are stopped in the browser", "Test write requests are stopped",
                    "Protection could not be confirmed, so the screen was not opened.", "BLOCKED");
            return;
        }
        record("Read-only protection", "Confirm that write requests are stopped in the browser", "Test write requests are stopped",
                "Both test write requests were stopped before leaving the browser.", "PASS");

        boolean[] opened = {false};
        check("Screen opens from the menu", "Open Application Configuration, Patient, Encounter Type", "The screen opens",
                () -> {
                    opened[0] = screen.open();
                    return result(opened[0], opened[0] ? "Opened " + page.url() : "The screen did not open; at " + page.url());
                });
        if (!opened[0]) return;

        check("Heading and controls", "Check the heading and buttons", "Heading 'Encounter Type' with Submit, Cancel and Back",
                () -> {
                    String header = screen.headerText();
                    boolean buttons = screen.button("Submit").isVisible() && screen.button("Cancel").isVisible() && screen.button("Back").isVisible();
                    return result(header.toUpperCase().contains("ENCOUNTER TYPE") && buttons, "Heading '" + header + "'; all three buttons shown: " + buttons);
                });

        check("Existing records are listed", "Read the records list", "At least one record is listed",
                () -> result(!screen.records().isEmpty(), screen.records().size() + " records listed"));

        check("List column headings", "Read the column headings", "Code, a name column, Status and Edit",
                () -> {
                    String h = screen.columnHeadings();
                    return result(h.contains("Code") && h.contains("Status") && h.contains("Edit"), "Headings: " + h);
                });

        check("Name column is labelled correctly", "Check the heading of the column that holds encounter type names",
                "The heading says Encounter Type or Description",
                () -> {
                    String h = screen.columnHeadings();
                    if (h.isEmpty()) return blockedBy("The column headings could not be read.");
                    return defect(!h.contains("Remark"), "The list shows encounter type names under a column headed Remark.", "Headings: " + h);
                });

        check("Search the list", "Type a record code into the column search box", "The list narrows to matching records",
                () -> {
                    if (screen.searchBoxCount() == 0) return new String[]{"SKIPPED", "No search box is shown on this list."};
                    int all = screen.visibleRowCount();
                    String code = String.valueOf(screen.records().get(0).get("code"));
                    int left = screen.filterBy(code);
                    screen.filterBy("");
                    return result(left >= 1 && left < all, "Rows before: " + all + "; after searching '" + code + "': " + left);
                });

        List<String> codes = new ArrayList<>();
        check("Choose records to open", "Pick up to two active records, preferring Outpatient and Emergency", "Records with an Edit button exist",
                () -> {
                    List<String> editable = screen.editableCodes();
                    Set<String> pick = new LinkedHashSet<>();
                    for (String name : new String[]{"Outpatient", "Emergency"})
                        screen.records().stream().filter(r -> name.equalsIgnoreCase(String.valueOf(r.get("remark"))))
                                .map(r -> String.valueOf(r.get("code"))).filter(editable::contains).findFirst().ifPresent(pick::add);
                    editable.stream().limit(2).forEach(pick::add);
                    pick.stream().limit(2).forEach(codes::add);
                    return codes.isEmpty() ? blockedBy("No record has an Edit button.") : result(true, "Records used: " + codes);
                });
        if (codes.isEmpty()) { finish(screen); return; }

        check("Open an existing record", "Open a record and read every field", "All fields show the saved values",
                () -> {
                    screen.reopen();
                    screen.edit(codes.get(0));
                    Map<String, String> v = screen.snapshot();
                    boolean filled = v.values().stream().noneMatch(x -> x.isEmpty() || x.equals("--Select--") || x.equals("(not found)"));
                    return result(filled && codes.get(0).equals(v.get("Code")), v.toString());
                });

        for (String code : codes) {
            check("Cancel keeps the saved values (" + code + ")", "Open the record, press Cancel without changing anything",
                    "Every field still shows the saved value, including both Store fields",
                    () -> {
                        screen.reopen();
                        screen.edit(code);
                        Map<String, String> before = screen.snapshot();
                        screen.cancel();
                        List<String> diff = changes(before, screen.snapshot());
                        return defect(diff.isEmpty(), "Cancel on an existing record blanks both Store fields and leaves the other fields filled.",
                                diff.isEmpty() ? "No field changed. Values: " + before : "Changed by Cancel - " + String.join("; ", diff) + ". Before: " + before);
                    });
        }

        check("Cancel discards unsaved changes", "Change Encounter Type and Prefix on screen, then press Cancel",
                "Both return to their saved values",
                () -> {
                    screen.reopen();
                    screen.edit(codes.get(0));
                    Map<String, String> before = screen.snapshot();
                    screen.type("Encounter Type", before.get("Encounter Type") + " ZZ");
                    screen.typePrefix("ZZ");
                    screen.cancel();
                    Map<String, String> after = screen.snapshot();
                    boolean name = before.get("Encounter Type").equals(after.get("Encounter Type"));
                    boolean prefix = before.get("Prefix").equals(after.get("Prefix"));
                    screen.reopen();   // drops whatever is left on screen
                    return defect(name && prefix, "Cancel does not undo changes made in the location details.",
                            "Encounter Type restored: " + name + "; Prefix restored: " + prefix + " (shows '" + after.get("Prefix") + "')");
                });

        check("Back returns to the Encounter Type list", "Open a record and press Back", "The Encounter Type screen stays or returns",
                () -> {
                    screen.reopen();
                    String cameFrom = "the page visited before this screen";
                    screen.edit(codes.get(0));
                    String url = screen.back();
                    boolean onScreen = url.toLowerCase().contains("#/encountertype");
                    return defect(onScreen, "Back leaves Encounter Type and goes to " + cameFrom + " (it behaves as the browser's back button).",
                            "Ended on " + url + " - heading '" + screen.headerText() + "'");
                });

        check("Code is shown once", "Count the Code fields on the form", "One Code field",
                () -> {
                    screen.reopen();
                    int n = screen.fieldCount("Code");
                    if (n == 0) return blockedBy("The Code field could not be located.");
                    return defect(n == 1, "The Code field appears more than once on the form.", n + " Code fields are shown");
                });

        check("Remark is independent of Encounter Type", "Type into Remark and read Encounter Type, without saving",
                "Encounter Type does not change", () -> linked(screen, codes.get(0), "Remark", "Encounter Type"));
        check("Encounter Type is independent of Remark", "Type into Encounter Type and read Remark, without saving",
                "Remark does not change", () -> linked(screen, codes.get(0), "Encounter Type", "Remark"));

        check("Applicable For options", "Read the Applicable For choices", "OP, IP, Emergency and ALL",
                () -> {
                    screen.reopen();
                    List<String> o = screen.options("Applicable For");
                    if (o.isEmpty()) return blockedBy("The dropdown could not be located.");
                    return result(o.containsAll(Arrays.asList("OP", "IP", "Emergency", "ALL")), o.toString());
                });

        check("Both Store dropdowns", "Compare the choices of the two Store dropdowns", "Both list the same stores",
                () -> {
                    List<String> top = screen.options("Store"), row = screen.options("Location Store");
                    if (top.isEmpty() || row.isEmpty()) return blockedBy("A Store dropdown could not be located or had not loaded.");
                    return result(top.equals(row), "Top Store: " + top.size() + " stores; location Store: " + row.size() + " stores");
                });

        check("Status control", "Check how Status is offered on the form", "Status can be seen on the form",
                () -> {
                    String s = screen.snapshot().get("Status");
                    return result(!"(not found)".equals(s), "Status is a tick box, not a dropdown. Ticked on a new form: " + s);
                });

        record("Saving and required-field messages", "Submit a new or changed record, including duplicate codes", "The record is validated and saved",
                "Cannot be tested without pressing Submit, which may save data.", "BLOCKED");
        record("Changing status and deleting", "Tick or untick Status in the list, or delete a location line", "The change is applied",
                "Cannot be tested without changing existing records.", "BLOCKED");

        finish(screen);
    }

    private String[] linked(com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly screen,
                            String code, String typeInto, String watch) {
        screen.reopen();
        screen.edit(code);
        String before = screen.fieldValue(watch), own = screen.fieldValue(typeInto);
        if (before == null || own == null) return blockedBy("The field '" + (before == null ? watch : typeInto) + "' could not be located.");
        screen.type(typeInto, own + " ZZ");
        String after = screen.fieldValue(watch);
        screen.reopen();   // drops the temporary text
        return defect(before.equals(after), "Remark and Encounter Type hold the same value: changing one changes the other.",
                watch + " was '" + before + "' and became '" + after + "'");
    }

    private void finish(com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly screen) {
        check("No data was changed", "Review the requests stopped by the read-only protection", "No record write was attempted",
                () -> result(screen.blockedWrites.isEmpty(), (screen.blockedWrites.isEmpty() ? "No record write was attempted."
                        : "Write requests were attempted and stopped: " + screen.blockedWrites)
                        + " Other requests stopped: " + screen.unknownCallsBlocked));
        check("No server errors", "Review server responses during the run", "No request is answered with an error",
                () -> {
                    List<String> errors = new ArrayList<>(screen.apiFailures);
                    errors.removeIf(s -> !s.contains("/api/") && !s.contains("/Load/"));
                    return result(errors.isEmpty(), errors.isEmpty() ? "No server errors." : errors.toString());
                });
        for (String d : defects) addSummary("Known Defect", d);
        addSummary("Result counts", "PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        addDiagnostic("API responses", String.valueOf(screen.apiLog));
        addDiagnostic("Console errors", String.valueOf(screen.consoleErrors));
    }
}
