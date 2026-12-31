package com.kpj.tests.Inventory_page.Others_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.List;

// The page object has the same simple name — referenced by its fully-qualified name.

/**
 * Inventory &gt; Others &gt; <b>Compounding/Repacking Approval</b> — full flow.
 *
 * <ol>
 *   <li>Record 1 (Repacking): Send for Approval, search, Modify, Approve (stock deducted), Prepare, Complete.</li>
 *   <li>Record 2 (Compounding): Send for Approval, search, Reject (empty reason refused, then with a reason).</li>
 * </ol>
 *
 * <p>SAVES REAL RECORDS on every run and uses stock. Store: {@code -Dapproval.store=} (default Outpatient Pharmacy);
 * the first template of each type that has stock is used.</p>
 */
public class CompoundingRepackingApproval extends DevHisBase {

    static final String STORE = System.getProperty("approval.store", "Outpatient Pharmacy");

    private com.kpj.pages.Inventory_page.Others_page.CompoundingRepackingApproval ap;

    public CompoundingRepackingApproval() { super("Inventory_Others_CompoundingRepackingApproval"); }

    public static void main(String[] args) {
        CompoundingRepackingApproval t = new CompoundingRepackingApproval();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() {
        try { run(); } finally { stop(); }
        org.junit.jupiter.api.Assertions.assertTrue(failed.isEmpty(), "Failed steps: " + failed);
    }

    private final List<String> failed = new ArrayList<>();

    private boolean check(String name, String desc, String expected, boolean pass, String actual) {
        step(name, desc, expected, actual, pass ? "PASS" : "FAIL");
        if (!pass) failed.add(name);
        return pass;
    }

    private static final String APPROVAL = com.kpj.pages.Inventory_page.Others_page.CompoundingRepackingApproval.APPROVAL;
    private static final String LIST = com.kpj.pages.Inventory_page.Others_page.CompoundingRepackingApproval.LIST;

    /** New -&gt; store, type, template with stock, batch, remarks -&gt; Send for Approval. Returns the transaction number, "" on failure. */
    private String create(String tag, String type, String typeName, String remarks) {
        if (!check(tag + "Open Compounding/Repacking", "Inventory > Others > Compounding/Repacking, then New", "The new form opens", ap.open(LIST) && ap.openNewForm(), page.url())) return "";

        String store = ap.chooseStore(STORE);
        if (!check(tag + "Select store", "Store: " + STORE, "The store is selected", !store.isEmpty(), store.isEmpty() ? "Store not in the list" : store)) return "";

        ap.chooseType(type);
        String template = ap.chooseTemplateWithStock();
        if (!check(tag + "Select " + typeName + " template", "Select " + typeName + " and a template that has stock", "The finished product and ingredients fill in",
                !template.isEmpty(), template.isEmpty() ? "No " + typeName + " template with stock in " + STORE : template)) return "";

        String batch = "Q" + type + (System.currentTimeMillis() % 100000000L);
        ap.enterBatchAndRemarks(batch, remarks);
        ap.pickExpiryIfEmpty();
        String said = ap.send();
        String txn = ap.sentNumber();
        if (!check(tag + "Send for Approval", "New Batch No " + batch + ", then Send for Approval", "A success message and a transaction number", !txn.isEmpty(),
                (txn.isEmpty() ? "No transaction number. " : txn + ". ") + said)) return "";
        addSummary(tag + "record", txn + " (" + typeName + ", " + template + ", batch " + batch + ")");
        return txn;
    }

    /** Open the Approval screen, select the store and find the record. */
    private List<String> find(String group, String txn) {
        if (!ap.open(APPROVAL)) return new ArrayList<>();
        ap.chooseApprovalStore(STORE);
        return ap.search(group, txn);
    }

    private static String status(List<String> cells) { return cells.size() > 5 ? cells.get(5) : "not listed"; }

    private void approveFlow(String stamp) {
        String tag = "Record 1: ";
        String txn = create(tag, "R", "Repacking", "QA automation " + stamp);
        if (txn.isEmpty()) return;

        List<String> row = find("pending", txn);
        if (!check(tag + "Search on Approval screen", "Store " + STORE + ", Pending, Transaction Number " + txn, "The record is listed as Pending Approval",
                status(row).contains("Pending"), "Status: " + status(row))) return;

        boolean canCancel = ap.cancelBoxEnabled(txn);
        check(tag + "Cancel can be used", "Look at the Cancel box of " + txn, "A Pending Approval record can be cancelled", canCancel,
                canCancel ? "The Cancel box can be clicked" : "FAILS because the Cancel box is disabled");

        String changed = "QA modified " + stamp;
        if (check(tag + "Modify opens", "Click Modify on " + txn, "The record opens for editing", ap.openModify(txn), page.url())) {
            ap.changeRemarks(changed);
            String said = ap.send();
            find("pending", txn);
            ap.selectRow(txn);
            check(tag + "Modify is saved", "Change Remarks, Save, search again and select " + txn, "The new remarks are shown",
                    changed.equals(ap.remarksShown()), "Remarks: " + ap.remarksShown() + ". " + said);
        } else {
            find("pending", txn);
            ap.selectRow(txn);
        }

        List<Double> before = ap.ingredientStock();
        String said = ap.approve();
        row = find("all", txn);
        if (!check(tag + "Approve", "Select " + txn + " and click Approve", "Status becomes Approved", status(row).contains("Approved"), "Status: " + status(row) + ". " + said)) return;

        ap.selectRow(txn);
        List<Double> after = ap.ingredientStock();
        boolean less = !before.isEmpty() && before.size() == after.size();
        for (int i = 0; less && i < before.size(); i++) less = after.get(i) < before.get(i);
        check(tag + "Approve deducts stock", "Compare Available Quantity of the ingredients before and after Approve", "Stock goes down", less, "Before " + before + ", after " + after);

        ap.open(LIST);
        List<String> listed = ap.findInList(STORE, "Approved", txn);
        if (!check(tag + "Open Prepare", "Compounding/Repacking: status Approved, then Prepare on " + txn, "The Prepare screen opens",
                !listed.isEmpty() && ap.openPrepare(txn), listed.isEmpty() ? "The record is not in the list" : page.url())) return;

        String produced = ap.actualProduced();
        said = ap.complete();
        row = find("all", txn);
        check(tag + "Complete", "Keep Actual Produced " + produced + " and click Complete", "Status becomes Prepared", status(row).contains("Prepared"), "Status: " + status(row) + ". " + said);
    }

    private void rejectFlow(String stamp) {
        String tag = "Record 2: ";
        String txn = create(tag, "C", "Compounding", "QA automation reject " + stamp);
        if (txn.isEmpty()) return;

        List<String> row = find("pending", txn);
        if (!check(tag + "Search on Approval screen", "Store " + STORE + ", Pending, Transaction Number " + txn, "The record is listed as Pending Approval",
                status(row).contains("Pending"), "Status: " + status(row))) return;

        ap.selectRow(txn);
        ap.openReject();
        String warn = ap.rejectWithoutReason();
        check(tag + "Reject needs a reason", "Click Reject, leave the reason empty and click Reject", "A warning is shown", !warn.isEmpty(), warn.isEmpty() ? "No warning" : warn);

        String reason = "QA reject reason " + stamp;
        String said = ap.reject(reason);
        row = find("rejected", txn);
        boolean rejected = status(row).contains("Rejected") && row.contains(reason);
        check(tag + "Reject", "Enter the reason and click Reject", "Status Rejected with the reason", rejected, "Status: " + status(row) + ", reason shown: " + row.contains(reason) + ". " + said);
        if (!rejected) return;

        ap.selectRow(txn);
        boolean locked = !ap.approveEnabled() && !ap.rejectEnabled() && !ap.modifyEnabled(txn);
        check(tag + "A rejected record is final", "Select " + txn, "Approve, Reject and Modify are disabled", locked, locked ? "All three are disabled" : "At least one is still enabled");
    }

    @Override
    protected void body() {
        meta("Inventory - Others - Compounding/Repacking Approval", "Inventory > Others > Compounding/Repacking Approval",
                "Full flow with real saves: send, search, modify, approve, prepare and complete one record; send and reject another. Store " + STORE + ".");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated", "Logged in", "PASS");

        ap = new com.kpj.pages.Inventory_page.Others_page.CompoundingRepackingApproval(page);
        if (!check("Open the Approval screen from the menu", "Inventory > Others > Compounding/Repacking Approval", "The screen opens", ap.open(APPROVAL), page.url())) return;

        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("ddMMHHmmss"));
        approveFlow(stamp);
        rejectFlow(stamp);
        addSummary("Result", failed.isEmpty() ? "All steps passed" : "Failed: " + String.join("; ", failed));
    }
}
