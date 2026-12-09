package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.CSV_HEADER;
import static com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.csvRow;

// The page object is named PaymentExportImport - referenced by its fully-qualified name.

/**
 * Billing &gt; <b>Payment Export Import Settlement</b> — the WRITING flow (same layout as
 * Inventory_Transfer_ReceiveIssueItemFlow).
 *
 * <ol>
 *   <li>Open the screen; select <b>Payor</b> and <b>Pay Mode</b>; <b>Display</b> &rarr; the payor's open bills are listed (if the payor has no
 *       bill with RM 1.00 left, the next payor in the list is tried).</li>
 *   <li><b>Export to Excel</b> &rarr; the bills file downloads.</li>
 *   <li>Fill in the file for one bill (Date today, Bank Transaction No, Receipt RM 1.00, Amount to be settled RM 1.00) and
 *       <b>Import From Excel</b> &rarr; "Successfully imported"; the grid shows that bill with RM 1.00 to settle.</li>
 *   <li><b>Save</b> &rarr; "Payment Export Import done successfully"; the form clears.</li>
 *   <li><b>Display</b> again &rarr; the bill's balance is RM 1.00 lower.</li>
 * </ol>
 *
 * <p>Options: {@code -Dpei.payor=} (tried first, default AIA BHD. (INDIVIDUAL)), {@code -Dpei.paymode=} (AMEX - HSBC), {@code -Dpei.amount=} (1.00),
 * {@code -Dcounter=}.</p>
 *
 * <p>&#9888; A successful run SETTLES a real RM 1.00 against one of the payor's bills (a real, irreversible payment entry).</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.PaymentExportImportSettlement" -Ddevhis.postrun=off
 * </pre>
 */
public class PaymentExportImportSettlement extends DevHisBase {

    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    private final String payorFirst = System.getProperty("pei.payor", "AIA BHD. (INDIVIDUAL)");
    private final String paymode = System.getProperty("pei.paymode", "AMEX - HSBC");
    private final String amt = System.getProperty("pei.amount", "1.00");
    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"));
    private final String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

    public PaymentExportImportSettlement() { super("Billing_PaymentExportImportSettlement"); }

    public static void main(String[] args) {
        PaymentExportImportSettlement t = new PaymentExportImportSettlement();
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

    private static double amount(String s) {
        if (s == null || s.trim().isEmpty()) return Double.NaN;
        try { return Double.parseDouble(s.replace(",", "").trim()); } catch (NumberFormatException e) { return Double.NaN; }
    }

    private static String money(String s) {
        double v = amount(s);
        return Double.isNaN(v) ? "" : String.format("%.2f", v);
    }

    @Override
    protected void body() {
        double settle = amount(amt);
        meta("Billing - Payment Export Import Settlement", "Billing > Payment Export Import Settlement (#/PaymentExportImport)",
                "&#9888; SETTLES a real RM " + money(amt) + " on one payor bill. Payor + Pay Mode, Display, Export to Excel, fill the file for one bill, "
                        + "Import From Excel, Save, Display again - the balance drops by RM " + money(amt) + ".");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport pe = new com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport(page);
        pe.installMonitors();

        boolean opened = pe.open();
        stepL("Open Payment Export Import Settlement", "Click Billing -> Payment Export Import Settlement",
                "The screen is shown with Display, Export to Excel, Import From Excel and Save",
                opened ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ")", opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — screen not reached"); return; }

        // ---- Payor + Pay Mode + Display: the preferred payor first, then the others, until one has a bill with RM <amt> left
        Set<String> payors = new LinkedHashSet<>();
        payors.add(payorFirst);
        for (String p : pe.options(pe.PAYOR)) if (!p.toLowerCase().contains("select")) payors.add(p);
        List<String> attempts = new ArrayList<>();
        String payor = "";
        Map<String, String> bill = null;
        int listed = 0, tries = 0;
        for (String p : payors) {
            if (++tries > 15) break;
            if (tries > 1) pe.reopen();
            if (pe.choose(pe.PAYOR, p).isEmpty()) { attempts.add(p + ": not offered"); continue; }
            if (pe.choose(pe.PAYMODE, paymode).isEmpty()) { attempts.add(p + ": pay mode " + paymode + " not offered"); continue; }
            pe.display();
            List<Map<String, String>> bills = pe.bills();
            Map<String, String> b = null;
            for (Map<String, String> x : bills) if (amount(x.get("balance")) >= settle) { b = x; break; }
            if (b == null) { attempts.add(p + ": " + bills.size() + " bill(s), none with RM " + money(amt) + " left"); continue; }
            payor = p; bill = b; listed = bills.size();
            attempts.add(p + ": OK");
            break;
        }
        stepL("Select Payor and Pay Mode; click Display", "Payor \"" + (payor.isEmpty() ? payorFirst : payor) + "\"; Pay Mode \"" + paymode + "\"; Display",
                "The payor's open bills are listed",
                bill != null ? listed + " bill(s) listed; using " + bill.get("invoice") + " (balance RM " + money(bill.get("balance")) + "). Tried: " + attempts
                        : "FAILED — no payor with an open bill. Tried: " + attempts,
                bill != null ? "PASS" : "FAIL");
        if (bill == null) { addSummary("Result", "FAILED — no payor bill with RM " + money(amt) + " left"); return; }

        // ---- Export to Excel
        com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.Export e = pe.export();
        int lines = e.text.isEmpty() ? 0 : e.text.trim().split("\\R").length - 1;
        boolean exported = e.error.isEmpty() && lines > 0;
        stepL("Click Export to Excel", "Click Export to Excel", "The bills file downloads, one line per bill",
                exported ? "Downloaded " + e.fileName + " with " + lines + " bill line(s)" : "FAILED — " + (e.error.isEmpty() ? "file has no bill line" : e.error),
                exported ? "PASS" : "FAIL");
        if (!exported) { addSummary("Result", "FAILED — Export to Excel"); return; }

        // ---- fill the file for one bill and Import (Display again first: Export blanks some grid values)
        pe.reopen();
        pe.choose(pe.PAYOR, payor);
        pe.choose(pe.PAYMODE, paymode);
        pe.display();
        String bankNo = "MBB" + stamp;
        String fileName = "settle_" + stamp + ".csv";
        String content = CSV_HEADER + "\n" + csvRow(payor, today, bankNo, money(amt), bill.get("invoice"), money(bill.get("total")), money(bill.get("balance")),
                money(amt), paymode, "Bayaran ujian automasi " + stamp);
        List<String> imp = pe.importFile(fileName, content);
        List<Map<String, String>> rows = pe.bills();
        Map<String, String> r = rows.isEmpty() ? null : rows.get(0);
        boolean imported = imp.toString().toLowerCase().contains("successfully imported") && r != null
                && bill.get("invoice").equals(r.get("invoice")) && Math.abs(amount(r.get("settle")) - settle) < 0.005 && pe.saveEnabled();
        stepL("Fill in the file and click Import From Excel", "File " + fileName + ": Date " + today + ", Bank Transaction No " + bankNo + ", Receipt RM " + money(amt)
                        + ", Invoice " + bill.get("invoice") + ", Amount to be settled RM " + money(amt) + "; Import From Excel",
                "'Successfully imported'; the bill is shown with RM " + money(amt) + " to settle; Save is enabled",
                (imported ? "Imported" : "FAILED") + " - messages " + imp + "; grid " + rows.size() + " row(s)" + (r == null ? "" : ", " + r.get("invoice") + " settle " + r.get("settle")),
                imported ? "PASS" : "FAIL");
        if (!imported) { addSummary("Result", "FAILED — the filled file was not imported: " + imp); return; }

        // ---- Save
        double before = amount(bill.get("balance"));
        com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.Outcome o = pe.save();
        boolean saved = o.sent() && o.status == 200 && "1".equals(o.resultStatus()) && o.alerts.toString().toLowerCase().contains("done successfully");
        boolean cleared = pe.bills().isEmpty();
        stepL("Click Save", "Click Save", "'Payment Export Import done successfully'; the form clears",
                (saved ? "Saved" : "FAILED") + " - " + o + "; form cleared " + cleared, saved && cleared ? "PASS" : "FAIL");
        if (!saved) { addSummary("Result", "FAILED — Save: " + o); return; }

        // ---- Display again: the balance is lower
        pe.reopen();
        pe.choose(pe.PAYOR, payor);
        pe.choose(pe.PAYMODE, paymode);
        pe.display();
        Map<String, String> again = null;
        for (Map<String, String> x : pe.bills()) if (x.get("invoice").equals(bill.get("invoice"))) again = x;
        double after = again == null ? 0.0 : amount(again.get("balance"));
        boolean dropped = Math.abs((before - settle) - after) < 0.005;
        stepL("Display again", "Payor \"" + payor + "\"; Pay Mode \"" + paymode + "\"; Display",
                "Bill " + bill.get("invoice") + " balance is RM " + String.format("%.2f", before - settle) + " (RM " + money(amt) + " lower)",
                "Balance before RM " + String.format("%.2f", before) + ", after RM " + String.format("%.2f", after) + (again == null ? " (bill no longer listed)" : ""),
                dropped ? "PASS" : "FAIL");

        addSummary("Payor", payor + " / " + paymode);
        addSummary("Payors tried", String.join(" | ", attempts));
        addSummary("Bill settled", bill.get("invoice") + " - RM " + money(amt) + ", bank transaction " + bankNo);
        addSummary("Balance", "RM " + String.format("%.2f", before) + " -> RM " + String.format("%.2f", after));
        addSummary("Write calls sent", pe.writeCalls.isEmpty() ? "none" : String.join(" ; ", pe.writeCalls));
        addSummary("Result", saved && dropped ? "RM " + money(amt) + " settled on " + bill.get("invoice") : "Not confirmed (" + o + ")");
    }
}
