package com.kpj.pages.Billing_page;

import com.google.gson.JsonObject;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Billing &gt; List Of Bills ({@code #/BillList}). Converted from playwright-ts/tests/pages/Billing_page/BillListPage.ts.
 * Never clicked: Submit e-Bill, Generate E-Invoice, approvals, FTP/text output, SMS, WhatsApp, status popups,
 * attachment upload, postage tracking and print.
 */
public class BillListPage extends PortedBillingScreen {

    public static final String HREF = "#/BillList";
    public static final String LIST = "GetBillList";
    public static final String CONSOLIDATED = "GETBILLLISTSEARCHFORCONSOLIDATED";

    /** A search: what was sent, the rows of this page and the size of the whole result. */
    public static final class Search {
        public final JsonObject sent;
        public final List<JsonObject> rows;
        public final int total;
        Search(Response r) {
            if (r.status() != 200) throw new AssertionError("The bill search failed with server error " + r.status());
            sent = payload(r.request());
            rows = PortedBillingScreen.rows(r);
            // the list is paged on the server: every row carries the size of the whole result
            total = rows.isEmpty() ? 0 : rows.get(0).has("RecordCount") && number(rows.get(0), "RecordCount") > 0
                    ? (int) number(rows.get(0), "RecordCount") : rows.size();
        }
    }

    public int listRequests;

    public BillListPage(Page page) {
        super(page);
        page.onRequest(r -> { if (isFetch(r.url()) && LIST.equals(text(payload(r), "ExecFlag"))) listRequests++; });
    }

    private static boolean isFetch(String url) { return url.toLowerCase().contains("/api/billlistsearch/fetch"); }

    @Override
    public void installGuards() {
        super.installGuards();
        // named IUD but only checks for an escalation when the screen opens; blocking it breaks the screen
        page.route(Pattern.compile(".*/api/BillListSearch/IUDAttachment.*", Pattern.CASE_INSENSITIVE), route -> {
            if ("CheckCreditAdminEscalation".equals(text(payload(route.request()), "ExecFlag"))) route.resume();
            else route.fallback();
        });
        // nothing may leave the hospital system, whatever the call is named
        page.route(Pattern.compile(".*/api/[^?]*(TextOutput|FTP|EBill|E-?Invoice|SMS|Whatsapp)[^?]*.*", Pattern.CASE_INSENSITIVE), route -> {
            blockedWrites.add(route.request().method() + " " + shortUrl(route.request().url()));
            route.abort();
        });
    }

    @Override
    protected boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, "form#billList", "^\\s*Billing\\s*$");
        if (!ok) throw new Unavailable("this account could not open Billing > List Of Bills from the menu");
        idle();
        assertThat(select("BillList.BillStatus").locator("option")).hasCount(3);
        return true;
    }

    // ---- form --------------------------------------------------------------------------

    public Locator heading() { return page.locator("header.main-header .page_title"); }
    public Locator form() { return page.locator("form#billList"); }
    public Locator input(String model) { return form().locator("input[ng-model='" + model + "']"); }
    public Locator fromDate() { return input("BillList.FromDate"); }
    public Locator toDate() { return input("BillList.ToDate"); }
    public Locator mrn() { return input("BillList.MRNO"); }
    public Locator billNo() { return input("BillList.BillNO"); }
    public Locator cancelledBills() { return input("selectAllCancelled"); }
    public Locator select(String model) { return form().locator("select[ng-model='" + model + "']"); }
    public Locator radio(String name, String value) { return form().locator("input[type='radio'][name='" + name + "'][value='" + value + "']"); }
    public Locator button(String name) { return form().getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(name)).first(); }
    public Locator searchButton() {
        return form().locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Search\\s*$"))).first();
    }
    public Locator tab(String name) { return form().locator(".nav-tabs a[data-toggle='tab']").filter(new Locator.FilterOptions().setHasText(exactly(name))); }

    // ---- searching ---------------------------------------------------------------------

    private Search fetch(Runnable action, String execFlag) {
        idle();
        Response r = page.waitForResponse(x -> isFetch(x.url()) && execFlag.equals(text(payload(x.request()), "ExecFlag")),
                new Page.WaitForResponseOptions().setTimeout(60000), action);
        Search s = new Search(r);
        idle();
        return s;
    }

    /** A new search, which always shows page 1. */
    public Search searchVia(Runnable action, String execFlag) {
        Search s = fetch(action, execFlag);
        expectTotal(s.total, CONSOLIDATED.equals(execFlag) ? consolidatedGrid() : grid());
        return s;
    }

    public Search searchVia(Runnable action) { return searchVia(action, LIST); }
    public Search search() { return searchVia(() -> searchButton().click()); }

    /** A page or page-size change. */
    public Search pageVia(Runnable action) { return fetch(action, LIST); }

    public void setDate(Locator input, String value) { typeDate(input, value, heading()); }

    /** To Date first, so a new range that starts after the current To Date is accepted. */
    public void setRange(LocalDate from, LocalDate to) {
        setDate(toDate(), date(to));
        setDate(fromDate(), date(from));
        clearToasts();
    }

    // ---- grid ---------------------------------------------------------------------------

    public Locator grid() { return page.locator("#grid1"); }
    public Locator consolidatedGrid() { return page.locator("#grid2"); }
    public Locator gridRows(Locator grid) { return grid.locator(".ui-grid-render-container-body .ui-grid-row"); }
    public Locator pagerCount() { return grid().locator(".ui-grid-pager-count"); }
    public Locator pageInput() { return grid().locator(".ui-grid-pager-control-input"); }
    public Locator maxPages() { return grid().locator(".ui-grid-pager-max-pages-number"); }
    public Locator pagerButton(String name) { return grid().getByRole(AriaRole.MENUITEM, new Locator.GetByRoleOptions().setName(name).setExact(true)); }
    public Locator pageSize() { return grid().locator(".ui-grid-pager-row-count-picker select"); }
    public Locator viewButtons() { return gridRows(grid()).locator("button[ng-click*='ViewBillDetails']"); }

    public Locator selectedRows() { return grid().locator(".ui-grid-row-selected"); }

    @SuppressWarnings("unchecked")
    public List<String> headers(Locator grid) {
        return (List<String>) grid.evaluate("g => [...g.querySelectorAll('.ui-grid-header-cell')].map(c => (c.innerText || '').replace(/\\s+/g, ' ').trim()).filter(t => t)");
    }

    @SuppressWarnings("unchecked")
    public List<String> column(String header, Locator grid) {
        return (List<String>) grid.evaluate("(el, wanted) => { const clean = s => (s || '').replace(/\\s+/g, ' ').trim();"
                + " const head = [...el.querySelectorAll('.ui-grid-header-cell')].find(h => clean(h.innerText) === wanted);"
                + " if (!head) throw new Error('column not shown: ' + wanted); const cls = [...head.classList].find(c => /^ui-grid-coluiGrid-/.test(c));"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-row .' + cls)].map(c => clean(c.innerText)); }", header);
    }

    /** "1 - n of total items" and that many rows; or no rows and no count text when total is 0. */
    public void expectTotal(int total, Locator grid) {
        if (total == 0) {
            assertThat(gridRows(grid)).hasCount(0);
            assertThat(grid.locator(".ui-grid-pager-count span")).isHidden();
            return;
        }
        int last = Math.min(total, 10);
        assertThat(grid.locator(".ui-grid-pager-count")).hasText(Pattern.compile("^\\s*1\\s*-\\s*" + last + " of " + total + " items\\s*$"));
        assertThat(gridRows(grid)).hasCount(last);
    }
}
