package com.kpj.tests.AncillaryServices_page.Linen_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.List;

/**
 * Ancillary Services &gt; Linen &gt; <b>Linen Issue Return</b>.
 *
 * <p>Every step ends PASS or FAIL; none is skipped or blocked. <b>T8 really saves a return of quantity 1.</b></p>
 *
 * <p>Data needed for T6-T9: an Issue For Washing that still has pending quantity. Optional
 * {@code -Dlinen.issueNo=LIW...} limits the run to one issue. Login comes from DEVHIS_URL / DEVHIS_USER /
 * DEVHIS_PASS.</p>
 *
 * <pre>mvn test -Dtest=com.kpj.tests.AncillaryServices_page.Linen_page.LinenIssueReturn</pre>
 */
public class LinenIssueReturn extends DevHisBase {

    private com.kpj.pages.AncillaryServices_page.Linen_page.LinenIssueReturn screen;
    private String issueNo, store, itemCode;
    private int line = -1;
    private double pendingBefore;

    public LinenIssueReturn() { super("AncillaryServices_Linen_LinenIssueReturn"); }

    public static void main(String[] args) {
        LinenIssueReturn t = new LinenIssueReturn();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Ancillary Services - Linen - Linen Issue Return",
                "Ancillary Services > Linen > Linen Issue Return",
                "Screen layout, mandatory check, search, item lines, return of quantity 1 and verification.");
        addSummary("Environment", BASE);

        // DevHisBase has built-in fallbacks, so look at what was actually supplied (env var or -D).
        String missing = "";
        for (String key : List.of("devhis.url", "devhis.user", "devhis.pass")) {
            String env = key.replace('.', '_').toUpperCase();
            if (blank(System.getProperty(key)) && blank(System.getenv(env))) missing += env + " ";
        }
        if (!missing.isEmpty()) {
            check("Configuration", "Read DEVHIS_URL / DEVHIS_USER / DEVHIS_PASS", "All three are set",
                    "Not set: " + missing.trim(), false);
            return;
        }
        if (System.getProperty("devhis.cred.fallbacks") == null) System.setProperty("devhis.cred.fallbacks", ",");
        new LoginPage(page).login(BASE, USER, PASS);
        check("Login", "Log in", "Patient Dashboard", "Logged in", true);

        screen = new com.kpj.pages.AncillaryServices_page.Linen_page.LinenIssueReturn(page);
        try {
            if (!t1Open()) return;
            t2Layout();
            t3Mandatory();
            t4Search();
            t5SearchByIssueNo();
            t6ItemLines();
            t7Totals();
            t8Save();
            t9Verify();
            t10Back();
        } finally {
            screen.dispose();
        }
    }

    private boolean t1Open() {
        boolean ok = screen.navigateViaMenu();
        check("T1 Open screen", "Ancillary Services > Linen > Linen Issue Return", "Screen opens",
                ok ? "Opened" : "Not opened: " + page.url(), ok);
        return ok;
    }

    private void t2Layout() {
        List<String> missing = screen.missingControls();
        String from = screen.selectedStore("From Store");
        String date = screen.dateBox().inputValue();
        boolean ok = missing.isEmpty() && !from.contains("Select") && date.matches("\\d{2}/\\d{2}/\\d{4}");
        check("T2 Layout and defaults", "Check fields, buttons, grid columns, From Store and Date",
                "All controls present; From Store and Date are pre-filled",
                "Missing: " + missing + " | From Store: " + from + " | Date: " + date, ok);
    }

    private void t3Mandatory() {
        String msg = screen.saveExpectingValidation();
        boolean leak = screen.saveCallAttempted;
        check("T3 Save with nothing selected", "Click Save on the empty form (write calls intercepted)",
                "A warning is shown and no save call is made",
                "Message: " + (msg.isEmpty() ? "none" : msg) + " | Save call attempted: " + leak,
                !msg.isEmpty() && !leak);
    }

    private void t4Search() {
        int status = screen.search();
        List<List<String>> rows = screen.issues();
        check("T4 Search issues", "Click Search", "List call returns 200 and issues are listed",
                "HTTP " + status + " | " + rows.size() + " row(s): " + rows, status == 200 && !rows.isEmpty());
    }

    private void t5SearchByIssueNo() {
        List<List<String>> rows = screen.issues();
        String term = System.getProperty("linen.issueNo", rows.isEmpty() ? "" : rows.get(0).get(0));
        if (term.isEmpty()) {
            check("T5 Search by Issue No.", "Search one issue", "Only that issue", "No issue exists to search for", false);
            return;
        }
        screen.setIssueNo(term);
        int status = screen.search();
        List<List<String>> found = screen.issues();
        check("T5 Search by Issue No.", "Enter '" + term + "' and click Search", "Only that issue is listed",
                "HTTP " + status + " | " + found,
                status == 200 && !found.isEmpty() && found.stream().allMatch(r -> r.get(0).equals(term)));
        screen.setIssueNo("");
    }

    /** For each issue: set To Store to the issue's store, search it, tick it, look for a pending line. */
    private void t6ItemLines() {
        screen.search();
        List<List<String>> rows = screen.issues();
        String wanted = System.getProperty("linen.issueNo", "");
        StringBuilder tried = new StringBuilder();
        for (List<String> row : rows) {
            if (row.size() < 3 || (!wanted.isEmpty() && !wanted.equals(row.get(0)))) continue;
            screen.selectStore("To Store", row.get(2));
            screen.setIssueNo(row.get(0));
            screen.search();
            if (screen.issues().isEmpty()) { tried.append(row.get(0)).append(": not found; "); continue; }
            screen.selectIssue(0);
            line = screen.firstPendingRow();
            tried.append(row.get(0)).append(": ").append(screen.itemRows().count()).append(" line(s); ");
            if (line >= 0) {
                issueNo = row.get(0);
                store = row.get(2);
                itemCode = screen.itemCode(line);
                pendingBefore = screen.number(line, "Pending Quantity");
                break;
            }
        }
        check("T6 Item lines of an issue", "Set To Store, search and tick each issue",
                "An issue shows an item line with Pending Quantity of 1 or more",
                line >= 0 ? issueNo + " / " + itemCode + " pending " + pendingBefore
                        : "No returnable line. Tried: " + tried + "create an Issue For Washing with pending quantity",
                line >= 0);
    }

    private void t7Totals() {
        if (line < 0) { noData("T7 Totals", "Total Items matches the item lines"); return; }
        int count = screen.itemRows().count();
        check("T7 Totals", "Read Total Items and Total Amount", "Total Items = " + count + "; Total Amount filled",
                "Total Items: " + screen.totalItems() + " | Total Amount: " + screen.totalAmount(),
                screen.totalItems().equals(String.valueOf(count)) && !screen.totalAmount().isEmpty());
    }

    private void t8Save() {
        if (line < 0) { noData("T8 Save the return", "Return is saved"); return; }
        if (!screen.setReturnQuantity(line, 1)) {
            check("T8 Save the return", "Enter return quantity 1", "Quantity is editable", "No editable Quantity box", false);
            line = -1;
            return;
        }
        screen.remarks().fill("AUTOTEST return " + issueNo);
        String msg = screen.save(this::confirmSaveDialog);
        check("T8 Save the return", "Quantity 1, remarks, Save, confirm", "Save call returns 200 with a success message",
                "Message: " + msg + " | " + screen.lastSaveApi,
                screen.lastSaveStatus == 200 && msg.toLowerCase().contains("success"));
    }

    private void t9Verify() {
        if (line < 0) { noData("T9 Pending quantity reduced", "Pending Quantity is 1 less"); return; }
        screen.navigateViaMenu();
        screen.selectStore("To Store", store);
        screen.setIssueNo(issueNo);
        screen.search();
        double after = 0; // a fully returned issue or line drops off the list
        if (!screen.issues().isEmpty()) {
            screen.selectIssue(0);
            for (int i = 0; i < screen.itemRows().count(); i++)
                if (screen.itemCode(i).equals(itemCode)) after = screen.number(i, "Pending Quantity");
        }
        check("T9 Pending quantity reduced", "Re-open " + issueNo,
                "Pending Quantity = " + (pendingBefore - 1), "Pending Quantity = " + after,
                Math.abs(after - (pendingBefore - 1)) < 0.001);
    }

    private void t10Back() {
        screen.backButton().click();
        page.waitForTimeout(3000);
        boolean left = !screen.saveButton().isVisible() || !page.url().contains("IssueForWashingReturn");
        check("T10 Back", "Click Back", "The screen is closed", page.url(), left);
    }

    private void noData(String name, String expected) {
        check(name, "Depends on the item line from T6", expected, "Failed: T6 found no returnable item line", false);
    }

    private void check(String name, String action, String expected, String actual, boolean ok) {
        step(page, name, action, expected, actual, ok ? "PASS" : "FAIL");
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
