package com.kpj.tests.Billing_page;

import com.google.gson.JsonObject;
import com.kpj.pages.Billing_page.BillListPage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.Billing_page.PortedBillingScreen.*;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Converted from playwright-ts/tests/Billing_page. */
public class BillList extends PortedBillingTestBase<BillListPage> {

    public BillList() { super("Billing_Bill_List", "Billing > List Of Bills"); }

    @Override protected BillListPage createScreen(Page page) { return new BillListPage(page); }
    @Override protected String reportNote() { return "Search, filters, paging, view, export and send-button checks. No bill is sent."; }
    @Override protected String dataSummary() { return "live DevHIS data; nothing was changed"; }
    @Override protected String readOnlyNote() { return "Saving and payment requests are blocked"; }

    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate START = TODAY.minusDays(90);
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final String NO_BILL = "ZZ-NO-SUCH-BILL-000";
    private static final String NO_MRN = "0000000000";
    private static final String SELECT = "--Select--";

    private BillListPage.Search wide(LocalDate to) {
        screen.setRange(START, to);
        return screen.search();
    }

    private static List<String> billNos(List<JsonObject> rows) { return rows.stream().map(r -> text(r, "tranno")).collect(Collectors.toList()); }
    private static List<String> values(List<JsonObject> rows, String key) { return rows.stream().map(r -> text(r, key)).collect(Collectors.toList()); }
    private static <E> List<E> first(List<E> list, int n) { return list.subList(0, Math.min(n, list.size())); }

    private static LocalDate billDate(String s) {
        return LocalDate.parse(s, new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive()
                .appendPattern(s.length() > 9 ? "d-MMM-yyyy" : "d-MMM-yy").toFormatter(java.util.Locale.ENGLISH));
    }

    private Locator radio(String group, String value) { return screen.radio(group, value); }
    private Locator sel(String model) { return screen.select(model); }

    @Test @Order(1)
    void pageLoads() {
        check("Screen loads with search panel, tabs, table and actions", "Open List Of Bills", "All filters, both tabs, the table and buttons are shown", () -> {
            assertThat(page).hasTitle("List Of Bills");
            for (String label : new String[]{"From Date", "To Date", "MRN", "Bill No.", "Bill Status", "Payor Category", "Location",
                    "Department", "Visit Type", "Encounter Type", "Reg. Type", "Cancelled Bills", "Type of Invoice", "E-Invoice"}) {
                assertThat(screen.form().locator("label").filter(new Locator.FilterOptions().setHasText(exactly(label))).first()).isVisible();
            }
            for (Locator c : List.of(screen.fromDate(), screen.toDate(), screen.mrn(), screen.billNo(), screen.button("Find Patient"),
                    screen.button("Search Patient"), screen.cancelledBills(), screen.tab("List of Bills"), screen.tab("Consolidated Bills"), screen.grid())) {
                assertThat(c).isVisible();
            }
            assertThat(screen.consolidatedGrid()).isHidden();
            List<String> headers = screen.headers(screen.grid());
            for (String col : new String[]{"Bill Date", "Bill No.", "MRN", "OPD / IPD No.", "Encounter Type", "Patient Name", "Payor", "Total Bill Amount"}) {
                is(headers.contains(col), "Table column missing: " + col);
            }
            assertThat(screen.pagerButton("Page back")).isDisabled();
            assertThat(screen.button("Export to Excel")).isEnabled();
            assertThat(screen.button("Generate E-Invoice")).isVisible();
            return "Filters, tabs, table and buttons are shown";
        });
    }

    @Test @Order(2)
    void defaults() {
        check("Default filters and the search run on opening", "Look at the filters after opening", "Both dates are today, the list starts empty and Search lists today's bills", () -> {
            String today = date(TODAY);
            assertThat(screen.fromDate()).hasValue(today);
            assertThat(screen.toDate()).hasValue(today);
            assertThat(screen.mrn()).isEmpty();
            assertThat(screen.billNo()).isEmpty();
            assertThat(chosen(sel("BillList.BillStatus"))).hasText(SELECT);
            assertThat(chosen(sel("BillList.departmentid"))).hasText("All");
            assertThat(chosen(sel("BillList.applicablefor"))).hasText("ALL");
            assertThat(radio("radiosPT", "2")).isChecked();
            assertThat(radio("radiosBLT", "0")).isChecked();
            assertThat(radio("radiosEINS", "0")).isChecked();
            assertThat(screen.cancelledBills()).not().isChecked();
            assertThat(screen.gridRows(screen.grid())).hasCount(0);
            BillListPage.Search s = screen.search();
            same(today, text(s.sent, "FromDate"), "From Date sent");
            same(today, text(s.sent, "ToDate"), "To Date sent");
            for (JsonObject r : s.rows) same(TODAY, billDate(text(r, "date")), "A bill not dated today is listed: " + text(r, "tranno"));
            return "Defaults are correct; " + s.total + " bill(s) dated today";
        });
    }

    @Test @Order(3)
    void dateRange() {
        check("Search by date range", "Search the last 90 days", "Only bills inside the range are listed, in the server's order", () -> {
            BillListPage.Search s = wide(TODAY);
            same(date(START), text(s.sent, "FromDate"), "From Date sent");
            for (JsonObject r : s.rows) {
                LocalDate d = billDate(text(r, "date"));
                is(!d.isBefore(START) && !d.isAfter(TODAY), "A bill outside the dates is listed: " + text(r, "tranno"));
            }
            if (s.rows.isEmpty()) throw new Blocked("there are no bills in the last 90 days");
            List<JsonObject> page1 = first(s.rows, 10);
            same(billNos(page1), screen.column("Bill No.", screen.grid()), "Bill numbers on page 1");
            same(values(page1, "mrno"), screen.column("MRN", screen.grid()), "MRNs on page 1");
            same(values(page1, "date"), screen.column("Bill Date", screen.grid()), "Bill dates on page 1");
            is(s.total >= s.rows.size(), "The total is smaller than the page");
            return s.total + " bill(s); page 1 is inside the dates";
        });
    }

    @Test @Order(4)
    void radios() {
        check("Visit, invoice and e-invoice choices filter the list", "Select each radio choice", "Each choice lists only matching bills", () -> {
            BillListPage.Search all = wide(YESTERDAY);
            BillListPage.Search opd = screen.searchVia(() -> radio("radiosPT", "0").check());
            is(opd.rows.stream().allMatch(r -> number(r, "opd_ipd") == 0), "OPD lists other bills");
            same("OP", selected(sel("BillList.applicablefor")), "Encounter Type after OPD");
            BillListPage.Search ipd = screen.searchVia(() -> radio("radiosPT", "1").check());
            is(ipd.rows.stream().allMatch(r -> number(r, "opd_ipd") == 1), "IPD lists other bills");
            same("IP", selected(sel("BillList.applicablefor")), "Encounter Type after IPD");
            same(all.total, opd.total + ipd.total, "OPD plus IPD differs from All");
            same(all.total, screen.searchVia(() -> radio("radiosPT", "2").check()).total, "All does not return the full list again");
            BillListPage.Search inv = screen.searchVia(() -> radio("radiosBLT", "4").check());
            is(billNos(inv.rows).stream().noneMatch(n -> n.toUpperCase().matches("(CN|DN).*")), "Bill lists credit or debit notes");
            BillListPage.Search cn = screen.searchVia(() -> radio("radiosBLT", "1").check());
            is(billNos(cn.rows).stream().allMatch(n -> n.toUpperCase().startsWith("CN")), "CN lists other documents");
            BillListPage.Search dn = screen.searchVia(() -> radio("radiosBLT", "2").check());
            is(billNos(dn.rows).stream().allMatch(n -> n.toUpperCase().startsWith("DN")), "DN lists other documents");
            BillListPage.Search refund = screen.searchVia(() -> radio("radiosBLT", "3").check());
            same(all.total, inv.total + cn.total + dn.total + refund.total, "Bill, CN, DN and CN Refund do not add up to All");
            screen.searchVia(() -> radio("radiosBLT", "0").check());
            screen.searchVia(() -> radio("radiosEINS", "1").check());
            assertThat(screen.button("Generate E-Invoice")).isEnabled();
            screen.expectToast(() -> screen.button("Generate E-Invoice").click(), "Please Select Payor!");
            screen.searchVia(() -> radio("radiosEINS", "2").check());
            assertThat(screen.button("Generate E-Invoice")).isDisabled();
            return "All choices filter as expected; Generate E-Invoice asks for a payor";
        });
    }

    @Test @Order(5)
    void billStatus() {
        check("Bill Status filter", "Search Settled, Unsettled, then no status", "Settled and Unsettled together make the full list", () -> {
            same(List.of(SELECT, "Settled", "Unsettled"), options(sel("BillList.BillStatus")), "Bill Status choices");
            BillListPage.Search all = wide(YESTERDAY);
            screen.pick(sel("BillList.BillStatus"), "Settled");
            BillListPage.Search settled = screen.search();
            screen.pick(sel("BillList.BillStatus"), "Unsettled");
            BillListPage.Search unsettled = screen.search();
            is(billNos(unsettled.rows).stream().noneMatch(billNos(settled.rows)::contains), "A bill is both settled and unsettled");
            same(all.total, settled.total + unsettled.total, "Settled plus unsettled differs from all bills");
            screen.pick(sel("BillList.BillStatus"), SELECT);
            same(all.total, screen.search().total, "Clearing the status does not return the full list");
            return "Settled " + settled.total + " + Unsettled " + unsettled.total + " = " + all.total;
        });
    }

    @Test @Order(6)
    void billNumber() {
        check("Search by Bill No.", "Search an unknown number, then a listed one", "Unknown finds nothing; a listed number finds that bill", () -> {
            BillListPage.Search all = wide(TODAY);
            screen.clearToasts();
            screen.billNo().fill(NO_BILL);
            is(screen.search().rows.isEmpty(), "An unknown bill number returns bills");
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText("No records found!")).first()).isVisible();
            assertThat(screen.errorToasts()).hasCount(0);
            if (all.rows.isEmpty()) throw new Blocked("there are no bills in the last 90 days to search for");
            String no = text(all.rows.get(0), "tranno");
            screen.billNo().fill(no);
            BillListPage.Search found = screen.search();
            is(!found.rows.isEmpty() && billNos(found.rows).stream().allMatch(n -> n.contains(no)), "Searching a listed bill number does not find it");
            return "Unknown number finds nothing; the listed bill is found";
        });
    }

    @Test @Order(7)
    void validation() {
        check("Date and MRN messages", "Enter bad dates and an empty or unknown MRN", "The right message is shown", () -> {
            String today = date(TODAY);
            screen.setDate(screen.fromDate(), "99/99/" + TODAY.getYear());
            int before = screen.listRequests;
            screen.expectToast(() -> screen.searchButton().click(), "Invalid From Date!");
            assertThat(screen.fromDate()).hasValue(today);
            screen.setDate(screen.toDate(), "31/02/" + TODAY.getYear());
            screen.expectToast(() -> screen.searchButton().click(), "Invalid To Date!");
            assertThat(screen.toDate()).hasValue(today);
            // the screen may warn as soon as the date is typed, or only on Search
            screen.clearToasts();
            screen.setDate(screen.toDate(), date(TODAY.minusDays(5)));
            screen.searchButton().click();
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText(Pattern.compile(
                    "From Date cannot be after To Date|To Date should be greater than or equal to From Date"))).first()).isVisible();
            screen.idle();
            screen.openFresh();
            int beforeMrn = screen.listRequests;
            screen.clearToasts();
            screen.button("Find Patient").click();
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText(Pattern.compile("Please Enter MRN No"))).first()).isVisible();
            screen.mrn().fill(NO_MRN);
            screen.clearToasts();
            screen.button("Find Patient").click();
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText("Patient Not Found!")).first()).isVisible();
            screen.idle();
            same(beforeMrn, screen.listRequests, "A bill search was sent without a valid patient");
            return "All messages are shown";
        });
    }

    @Test @Order(8)
    void paging() {
        check("Pages and page size", "Move through the pages and choose 20 per page", "Each page shows the next bills", () -> {
            BillListPage.Search all = wide(TODAY);
            int total = all.total;
            if (total <= 20) throw new Blocked("only " + total + " bill(s) in the last 90 days; paging needs more than 20");
            int pages = (total + 9) / 10;
            BillListPage.Search second = screen.pageVia(() -> screen.pagerButton("Page forward").click());
            assertThat(screen.pageInput()).hasValue("2");
            is(billNos(second.rows).stream().noneMatch(billNos(all.rows)::contains), "Page 2 repeats bills from page 1");
            same(billNos(second.rows), screen.column("Bill No.", screen.grid()), "Bills on page 2");
            screen.pageVia(() -> screen.pagerButton("Page to last").click());
            assertThat(screen.pageInput()).hasValue(String.valueOf(pages));
            assertThat(screen.gridRows(screen.grid())).hasCount(total - (pages - 1) * 10);
            assertThat(screen.pagerButton("Page forward")).isDisabled();
            screen.pageVia(() -> screen.pagerButton("Page back").click());
            assertThat(screen.pageInput()).hasValue(String.valueOf(pages - 1));
            screen.pageVia(() -> screen.pagerButton("Page to first").click());
            assertThat(screen.pageInput()).hasValue("1");
            screen.pageVia(() -> screen.pageSize().selectOption(new com.microsoft.playwright.options.SelectOption().setLabel("20")));
            assertThat(screen.pagerCount()).hasText(Pattern.compile("^\\s*1\\s*-\\s*20 of " + total + " items\\s*$"));
            return "Paging works over " + total + " bills";
        });
    }

    @Test @Order(9)
    void consolidatedAndPatientSearch() {
        check("Consolidated Bills tab and patient search window", "Open the tab, then open and close Search Patient", "The tab lists its own bills; the window opens and closes", () -> {
            BillListPage.Search s = screen.searchVia(() -> screen.tab("Consolidated Bills").click(), BillListPage.CONSOLIDATED);
            same(List.of("Bill Date", "Bill No.", "MRN", "OPD / IPD No.", "Patient Name", "Payor", "Total Bill Amount", "Net Bill Amount", "Print"),
                    screen.headers(screen.consolidatedGrid()), "Consolidated columns");
            screen.tab("List of Bills").click();
            assertThat(screen.grid()).isVisible();
            screen.idle();
            screen.button("Search Patient").click();
            Locator modal = page.locator(".modal.in .patient-search-modal");
            assertThat(modal).isVisible();
            assertThat(modal.locator("input[ng-model='PatientData.MRNo']").first()).isVisible();
            screen.idle();
            page.locator(".modal.in [ng-click='CloseModel();']").first().click();
            assertThat(modal).isHidden();
            return s.total + " consolidated bill(s); the search window opens and closes";
        });
    }

    @Test @Order(10)
    void viewBill() {
        check("View opens the bill", "Press View on a listed bill", "The bill screen opens for the same patient", () -> {
            BillListPage.Search s = wide(TODAY);
            int index = -1;
            for (int i = 0; i < s.rows.size() && index < 0; i++) {
                if (!"true".equals(text(s.rows.get(i), "closedbill"))) index = i;
            }
            if (index < 0) throw new Blocked("no bill on the first page can be opened");
            JsonObject bill = s.rows.get(index);
            screen.viewButtons().nth(index).click();
            assertThat(page).hasURL(Pattern.compile("#/(OPD|IPD)Bill$"));
            assertThat(page.locator("input[ng-model='PatientDetails.MRNo']").first()).hasValue(text(bill, "mrno"));
            return "Bill " + text(bill, "tranno") + " opened for its patient";
        });
    }

    @Test @Order(11)
    void export() {
        check("Export to Excel", "Search 90 days and press Export to Excel", "An Excel file with every bill of the search downloads", () -> {
            BillListPage.Search all = wide(TODAY);
            if (all.total == 0) throw new Blocked("there are no bills in the last 90 days to export");
            com.microsoft.playwright.Download[] file = {null};
            BillListPage.Search everything = screen.pageVia(() -> file[0] = page.waitForDownload(() -> screen.button("Export to Excel").click()));
            same(all.total, everything.rows.size(), "The export did not fetch every bill");
            is(file[0].suggestedFilename().toLowerCase().endsWith(".xlsx"), "Unexpected file name " + file[0].suggestedFilename());
            StringBuilder xml = new StringBuilder();
            try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(Files.newInputStream(file[0].path()))) {
                while (zip.getNextEntry() != null) xml.append(new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
            for (String col : new String[]{"Bill Date", "Bill No.", "MRN", "Patient Name", "Payor", "Total Bill Amount", "Net Bill Amount"}) {
                is(xml.indexOf(col) >= 0, "The file has no column " + col);
            }
            is(billNos(everything.rows).stream().allMatch(n -> xml.indexOf(n) >= 0), "A bill is missing from the file");
            return "The file contains all " + all.total + " bill(s)";
        });
    }

    @Test @Order(12)
    void enterMrn() {
        check("Enter in MRN looks up the patient", "Type an unknown MRN, then a listed one, and press Enter", "Unknown is reported; a listed MRN shows only that patient", () -> {
            BillListPage.Search all = wide(TODAY);
            screen.clearToasts();
            screen.mrn().fill(NO_MRN);
            int before = screen.listRequests;
            screen.mrn().press("Enter");
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText("Patient Not Found!")).first()).isVisible();
            screen.idle();
            same(before, screen.listRequests, "A bill search was sent for an unknown patient");
            if (all.rows.isEmpty()) throw new Blocked("there are no bills in the last 90 days to take an MRN from");
            String mrn = text(all.rows.get(0), "mrno");
            screen.clearToasts();
            screen.mrn().fill(mrn);
            BillListPage.Search s = screen.searchVia(() -> screen.mrn().press("Enter"));
            is(!s.rows.isEmpty() && s.rows.stream().allMatch(r -> text(r, "mrno").equals(mrn)), "The list is not limited to that patient");
            return "Unknown MRN is reported; a listed MRN shows that patient's bills";
        });
    }

    @Test @Order(13)
    void eBillNeedsSelection() {
        check("Submit e-Bill with no bill selected", "Search, select nothing and press Submit e-Bill", "A message asks to select a bill", () -> {
            sendWithNothingSelected("Submit e-Bill");
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText("Please select at least one bill")).first()).isVisible();
            return "The message is shown; nothing was sent";
        });
    }

    @Test @Order(14)
    void textOutputNeedsSelection() { silentButton("Submit Text Output"); }

    @Test @Order(15)
    void ftpNeedsSelection() { silentButton("Submit FTP"); }

    @Test @Order(16)
    void approvedAmountNeedsSelection() { silentButton("Company Approved Amount"); }

    @Test @Order(17)
    void sendingSelectedBills() {
        check("Sending a selected bill", "Select a bill and press a send button", "A confirmation is asked before sending", () -> {
            throw new Excluded("not run: Submit Text Output and Submit FTP send the selected bills immediately, with no confirmation");
        });
    }

    @Test @Order(18)
    void rowSendActions() {
        check("SMS, WhatsApp, Print and Reprint on a bill", "Press the icons on a bill row", "The bill is sent or printed", () -> {
            throw new Excluded("not run: these transmit or print patient information");
        });
    }

    private void sendWithNothingSelected(String button) {
        wide(TODAY);
        assertThat(screen.selectedRows()).hasCount(0);
        screen.clearToasts();
        screen.button(button).click();
    }

    private void silentButton(String button) {
        check(button + " with no bill selected", "Search, select nothing and press " + button, "A message asks to select a bill or patient", () -> {
            sendWithNothingSelected(button);
            page.waitForTimeout(2500);
            is(screen.toasts().count() > 0, button + " does nothing and shows no message");
            return "A message is shown";
        });
    }
}
