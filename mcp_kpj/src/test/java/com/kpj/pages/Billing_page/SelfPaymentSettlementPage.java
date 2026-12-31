package com.kpj.pages.Billing_page;

import com.google.gson.JsonObject;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Billing &gt; Payment Settlement &gt; Self ({@code #/SelfPaymentSettlement}).
 * Converted from SelfPaymentSettlementPage.ts. The Payment Window's OK button is never clicked, and while the window
 * is open every call that is not a read is aborted.
 */
public class SelfPaymentSettlementPage extends PortedBillingScreen {

    public static final String HREF = "#/SelfPaymentSettlement";
    private static final Pattern READ_ONLY = Pattern.compile("(?i)/Fetch|CommonDropdown|getInternalmsg|GetUserID|AdminDashboard|TillStatus|TillFetch|GetLogedInUserDetails|HolidayorDaymaster|ccwdlocal/recovery-list");

    public static final class BillSearch {
        public final boolean found;
        public final JsonObject sent;
        public final List<JsonObject> bills;
        BillSearch(boolean found, JsonObject sent, List<JsonObject> bills) { this.found = found; this.sent = sent; this.bills = bills; }
    }

    public int billRequests;
    public volatile boolean paymentLock;
    public final List<String> apiCalls = Collections.synchronizedList(new ArrayList<>());

    public SelfPaymentSettlementPage(Page page) {
        super(page);
        page.onRequest(r -> {
            if (!r.url().toLowerCase().contains("/api/")) return;
            apiCalls.add(r.method() + " " + URI.create(r.url()).getPath());
            if (isExec(r.url(), "/api/bill/fetch", text(payload(r), "ExecFlag"), "GETBILLDATA")) billRequests++;
        });
    }

    @Override
    public void installGuards() {
        super.installGuards();
        page.route(url -> url.toLowerCase().contains("/api/"), route -> {
            if (paymentLock && !READ_ONLY.matcher(route.request().url()).find()) {
                blockedWrites.add(route.request().method() + " " + shortUrl(route.request().url()));
                route.abort();
            } else {
                route.fallback();
            }
        });
    }

    private static boolean isExec(String url, String part, String flag, String wanted) {
        return url.toLowerCase().contains(part) && wanted.equals(flag);
    }

    private static boolean isExec(Response r, String part, String wanted) {
        return isExec(r.url(), part, text(payload(r.request()), "ExecFlag"), wanted);
    }

    @Override
    protected boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, "form#SelfPaymentSettlementForm", "^\\s*Billing\\s*$", "^\\s*Payment Settlement\\s*$");
        if (!ok) throw new Unavailable("this account could not open Payment Settlement > Self from the menu");
        idle();
        assertThat(cashCounter().locator("option").nth(1)).isAttached();
        billRequests = 0;
        return ok;
    }

    // ---- locators --------------------------------------------------------------------------

    public Locator heading() { return page.locator("header.main-header .page_title"); }
    public Locator form() { return page.locator("form#SelfPaymentSettlementForm"); }
    public Locator panelHeading() { return form().locator(".panel-heading").first(); }
    public Locator dateRange() { return form().locator("#IsDateRange"); }
    public Locator fromDate() { return form().locator("#FromDate"); }
    public Locator toDate() { return form().locator("#ToDate"); }
    public Locator regType(String value) { return form().locator("input[type='radio'][name='PatientType'][value='" + value + "']"); }
    public Locator mrn() { return form().locator("input[ng-model='PatientData.MRNO']"); }
    public Locator findPatient() { return form().locator("button[ng-click='FindPatient();']"); }
    public Locator searchPatient() { return form().locator("button[ng-click='OpenPopupScreen()']"); }
    public Locator searchButton() { return form().locator("button[ng-click='fnFillBillDetails();']"); }
    public Locator tab(String target) { return form().locator(".nav-tabs a[data-toggle='tab'][data-target='" + target + "']"); }
    public Locator billsPane() { return form().locator("#Bills"); }
    public Locator paymentsPane() { return form().locator("#Payments"); }
    public Locator blockedPane() { return form().locator("#BlockedInvoices"); }
    public Locator billsTable() { return billsPane().locator("table").first(); }
    public Locator billRows() { return billsTable().locator("tbody tr"); }
    public Locator billTick(int i) { return billRows().nth(i).locator("input[type='checkbox']"); }
    public Locator ticked() { return billRows().locator("input[type='checkbox']:checked"); }
    public Locator paymentsTable() { return paymentsPane().locator("table").first(); }
    public Locator paymentRows() { return paymentsTable().locator("tbody tr[role='row']"); }
    public Locator serviceAmount() { return form().locator("input[ng-model='BillDetails.ServicePayAmount']"); }
    public Locator netAmount() { return form().locator("input[ng-model='BillDetails.netbillamount']"); }
    public Locator settle() { return form().locator("button[ng-click='fnSettleBillWithTill()']"); }
    public Locator billType() { return form().locator("select[ng-model='PatientData.billtype']"); }
    public Locator cashCounter() { return form().locator("select[ng-model='PatientData.CashCounterId']"); }
    public Locator paymentWindow() {
        return page.locator(".modal").filter(new Locator.FilterOptions().setHas(page.locator("[ng-controller='paymentWindowController']")));
    }
    public Locator paymentField(String model) { return paymentWindow().locator("input[ng-model='PaymentDetails." + model + "']"); }

    /** The note under Cash Counter when its till has not been opened. */
    public Locator counterClosed() { return page.getByText("This Cash Counter has not been opened today").first(); }

    public void setDate(Locator input, String value) { typeDate(input, value, heading()); }

    // ---- patient and bill search --------------------------------------------------------------

    /** Enter an MRN and run the patient lookup with {@code trigger}. */
    public BillSearch find(String mrnValue, Runnable trigger) {
        idle();
        mrn().fill(mrnValue);
        assertThat(mrn()).hasValue(mrnValue);
        Response[] bills = {null};
        java.util.function.Consumer<Response> watch = r -> { if (isExec(r, "/api/bill/fetch", "GETBILLDATA")) bills[0] = r; };
        page.onResponse(watch);
        try {
            Response lookup = page.waitForResponse(r -> isExec(r, "/api/patientregistration/fetchpatientdata", "GetCashCreditSalePatientInfo"),
                    new Page.WaitForResponseOptions().setTimeout(60000), trigger);
            if (lookup.status() != 200) throw new AssertionError("The patient lookup failed with server error " + lookup.status());
            if (PortedBillingScreen.rows(lookup).isEmpty()) { idle(); return new BillSearch(false, new JsonObject(), List.of()); }
            for (int i = 0; i < 240 && bills[0] == null; i++) page.waitForTimeout(250);
        } finally {
            page.offResponse(watch);
        }
        if (bills[0] == null) throw new AssertionError("The patient was found but the bills were never requested");
        return result(bills[0]);
    }

    public BillSearch find(String mrnValue) { return find(mrnValue, () -> findPatient().click()); }

    public BillSearch searchBills() {
        idle();
        return result(page.waitForResponse(r -> isExec(r, "/api/bill/fetch", "GETBILLDATA"),
                new Page.WaitForResponseOptions().setTimeout(60000), () -> searchButton().click()));
    }

    private BillSearch result(Response r) {
        if (r.status() != 200) throw new AssertionError("The bill search failed with server error " + r.status());
        List<JsonObject> bills = PortedBillingScreen.rows(r);
        idle();
        assertThat(billRows()).hasCount(bills.size());
        return new BillSearch(true, payload(r.request()), bills);
    }

    @SuppressWarnings("unchecked")
    public List<String> billColumn(String header) {
        return (List<String>) billsTable().evaluate("(table, wanted) => { const clean = s => (s || '').replace(/\\s+/g, ' ').trim();"
                + " const i = [...table.querySelectorAll('thead th')].findIndex(th => clean(th.textContent) === wanted);"
                + " if (i < 0) throw new Error('column not found: ' + wanted);"
                + " return [...table.querySelectorAll('tbody tr')].map(tr => clean(tr.children[i] && tr.children[i].textContent)); }", header);
    }

    @SuppressWarnings("unchecked")
    public List<String> headers(Locator table) {
        return (List<String>) table.locator("thead th").evaluateAll("ths => ths.map(t => (t.textContent || '').replace(/\\s+/g, ' ').trim()).filter(t => t)");
    }

    /** MRNs with unsettled self-pay bills, most bills first, read through the application's own Bill List search. */
    @SuppressWarnings("unchecked")
    public List<String> outstandingMrns() {
        Object found = page.evaluate("async a => { const r = await fetch('/api/BillListSearch/Fetch', { method: 'POST', headers: {'Content-Type': 'application/json'},"
                + " body: JSON.stringify({ ExecFlag: 'GetBillList', FromDate: a.from, ToDate: a.to, BillStatus: '2', LocationID: Number(localStorage.getItem('LocationId')) || 1,"
                + " Opd_Ipd: 2, IsInvoice: true, PageIndex: 0, PageSize: 0, IsforPharmacyBillList: false, VisitTypeID: 0, BillListType: '4', EinvoiceStatus: 0, Encountertypeid: 3 }) });"
                + " if (!r.ok) return []; const body = await r.json(); if (!Array.isArray(body)) return []; const n = new Map();"
                + " for (const b of body) { const m = String(b.mrno || '').trim(); if (m && Number(b.balanceamountself || 0) > 0) n.set(m, (n.get(m) || 0) + 1); }"
                + " return [...n.entries()].sort((x, y) => y[1] - x[1]).map(x => x[0]); }",
                Map.of("from", date(LocalDate.now().minusDays(90)), "to", date(LocalDate.now())));
        return (List<String>) found;
    }
}
