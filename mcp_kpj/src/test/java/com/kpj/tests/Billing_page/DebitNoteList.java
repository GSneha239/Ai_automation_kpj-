package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

// The page object is named DebitNoteList - referenced by its fully-qualified name.

/**
 * Billing &gt; <b>Debit Note List</b> — the WRITING flow (same layout as Inventory_Transfer_ReceiveIssueItemFlow).
 *
 * <ol>
 *   <li><b>Flow 1 (list):</b> open Billing &rarr; Debit Note List; From Date / To Date; <b>Search</b> &rarr; the debit notes are listed;
 *       <b>Print</b> on the first one &rarr; its report loads.</li>
 *   <li><b>Flow 2 (Add Debit Note):</b> click Add; From Date; MRN; <b>Find</b> &rarr; the patient's bills are listed; pick the bill; tick a
 *       service; Cash Counter; Remark; Debit Note Code Paymode; <b>Save</b> &rarr; "Validated" &rarr; "Debit Note Saved Successfully. Do you
 *       want to view the Debit Note?" &rarr; <b>View Debit Note</b> &rarr; the new note's report loads.</li>
 *   <li><b>Flow 3 (approval):</b> back on the list, today + MRN, Search &rarr; the new note is listed; <b>Verify</b> + Confirm &rarr;
 *       "Debit Note is Verified Successfully"; <b>Approve</b> + Confirm &rarr; "Debit Note is Approved Successfully"; the list shows who
 *       verified and approved it; <b>Print</b> the approved note.</li>
 *   <li><b>Flow 4 (decline):</b> save a second note the same way; <b>Verify</b> + Confirm; <b>Decline</b> + Confirm &rarr; "Debit Note is Declined".</li>
 *   <li><b>Flow 5 (reject):</b> save a third note; <b>Reject</b> + Confirm &rarr; "Debit Note is Rejected".</li>
 * </ol>
 *
 * <p>Options: {@code -Ddn.mrn=} (1100339089), {@code -Ddn.bill=} (OPB000000486), {@code -Ddn.billFrom=} / {@code -Ddn.listFrom=} (dd/MM/yyyy,
 * default one year ago), {@code -Ddn.counter=}, {@code -Ddn.paymode=} (first offered when empty), {@code -Dcounter=}.</p>
 *
 * <p>&#9888; A successful run SAVES 3 real debit notes (one service of the bill each): one approved, one declined, one rejected.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.DebitNoteList" -Ddevhis.postrun=off
 * </pre>
 */
public class DebitNoteList extends DevHisBase {

    public static final String COUNTER_FOR_MENU = "OPD-B-01";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String mrn = System.getProperty("dn.mrn", "1100339089");
    private final String billNo = System.getProperty("dn.bill", "OPB000000486");
    private final String serviceTerm = System.getProperty("dn.service", "cons");
    private final String counterName = System.getProperty("dn.counter", "");
    private final String paymodeName = System.getProperty("dn.paymode", "");
    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"));

    public DebitNoteList() { super("Billing_DebitNoteList"); }

    public static void main(String[] args) {
        DebitNoteList t = new DebitNoteList();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private void stepL(String name, String desc, String expected, String actual, String status) {
        byte[] png;
        try { png = page.screenshot(new com.microsoft.playwright.Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception e) { png = null; }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    private static String rowText(Map<String, String> r) {
        return r == null ? "(none)" : r.get("tranno") + " MRN " + r.get("mrno") + " amount " + r.get("amount") + "; verify " + r.get("verifyStatus")
                + " by '" + r.get("verifiedBy") + "'; approve " + r.get("approvalStatus") + " by '" + r.get("approvedBy") + "'";
    }

    @Override
    protected void body() {
        LocalDate todayD = LocalDate.now();
        String today = todayD.format(DMY);
        String listFrom = System.getProperty("dn.listFrom", todayD.minusYears(1).format(DMY));
        String billFrom = System.getProperty("dn.billFrom", todayD.minusYears(1).format(DMY));

        meta("Billing - Debit Note List", "Billing > Debit Note List (#/DebitNoteList, #/add-OPIPDebitNote)",
                "&#9888; SAVES 3 real debit notes for MRN " + mrn + " (bill " + billNo + "): approved, declined, rejected. Flow 1: dates, Search, Print. "
                        + "Flow 2: Add, MRN, Find, bill, service, counter, remark, paymode, Save, View Debit Note. Flow 3: Verify, Approve, Print. Flow 4: 2nd note Verify, Decline. Flow 5: 3rd note Reject.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Billing_page.DebitNoteList dn = new com.kpj.pages.Billing_page.DebitNoteList(page);
        dn.installMonitors();

        // ======================================================= Flow 1: list — dates, Search, Print
        boolean opened = dn.open();
        stepL("Open Debit Note List", "Click Billing -> Debit Note List", "The Debit Note List is shown",
                opened ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ")", opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — Debit Note List not reached"); return; }

        dn.setListDates(listFrom, today);
        int st = dn.search();
        List<Map<String, String>> rows = dn.gridRows();
        stepL("Enter From Date / To Date and Search", "From Date " + listFrom + ", To Date " + today + "; Search", "The debit notes of the period are listed",
                rows.isEmpty() ? "No debit note listed (HTTP " + st + ", messages " + dn.alerts() + ")" : rows.size() + " debit note(s) listed (HTTP " + st + ")",
                rows.isEmpty() ? "FAIL" : "PASS");
        if (!rows.isEmpty()) {
            String no = rows.get(0).get("tranno");
            String url = dn.printRow(no);
            String probe = url.isEmpty() ? "" : dn.probeReport(url.replaceFirst("^https?://[^/]+", ""));
            boolean printed = probe.startsWith("200");
            stepL("Click Print on a debit note", "Print on " + no, "The debit note report loads",
                    url.isEmpty() ? "FAILED — Print opened no report" : url + " -> " + probe, printed ? "PASS" : "FAIL");
        }

        // ======================================================= Flow 2: Add Debit Note — MRN, Find, bill, service, Save, View
        boolean add = dn.openAddForm();
        stepL("Click Add", "Click Add Debit Note", "The Add Debit Note form opens", add ? "Opened " + page.url() : "FAILED — still at " + page.url(), add ? "PASS" : "FAIL");
        if (!add) { addSummary("Result", "FAILED — Add Debit Note did not open"); return; }

        dn.setAddFromDate(billFrom);
        dn.setAddMrn(mrn);
        dn.addFind();
        List<String> bills = dn.billRows();
        stepL("Enter From Date and MRN; click Find", "From Date " + billFrom + "; MRN " + mrn + "; Find", "The patient's bills are listed",
                bills.isEmpty() ? "FAILED — no bill for " + mrn + " (messages " + dn.alerts() + "); use -Ddn.mrn= / -Ddn.billFrom=" : bills.size() + " bill(s): " + bills,
                bills.isEmpty() ? "FAIL" : "PASS");
        if (bills.isEmpty()) { addSummary("Result", "FAILED — no bill for MRN " + mrn); return; }

        if (bills.stream().anyMatch(b -> b.contains(billNo)) && !bills.get(0).contains(billNo)) dn.selectBill(billNo);
        int services = dn.serviceCount();
        int picked = dn.selectOpenService(serviceTerm);   // services already on the bill are locked: a new one is added and selected
        boolean ticked = picked >= 0;
        String amt = dn.debitAmount();
        stepL("Pick the bill and select a service", "Bill " + (bills.stream().anyMatch(b -> b.contains(billNo)) ? billNo : "first listed") + "; add a service (the ones already on the bill are locked) and select it",
                "The service is selected; Debit Amount is filled", ticked ? "Selected " + (dn.addedService.isEmpty() ? dn.services().get(picked) : dn.addedService) + "; Debit Amount " + amt : "FAILED — " + services + " service(s) listed, all already billed, and no new service could be added",
                ticked ? "PASS" : "FAIL");
        if (!ticked) { addSummary("Result", "FAILED — no service could be selected"); return; }

        String cc = dn.pick(com.kpj.pages.Billing_page.DebitNoteList.A_COUNTER, counterName);
        String remark = dn.typeRemark("Nota debit ujian automasi " + stamp);
        String pm = dn.pick(com.kpj.pages.Billing_page.DebitNoteList.A_PAYMODE, paymodeName);
        boolean filled = !pm.isEmpty();
        stepL("Select Cash Counter, Remark and Debit Note Code Paymode", "Cash Counter \"" + cc + "\"; Remark \"" + remark + "\"; Paymode \"" + pm + "\"",
                "The fields are filled", filled ? "Filled" : "FAILED — no Debit Note Code Paymode offered", filled ? "PASS" : "FAIL");
        if (!filled) { addSummary("Result", "FAILED — no Debit Note Code Paymode"); return; }

        com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.save();
        boolean saved = o.sent() && o.status == 200 && "1".equals(o.resultStatus());
        String dialog = saved ? dn.waitDialog(5000) : "";
        String id = o.responseId();
        stepL("Click Save and answer Validated", "Click Save; confirm \"Validated\"", "'Debit Note Saved Successfully. Do you want to view the Debit Note?'",
                (saved ? "Saved - id " + id + "; dialog '" + dialog + "'" : "FAILED") + " - " + o, saved && dialog.toLowerCase().contains("saved successfully") ? "PASS" : "FAIL");
        if (!saved) { addSummary("Result", "FAILED — Save: " + o); return; }

        dn.clearCaptured();
        dn.clickDialogButton("view debit note");
        List<String> urls = dn.openedUrls();
        String vUrl = urls.isEmpty() ? "" : com.kpj.pages.Billing_page.DebitNoteList.absolute(urls.get(0));
        String vProbe = vUrl.isEmpty() ? "" : dn.probeReport(vUrl.replaceFirst("^https?://[^/]+", ""));
        boolean viewed = vUrl.contains("fintransheaderid=" + id) && vProbe.startsWith("200");
        stepL("Click View Debit Note", "In the success dialog click View Debit Note", "The new debit note's report loads",
                vUrl.isEmpty() ? "FAILED — no report opened" : vUrl + " -> " + vProbe, viewed ? "PASS" : "FAIL");

        // ======================================================= Flow 3: list — find the new note, Verify, Approve, Print
        if (dn.isOnRoute(com.kpj.pages.Billing_page.DebitNoteList.ADD_ROUTE)) dn.backToList();
        if (!dn.onList()) dn.reopen();
        dn.setListDates(today, today);
        dn.setNgInput(com.kpj.pages.Billing_page.DebitNoteList.L_MRN, mrn);
        dn.search();
        Map<String, String> row = dn.rowById(id);
        String no = row == null ? "" : row.get("tranno");
        stepL("Search today for the MRN", "From/To " + today + "; MRN " + mrn + "; Search", "The new debit note is listed, not yet verified",
                row == null ? "FAILED — debit note id " + id + " is not listed" : rowText(row), row != null ? "PASS" : "FAIL");
        if (row == null) { addSummary("Debit note saved", "id " + id + " (" + amt + ") - not listed"); addSummary("Result", "FAILED — the new note is not listed"); return; }

        if (dn.noRightToVerify()) {
            stepL("Verify, Approve, Decline and Reject", "On " + no + ": Verify and Approve", "The debit note is verified and approved",
                    "The Verify, Reject, Approve and Decline choices are switched off for this login, so these parts could not be checked. The login needs the right to verify and approve debit notes.", "MANUAL");
            addSummary("Debit note saved", no + " (" + amt + ")");
            addSummary("Result", "SAVED - " + no + "; verifying and approving needs a login with that right");
            return;
        }
        com.kpj.pages.Billing_page.DebitNoteList.Outcome v = dn.verifyOrReject(no, true);
        Map<String, String> rv = dn.rowById(id);
        boolean verified = v.sent() && "1".equals(v.resultStatus()) && v.alerts.toString().toLowerCase().contains("verified successfully")
                && rv != null && "true".equals(rv.get("verifyStatus")) && !rv.get("verifiedBy").isEmpty();
        stepL("Click Verify and tick Confirm", "On " + no + ": Verify; Confirm", "'Debit Note is Verified Successfully'; Verified By filled",
                v + "; row " + rowText(rv), verified ? "PASS" : "FAIL");
        if (!verified) { addSummary("Result", "FAILED — Verify: " + v); return; }

        com.kpj.pages.Billing_page.DebitNoteList.Outcome a = dn.approveOrDecline(no, true);
        Map<String, String> ra = dn.rowById(id);
        boolean approved = a.sent() && "1".equals(a.resultStatus()) && a.alerts.toString().toLowerCase().contains("approved successfully")
                && ra != null && "true".equals(ra.get("approvalStatus")) && !ra.get("approvedBy").isEmpty();
        stepL("Click Approve and tick Confirm", "On " + no + ": Approve; Confirm", "'Debit Note is Approved Successfully'; Approved By filled",
                a + "; row " + rowText(ra), approved ? "PASS" : "FAIL");

        String pUrl = dn.printRow(no);
        String pProbe = pUrl.isEmpty() ? "" : dn.probeReport(pUrl.replaceFirst("^https?://[^/]+", ""));
        stepL("Click Print on the approved note", "Print on " + no, "The approved debit note's report loads",
                pUrl.isEmpty() ? "FAILED — Print opened no report" : pUrl + " -> " + pProbe, pProbe.startsWith("200") ? "PASS" : "FAIL");

        // ======================================================= Flow 4: second note — Save, Verify, Decline
        String[] b = createNote(dn, "B", billFrom, today);
        boolean declined = false;
        if (b[0].isEmpty()) {
            stepL("Flow 4 - Save a second debit note", "Add; MRN " + mrn + "; Find; bill; tick a service; counter; remark; paymode; Save; Validated; Close",
                    "The note is saved and listed", "FAILED — " + b[2], "FAIL");
        } else {
            stepL("Flow 4 - Save a second debit note", "Add; MRN " + mrn + "; Find; bill; tick a service; counter; remark; paymode; Save; Validated; Close",
                    "The note is saved and listed", "Saved " + b[1] + " (id " + b[0] + ") - " + b[2], "PASS");
            com.kpj.pages.Billing_page.DebitNoteList.Outcome v2 = dn.verifyOrReject(b[1], true);
            boolean v2ok = v2.sent() && "1".equals(v2.resultStatus()) && v2.alerts.toString().toLowerCase().contains("verified successfully");
            stepL("Flow 4 - Verify the second note", "On " + b[1] + ": Verify; Confirm", "'Debit Note is Verified Successfully'",
                    v2 + "; row " + rowText(dn.rowById(b[0])), v2ok ? "PASS" : "FAIL");
            if (v2ok) {
                com.kpj.pages.Billing_page.DebitNoteList.Outcome d = dn.approveOrDecline(b[1], false);
                Map<String, String> rd = dn.rowById(b[0]);
                declined = d.sent() && "1".equals(d.resultStatus()) && d.alerts.toString().toLowerCase().contains("declined")
                        && rd != null && "false".equals(rd.get("approvalStatus")) && !rd.get("approvedBy").isEmpty();
                stepL("Flow 4 - Click Decline and tick Confirm", "On " + b[1] + ": Decline; Confirm", "'Debit Note is Declined'; Approved By filled; status declined",
                        d + "; row " + rowText(rd), declined ? "PASS" : "FAIL");
            }
        }

        // ======================================================= Flow 5: third note — Save, Reject
        String[] c = createNote(dn, "C", billFrom, today);
        boolean rejected = false;
        if (c[0].isEmpty()) {
            stepL("Flow 5 - Save a third debit note", "Add; MRN " + mrn + "; Find; bill; tick a service; counter; remark; paymode; Save; Validated; Close",
                    "The note is saved and listed", "FAILED — " + c[2], "FAIL");
        } else {
            stepL("Flow 5 - Save a third debit note", "Add; MRN " + mrn + "; Find; bill; tick a service; counter; remark; paymode; Save; Validated; Close",
                    "The note is saved and listed", "Saved " + c[1] + " (id " + c[0] + ") - " + c[2], "PASS");
            com.kpj.pages.Billing_page.DebitNoteList.Outcome r = dn.verifyOrReject(c[1], false);
            Map<String, String> rr = dn.rowById(c[0]);
            rejected = r.sent() && "1".equals(r.resultStatus()) && r.alerts.toString().toLowerCase().contains("rejected")
                    && rr != null && "false".equals(rr.get("verifyStatus")) && !rr.get("verifiedBy").isEmpty();
            stepL("Flow 5 - Click Reject and tick Confirm", "On " + c[1] + ": Reject; Confirm", "'Debit Note is Rejected'; Verify By filled; status rejected",
                    r + "; row " + rowText(rr), rejected ? "PASS" : "FAIL");
        }

        addSummary("Debit notes saved", no + " (id " + id + ", " + amt + ") approved; " + (b[1].isEmpty() ? "B not saved" : b[1] + " declined")
                + "; " + (c[1].isEmpty() ? "C not saved" : c[1] + " rejected") + " - MRN " + mrn);
        addSummary("Approval", (verified ? "verified" : "not verified") + " / " + (approved ? "approved" : "not approved")
                + "; decline " + (declined ? "done" : "not confirmed") + "; reject " + (rejected ? "done" : "not confirmed"));
        addSummary("Result", saved && verified && approved && declined && rejected
                ? "3 debit notes saved: " + no + " approved, " + b[1] + " declined, " + c[1] + " rejected" : "Not confirmed (approve " + a + ")");
    }

    /**
     * Add Debit Note for the MRN / bill, tick the first service, counter, remark, paymode, Save (Validated), Close the success
     * dialog, then find it on the list (today + MRN). Returns {id, tranno, log}; id is "" when it was not saved or not listed.
     */
    private String[] createNote(com.kpj.pages.Billing_page.DebitNoteList dn, String label, String billFrom, String today) {
        if (dn.isOnRoute(com.kpj.pages.Billing_page.DebitNoteList.ADD_ROUTE)) dn.backToList();
        if (!dn.onList() && !dn.reopen()) return new String[]{"", "", "Debit Note List not reached"};
        if (!dn.openAddForm()) return new String[]{"", "", "Add Debit Note did not open"};
        dn.setAddFromDate(billFrom);
        dn.setAddMrn(mrn);
        dn.addFind();
        List<String> bills = dn.billRows();
        if (bills.isEmpty()) return new String[]{"", "", "no bill for " + mrn + " (messages " + dn.alerts() + ")"};
        if (bills.stream().anyMatch(x -> x.contains(billNo)) && !bills.get(0).contains(billNo)) dn.selectBill(billNo);
        if (dn.selectOpenService(serviceTerm) < 0) return new String[]{"", "", "no service could be selected"};
        String amt = dn.debitAmount();
        dn.pick(com.kpj.pages.Billing_page.DebitNoteList.A_COUNTER, counterName);
        dn.typeRemark("Nota debit ujian automasi " + label + " " + stamp);
        if (dn.pick(com.kpj.pages.Billing_page.DebitNoteList.A_PAYMODE, paymodeName).isEmpty()) return new String[]{"", "", "no Debit Note Code Paymode offered"};
        com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.save();
        if (!(o.sent() && o.status == 200 && "1".equals(o.resultStatus()))) return new String[]{"", "", "Save: " + o};
        String id = o.responseId();
        dn.waitDialog(5000);
        dn.clickDialogButton("^close$");
        if (dn.isOnRoute(com.kpj.pages.Billing_page.DebitNoteList.ADD_ROUTE)) dn.backToList();
        if (!dn.onList()) dn.reopen();
        dn.setListDates(today, today);
        dn.setNgInput(com.kpj.pages.Billing_page.DebitNoteList.L_MRN, mrn);
        dn.search();
        Map<String, String> row = dn.rowById(id);
        if (row == null) return new String[]{"", "", "saved as id " + id + " (" + amt + ") but not listed"};
        return new String[]{id, row.get("tranno"), "amount " + amt + "; " + rowText(row)};
    }
}
