package com.kpj.tests.Ip;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// The page object is also named DischargeDashboard - referenced by its fully-qualified name.

/**
 * IP &gt; <b>Discharge Dashboard</b> &gt; Advice Discharge ({@code #/PatientDashboardold}).
 *
 * <ol>
 *   <li>Login, open the screen, maximize, column filters.</li>
 *   <li>Confirmed box and Update on a test patient: required status, long and special-character remark, save,
 *       row locked, values kept after reopening.</li>
 *   <li>Department checklist: Close, Select All, saved ticks, Save with nothing ticked. Update is never pressed
 *       on this row, and its ticks are put back.</li>
 * </ol>
 *
 * <p><b>Writes data that cannot be undone:</b> every run confirms and locks ONE row of a patient whose name
 * contains "test" ({@code -Ddd.mrn} to choose the patient). The checklist steps use a row of
 * {@code -Ddd.dept} (default BILLING DEPARTMENT).</p>
 */
public class DischargeDashboard extends DevHisBase {

    private final String wantedMrn = System.getProperty("dd.mrn", "");
    private final String checklistDept = System.getProperty("dd.dept", "BILLING DEPARTMENT");

    private com.kpj.pages.Ip.DischargeDashboard dd;

    public DischargeDashboard() { super("IP_DischargeDashboard"); }

    public static void main(String[] args) {
        DischargeDashboard t = new DischargeDashboard();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("IP - Discharge Dashboard", "IP > Discharge Dashboard",
                "Advice Discharge: filters, confirm and update, department checklist.");

        String counter = System.getProperty("counter", "OPD-B-01");
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated", "Logged in", "PASS");

        dd = new com.kpj.pages.Ip.DischargeDashboard(page);
        boolean on = dd.navigateViaMenu();
        int total = on ? dd.records().size() : 0;
        check("Open Discharge Dashboard", "IP -> Discharge Dashboard", "The Advice Discharge list loads", on && total > 0,
                on ? total + " record(s)" : "Did not reach the screen (" + page.url() + ")");
        if (!on || total == 0) return;

        maximize();
        filters(total);
        confirmAndUpdate();
        checklist();
    }

    // ---- layout and filters ----------------------------------------------------------------------------------

    private void maximize() {
        long before = dd.listWidthPercent();
        dd.toggleMaximize();
        long wide = dd.listWidthPercent();
        check("Maximize widens the list", "Press the maximize button", "The list gets wider (full page width not required - accepted)",
                wide > before, "The list takes " + wide + "% of the page (was " + before + "%)");
    }

    private void filters(int total) {
        dd.filter("mrno", "QA-NONE-000000");
        check("MRN with no match", "Type QA-NONE-000000 under MRN", "\"No records found\"",
                dd.shown().isEmpty() && dd.listText().contains("No records found"), dd.shown().size() + " row(s)");

        Map<String, Object> first = dd.records().get(0);
        String mrn = text(first, "mrn");
        dd.filter("mrno", mrn.toLowerCase());
        List<Map<String, Object>> rows = dd.shown();
        check("Filter by MRN", "Type " + mrn.toLowerCase() + " under MRN", "Only that patient",
                !rows.isEmpty() && rows.stream().allMatch(r -> mrn.equals(r.get("mrn"))), rows.size() + " row(s)");

        String dept = text(first, "dept");
        dd.clearFilters();
        dd.filter("Department", dept);
        rows = dd.shown();
        check("Filter by Department Name", "Type " + dept, "Only matching departments",
                !rows.isEmpty() && rows.stream().allMatch(r -> text(r, "dept").toLowerCase().contains(dept.toLowerCase())),
                rows.size() + " row(s)");

        String emp = text(first, "emp");
        dd.filter("EmployeeName", emp);
        rows = dd.shown();
        check("Filter by Department and Employee Name", "Also type " + emp, "Only rows matching both",
                !rows.isEmpty() && rows.stream().allMatch(r -> text(r, "dept").toLowerCase().contains(dept.toLowerCase())
                        && text(r, "emp").toLowerCase().contains(emp.toLowerCase())), rows.size() + " row(s)");

        dd.clearFilters();
        check("Clearing the filters", "Empty all three boxes", "All " + total + " records again",
                dd.shown().size() == total, dd.shown().size() + " row(s)");

        String heading = dd.headings().stream().filter(h -> h.startsWith("Total Time")).findFirst().orElse("(none)");
        String value = dd.records().stream().map(r -> text(r, "total")).filter(v -> !v.isEmpty()).findFirst().orElse("");
        check("Total Time is shown", "Read the heading and a value", "A time value (hours and minutes format accepted)",
                value.matches("\\d+h \\d+m|\\d+"), "Value shown under \"" + heading + "\": " + value);
    }

    // ---- confirm and update one test-patient row -------------------------------------------------------------

    private void confirmAndUpdate() {
        List<Map<String, Object>> candidates = new ArrayList<>(dd.records());
        candidates.removeIf(r -> Boolean.TRUE.equals(r.get("locked"))
                || !text(r, "name").toLowerCase().contains("test")
                || text(r, "dept").equalsIgnoreCase(checklistDept)
                || (!wantedMrn.isEmpty() && !wantedMrn.equalsIgnoreCase(text(r, "mrn"))));

        String id = null;
        Map<String, Object> target = null;
        for (Map<String, Object> r : candidates.subList(0, Math.min(5, candidates.size()))) {
            dd.clearFilters();
            dd.filter("mrno", text(r, "mrn"));
            String candidate = text(r, "id");
            if (dd.clickConfirmed(candidate)) { dd.closeChecklist(); continue; }   // this department has a checklist
            id = candidate;
            target = r;
            break;
        }
        if (id == null) {
            step("Confirm and update", "Find an unconfirmed row of a test patient", "A row",
                    "NOT RUN - no unconfirmed test-patient row without a checklist", "MANUAL");
            return;
        }
        String who = text(target, "name") + " (" + text(target, "mrn") + "), " + text(target, "dept");
        addSummary("Row confirmed and locked by this run", who);

        check("Ticking Confirmed stamps the time", "Tick Confirmed for " + who, "Confirmation date and time are filled",
                dd.isTicked(id) && !text(dd.record(id), "at").isEmpty(), "Date/time: " + text(dd.record(id), "at"));
        dd.clickConfirmed(id);
        check("Unticking clears the time", "Untick Confirmed", "Date and time are cleared",
                !dd.isTicked(id) && text(dd.record(id), "at").isEmpty(), "Date/time: " + text(dd.record(id), "at"));

        dd.clearMessages();
        dd.pressUpdate(id);
        says("Update without Confirmed", "Press Update with Confirmed unticked", "select confirmation status");

        boolean beside = dd.mrnVisibleBesideUpdate(id);
        step("Update is reached by scrolling", "Scroll to the Update button", "Update is reachable (MRN scrolling out of view accepted)",
                beside ? "Reached; MRN still visible" : "Reached; MRN has scrolled out of view", "PASS");

        dd.clickConfirmed(id);
        String longRemark = "QA test long remark " + "ABCDEFGHIJ".repeat(50);
        dd.typeRemark(id, longRemark);
        int held = dd.remarkLength(id);
        dd.clearMessages();
        Response answer = dd.update(id, false);
        String said = dd.popup();
        boolean saved = said.toLowerCase().contains("saved");
        check("Long remark is handled", "Type " + longRemark.length() + " characters and press Update",
                "Saved, or the box limits the length with a clear message", saved,
                "The box holds " + held + " characters; message: " + (said.isEmpty() ? "none" : said));
        if (answer != null && answer.status() >= 400) {
            String body = answer.text();
            boolean leaks = body.contains("StackTrace") || body.contains("SqlClient");
            check("Failed save shows an error", "Read the message and what the browser received",
                    "An error, not a success message (internal details in the reply accepted)", !saved,
                    "Message: " + said + (leaks ? "; database error text and server file paths are sent" : "; no internal details"));
        }

        String remark = "QA test <b>bold</b> 'q' \"dq\" & %";
        String sent = saved ? dd.record(id).get("remark").toString() : remark;
        if (!saved) {
            dd.typeRemark(id, remark);
            int before = dd.updateCount();
            dd.update(id, true);
            says("Update saves the confirmation", "Double-click Update with a remark holding < ' \" & %", "saved successfully");
            check("Double-click saves once", "Count the saves sent", "1", dd.updateCount() - before == 1,
                    (dd.updateCount() - before) + " save(s)");
        }
        check("Saved row is locked", "Read Confirmed and Update", "Both are disabled", dd.lockedOnScreen(id),
                dd.lockedOnScreen(id) ? "Locked" : "Still editable");

        dd.reopen();
        Map<String, Object> after = dd.record(id);
        check("Saved values are kept", "Leave the screen and open it again", "Confirmed, with the remark, name and time",
                after != null && Boolean.TRUE.equals(after.get("confirmed")) && sent.equals(after.get("remark"))
                        && !text(after, "by").isEmpty() && !text(after, "at").isEmpty(),
                after == null ? "Row not listed" : "Confirmed " + after.get("confirmed") + " by " + after.get("by") + " at " + after.get("at"));
    }

    // ---- department checklist ----------------------------------------------------------------------------------

    private void checklist() {
        Map<String, Object> r = checklistRow();
        if (r == null) {
            // none left: advise discharge for a test inpatient, which adds one
            String made = dd.adviseDischarge(checklistDept);
            if (made != null) addSummary("Plan Discharge done by this run", made);
            r = checklistRow();
            check("Plan Discharge adds a dashboard row", "Occupancy List -> a test patient -> Plan Discharge, " + checklistDept,
                    "An unconfirmed row appears on the dashboard", r != null, made == null ? "No test inpatient found" : made);
        }
        if (r == null) {
            step("Department checklist", "Find an unconfirmed " + checklistDept + " row", "A row", "NOT RUN - none", "MANUAL");
            return;
        }
        String id = text(r, "id");
        dd.clearFilters();
        dd.filter("mrno", text(r, "mrn"));

        boolean open = dd.clickConfirmed(id);
        check("Checklist opens", "Tick Confirmed for " + text(r, "name") + ", " + checklistDept, "The checklist popup opens",
                open && dd.itemCount() > 0, open ? dd.itemCount() + " item(s)" : "No popup");
        if (!open || dd.itemCount() == 0) {
            if (dd.isTicked(id)) dd.clickConfirmed(id);
            return;
        }
        int n = dd.itemCount();
        List<Boolean> original = dd.ticks();

        dd.closeChecklist();
        check("Close leaves the row unconfirmed", "Press Close", "Confirmed is unticked", !dd.isTicked(id),
                dd.isTicked(id) ? "Still ticked" : "Unticked");

        dd.clickConfirmed(id);
        dd.selectAll(true);
        check("Select All", "Tick Select", "All " + n + " items are ticked", dd.ticked() == n, dd.ticked() + " ticked");
        dd.setItem(0, false);
        check("Select All follows the items", "Untick one item", "Select is unticked", !dd.selectAllTicked(),
                dd.selectAllTicked() ? "Still ticked" : "Unticked");

        dd.saveChecklist();
        if (dd.checklistOpen()) {
            step("Saved ticks are kept", "Save " + (n - 1) + " of " + n, "Saved and shown again",
                    "NOT RUN - the screen does not save a partly ticked list", "MANUAL");
        } else {
            dd.clickConfirmed(id);   // untick
            dd.clickConfirmed(id);   // tick again: the popup reads the saved ticks
            check("Saved ticks are kept", "Save " + (n - 1) + " of " + n + " and open the checklist again", (n - 1) + " ticked",
                    dd.checklistOpen() && dd.ticked() == n - 1, dd.checklistOpen() ? dd.ticked() + " ticked" : "No popup");
            if (!dd.checklistOpen()) return;
        }

        dd.selectAll(false);
        String said = dd.saveChecklist();
        boolean refused = dd.checklistOpen() || !dd.isTicked(id);
        check("Nothing ticked is not accepted", "Untick every item and press Save", "Refused; the row stays unconfirmed",
                refused, refused ? "Refused: " + said : "\"" + said + "\" and the row is ticked Confirmed");

        // put the checklist back as it was and leave the row unconfirmed
        if (original.contains(true)) {
            if (!dd.checklistOpen()) {
                if (dd.isTicked(id)) dd.clickConfirmed(id);
                dd.clickConfirmed(id);
            }
            for (int i = 0; i < original.size(); i++) dd.setItem(i, original.get(i));
            dd.saveChecklist();
        }
        if (dd.checklistOpen()) dd.closeChecklist();
        if (dd.isTicked(id)) dd.clickConfirmed(id);
        check("Checklist row is left unconfirmed", "Untick Confirmed; Update is not pressed", "Unconfirmed and not locked",
                !dd.isTicked(id) && !Boolean.TRUE.equals(dd.record(id).get("locked")), "Ticked " + dd.isTicked(id));
    }

    /** An unconfirmed row of the checklist department, a test patient's first. */
    private Map<String, Object> checklistRow() {
        return dd.records().stream()
                .filter(x -> !Boolean.TRUE.equals(x.get("locked")) && text(x, "dept").equalsIgnoreCase(checklistDept))
                .sorted((a, b) -> Boolean.compare(!text(a, "name").toLowerCase().contains("test"),
                        !text(b, "name").toLowerCase().contains("test")))
                .findFirst().orElse(null);
    }

    // ---- helpers -----------------------------------------------------------------------------------------------

    private static String text(Map<String, Object> r, String key) {
        return r == null || r.get(key) == null ? "" : r.get(key).toString();
    }

    private void says(String name, String what, String words) {
        String said = dd.popup();
        check(name, what, "A message with \"" + words + "\"", said.toLowerCase().contains(words.toLowerCase()),
                said.isEmpty() ? "No message" : said);
    }

    private void check(String name, String what, String expected, boolean ok, String actual) {
        step(name, what, expected, actual, ok ? "PASS" : "FAIL");
    }
}
