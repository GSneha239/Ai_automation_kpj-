package com.kpj.tests.Billing_page;

import com.google.gson.JsonObject;
import com.kpj.pages.Billing_page.SelfPaymentSettlementPage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.Billing_page.PortedBillingScreen.*;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Converted from playwright-ts/tests/Billing_page. */
public class SelfPaymentSettlement extends PortedBillingTestBase<SelfPaymentSettlementPage> {

    public SelfPaymentSettlement() { super("Billing_Self_Payment_Settlement", "Billing > Payment Settlement > Self"); }

    @Override protected SelfPaymentSettlementPage createScreen(Page page) { return new SelfPaymentSettlementPage(page); }
    @Override protected String reportNote() { return "Patient search, bill selection, validation and the Payment Window. No payment is saved."; }
    @Override protected String dataSummary() { return "a real patient with an unpaid bill is read; the Payment Window is always cancelled"; }
    @Override protected String readOnlyNote() { return "Saving and payment requests are blocked"; }

    private static final LocalDate TODAY = LocalDate.now();
    private static final String NO_MRN = "0000000000";
    private static final String NO_COUNTER = "-Select-";
    private static final int CANDIDATES = 8;
    private final String counter = System.getProperty("cashdesk.counter", "ACCIDENT AND EMERGENCY");

    /** Press Settle Bill; the application first checks that this user's till is open on the counter. */
    private void pressSettle() {
        screen.clearToasts();
        screen.settle().click();
        assertThat(screen.paymentWindow().or(screen.toasts()).first()).isVisible();
        Locator till = screen.toasts().filter(new Locator.FilterOptions().setHasText(Pattern.compile("till", Pattern.CASE_INSENSITIVE)));
        if (till.count() > 0) throw new Blocked("needs an open till for this user: " + norm(till.first().innerText()));
    }

    private static double balance(JsonObject bill) { return number(bill, "balanceamountself"); }
    private static String money(JsonObject bill) { return String.format(java.util.Locale.US, "%.2f", balance(bill)); }
    private static String shown(JsonObject bill, String key) { return String.format(java.util.Locale.US, "%,.2f", number(bill, key)); }

    private static int firstOwing(List<JsonObject> bills) {
        for (int i = 0; i < bills.size(); i++) if (balance(bills.get(i)) > 0) return i;
        return -1;
    }

    private List<String> candidates() {
        String given = norm(cfgValue("devhis.self.mrn", "DEVHIS_SELF_MRN"));
        List<String> all = given.isEmpty() ? screen.outstandingMrns() : List.of(given);
        if (all.isEmpty()) throw new Blocked("no patient with an unpaid bill was found in the last 90 days");
        return all.subList(0, Math.min(CANDIDATES, all.size()));
    }

    private static final class Loaded {
        String mrn;
        String type;
        SelfPaymentSettlementPage.BillSearch search;
    }

    /** A patient with an unpaid bill and at least {@code min} bills, searched with Date Range off. */
    private Loaded patient(int min) {
        List<String> mrns = candidates();
        // IPD then OPD: with Reg. Type "All" the screen answers "Patient Not Found!" (see regTypeAll)
        for (String type : new String[]{"1", "0"}) {
            screen.regType(type).check();
            screen.idle();
            screen.dateRange().uncheck();
            assertThat(screen.fromDate()).isDisabled();
            for (String mrn : mrns) {
                SelfPaymentSettlementPage.BillSearch s = screen.find(mrn);
                if (s.found && firstOwing(s.bills) >= 0 && s.bills.size() >= min) {
                    Loaded l = new Loaded();
                    l.mrn = mrn;
                    l.search = s;
                    l.type = type;
                    return l;
                }
            }
        }
        throw new Blocked("none of " + mrns.size() + " candidate patient(s) lists " + min + " or more unpaid bill(s)");
    }

    @Test @Order(1)
    void pageLoads() {
        check("Screen loads with search panel, tabs and settlement controls", "Open Payment Settlement, Self", "All fields, tabs, columns and buttons are shown", () -> {
            assertThat(screen.heading()).containsText(Pattern.compile("payment settlement - self", Pattern.CASE_INSENSITIVE));
            for (Locator c : List.of(screen.dateRange(), screen.fromDate(), screen.toDate(), screen.mrn(), screen.findPatient(),
                    screen.searchPatient(), screen.searchButton(), screen.regType("0"), screen.regType("1"), screen.regType("3"),
                    widget(screen.billType()), screen.billsPane(), screen.serviceAmount(), screen.netAmount(), widget(screen.cashCounter()), screen.settle())) {
                assertThat(c).isVisible();
            }
            assertThat(screen.paymentsPane()).isHidden();
            same(List.of("Date", "Bill No.", "MRN No.", "IPD No./OPD No.", "Patient Name", "Company Name", "Total Bill Amount", "Self Concession",
                    "Tax", "Net Amount", "Self Pay", "Company Pay", "Self Balance", "Company Balance", "Sales Return Amount", "Cash Counter"),
                    screen.headers(screen.billsTable()), "Service Bills columns");
            return "All fields, tabs and buttons are shown";
        });
    }

    @Test @Order(2)
    void defaults() {
        check("Default values", "Look at the fields after opening", "Date Range on, today's dates, OPD, Bill Type ALL, no bills", () -> {
            assertThat(screen.dateRange()).isChecked();
            assertThat(screen.fromDate()).hasValue(date(TODAY));
            assertThat(screen.toDate()).hasValue(date(TODAY));
            assertThat(screen.regType("0")).isChecked();
            assertThat(screen.mrn()).isEmpty();
            assertThat(chosen(screen.billType())).hasText("ALL");
            assertThat(screen.billRows()).hasCount(0);
            assertThat(screen.serviceAmount()).isDisabled();
            assertThat(screen.netAmount()).isDisabled();
            same(0, screen.billRequests, "A bill search ran on opening");
            return "Defaults are correct";
        });
    }

    @Test @Order(3)
    void dropdowns() {
        check("Bill Type and Cash Counter lists", "Choose different values", "Lists are filled and choosing does not search", () -> {
            same(List.of("Service Bill", "Pharmacy Bill", "ALL"), options(screen.billType()), "Bill Type choices");
            for (String o : options(screen.billType())) screen.pick(screen.billType(), o);
            List<String> all = options(screen.cashCounter());
            same(NO_COUNTER, all.get(0), "First cash counter choice");
            List<String> counters = all.subList(1, all.size());
            is(!counters.isEmpty() && counters.stream().distinct().count() == counters.size(), "Cash counter names are missing or repeated");
            String original = selected(screen.cashCounter());
            String other = counters.stream().filter(c -> !c.equals(original)).findFirst().orElse(null);
            if (other == null) throw new Blocked("only one cash counter exists");
            screen.pick(screen.cashCounter(), other);
            screen.pick(screen.cashCounter(), original);
            same(0, screen.billRequests, "Choosing a value ran a search");
            return counters.size() + " cash counters; selection works";
        });
    }

    @Test @Order(4)
    void mrnSearch() {
        check("MRN search lists unpaid bills", "Find a patient, then search with Date Range on", "The patient's bills are shown as returned", () -> {
            Loaded p = patient(1);
            List<JsonObject> bills = p.search.bills;
            same(p.mrn, text(p.search.sent, "mrno"), "MRN sent");
            assertThat(page.locator("body")).containsText(Pattern.compile("MRN\\s*:\\s*" + escape(p.mrn)));
            is(bills.stream().allMatch(b -> text(b, "mrno").equals(p.mrn)), "Another patient's bill is listed");
            same(bills.stream().map(b -> text(b, "tranno")).collect(Collectors.toList()), screen.billColumn("Bill No."), "Bill numbers");
            same(bills.stream().map(b -> shown(b, "netbillamount")).collect(Collectors.toList()), screen.billColumn("Net Amount"), "Net amounts");
            same(bills.stream().map(b -> shown(b, "balanceamountself")).collect(Collectors.toList()), screen.billColumn("Self Balance"), "Self balances");
            assertThat(screen.ticked()).hasCount(0);
            screen.dateRange().check();
            SelfPaymentSettlementPage.BillSearch ranged = screen.searchBills();
            same(date(TODAY), text(ranged.sent, "fromdate"), "From Date sent");
            return bills.size() + " bill(s) shown for the patient";
        });
    }

    @Test @Order(5)
    void noPatient() {
        check("Search without a patient", "Press Search and Find Patient with nothing entered", "A message is shown and nothing is searched", () -> {
            screen.expectToast(() -> screen.searchButton().click(), "Please search patient first!");
            screen.expectToast(() -> screen.findPatient().click(), "Please Enter MRN No!");
            screen.expectToast(() -> screen.mrn().press("Enter"), "Please Enter MRN No!");
            same(0, screen.billRequests, "A bill search was sent");
            return "Messages are shown and nothing is searched";
        });
    }

    @Test @Order(6)
    void dateMessages() {
        check("Date messages", "Enter bad dates and a reversed range", "Bad dates are refused; a reversed range lists nothing", () -> {
            patient(1);
            screen.dateRange().check();
            screen.setDate(screen.fromDate(), "99/99/" + TODAY.getYear());
            int before = screen.billRequests;
            screen.expectToast(() -> screen.searchButton().click(), "Invalid From Date!");
            screen.setDate(screen.fromDate(), date(TODAY));
            screen.setDate(screen.toDate(), "31/02/" + TODAY.getYear());
            screen.expectToast(() -> screen.searchButton().click(), "Invalid To Date!");
            same(before, screen.billRequests, "A search was sent with a bad date");
            screen.setDate(screen.toDate(), date(TODAY.minusDays(5)));
            screen.clearToasts();
            screen.searchButton().click();
            screen.idle();
            assertThat(screen.billRows()).hasCount(0);
            return screen.toasts().count() == 0 ? "Bad dates are refused. Note: a reversed range shows no message, only no bills" : "Bad and reversed dates are refused";
        });
    }

    @Test @Order(7)
    void emptyResults() {
        check("Unknown MRN and a period without bills", "Search an unknown MRN, then January 2000", "Nothing is listed and no error appears", () -> {
            is(!screen.find(NO_MRN).found, "A patient was returned for an unknown MRN");
            assertThat(screen.billRows()).hasCount(0);
            assertThat(screen.errorToasts()).hasCount(0);
            patient(1);
            screen.dateRange().check();
            screen.setDate(screen.fromDate(), "01/01/2000");
            screen.setDate(screen.toDate(), "02/01/2000");
            is(screen.searchBills().bills.isEmpty(), "Bills are returned for January 2000");
            screen.tab("#Payments").click();
            assertThat(screen.paymentRows()).hasCount(0);
            return "Nothing is listed and no error appears";
        });
    }

    @Test @Order(8)
    void paymentWindow() {
        check("Payment Window opens for the chosen bill and is cancelled", "Tick a bill, press Settle Bill, check the window, press Cancel",
                "The window shows the bill and amount; nothing is saved", () -> {
            Loaded p = patient(1);
            int i = firstOwing(p.search.bills);
            JsonObject bill = p.search.bills.get(i);
            screen.billTick(i).check();
            assertThat(screen.netAmount()).hasValue(money(bill));
            screen.paymentLock = true;
            try {
                pressSettle();
                Locator w = screen.paymentWindow();
                assertThat(w).isVisible();
                assertThat(w.locator(".modal-title")).containsText("Payment Window");
                screen.idle();
                assertThat(screen.paymentField("BillNo")).hasValue(text(bill, "tranno"));
                assertThat(screen.paymentField("PayableAmount")).hasValue(money(bill));
                screen.expectToast(() -> w.locator("button:visible").filter(new Locator.FilterOptions().setHasText(exactly("Add"))).first().click(),
                        "Please Select Payment Mode!");
                w.locator("button:visible").filter(new Locator.FilterOptions().setHasText(exactly("Cancel"))).first().click();
                assertThat(w).isHidden();
                screen.idle();
            } finally {
                screen.paymentLock = false;
            }
            assertThat(screen.billTick(i)).isChecked();
            is(screen.blockedWrites.isEmpty(), "The window tried to save: " + screen.blockedWrites);
            return "The window showed the bill and amount and was cancelled";
        });
    }

    @Test @Order(9)
    void settleNeeds() {
        check("Settle Bill needs a cash counter", "Tick a bill, choose no counter, press Settle Bill", "A message is shown and no window opens", () -> {
            Loaded p = patient(1);
            int i = firstOwing(p.search.bills);
            screen.pick(screen.cashCounter(), NO_COUNTER);
            screen.billTick(i).check();
            pressSettle();
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText("Please Select Cash Counter!")).first()).isVisible();
            assertThat(screen.paymentWindow()).hasCount(0);
            return "The message is shown";
        });
    }

    @Test @Order(10)
    void regTypeClears() {
        check("Changing Reg. Type clears the form", "Load a patient, tick a bill, change Reg. Type", "The patient, bills and amounts are cleared", () -> {
            String counter = selected(screen.cashCounter());
            Loaded p = patient(1);
            screen.billTick(firstOwing(p.search.bills)).check();
            screen.regType("1".equals(p.type) ? "0" : "1").check();
            assertThat(screen.mrn()).isEmpty();
            assertThat(screen.billRows()).hasCount(0);
            assertThat(screen.serviceAmount()).hasValue("0");
            assertThat(screen.netAmount()).hasValue("0");
            assertThat(chosen(screen.cashCounter())).hasText(counter);
            screen.expectToast(() -> screen.searchButton().click(), "Please Select Patient First For Outstanding Bills!");
            return "The form is cleared";
        });
    }

    @Test @Order(11)
    void oneBillAtATime() {
        check("One bill at a time and amounts follow it", "Tick, untick, then tick two bills", "Only one bill stays ticked and amounts match it", () -> {
            Loaded p = patient(1);
            List<JsonObject> bills = p.search.bills;
            int a = firstOwing(bills);
            screen.billTick(a).check();
            assertThat(screen.serviceAmount()).hasValue(money(bills.get(a)));
            assertThat(screen.netAmount()).hasValue(money(bills.get(a)));
            screen.billTick(a).uncheck();
            assertThat(screen.netAmount()).hasValue("0");
            if (bills.size() < 2) {
                screen.openFresh();
                p = patient(2);
                bills = p.search.bills;
                a = firstOwing(bills);
            }
            int b = a == 0 ? 1 : 0;
            screen.billTick(a).check();
            screen.billTick(b).check();
            assertThat(screen.billTick(a)).not().isChecked();
            assertThat(screen.ticked()).hasCount(1);
            assertThat(screen.netAmount()).hasValue(money(bills.get(b)));
            return "Only one bill stays ticked and amounts follow it";
        });
    }

    @Test @Order(12)
    void tabs() {
        check("Settle Bill only on the outstanding bills tab", "Open each tab", "Settle Bill is disabled on payments and enabled on bills", () -> {
            patient(1);
            screen.tab("#Payments").click();
            assertThat(screen.paymentsPane()).isVisible();
            same(List.of("Receipt No.", "Allocation Date", "Total Bill Amount", "Discount Amount", "Net Bill Amount", "Self Pay",
                    "Receipt Amount", "Balance Amount", "Print", "RePrint"), screen.headers(screen.paymentsTable()), "Payment columns");
            assertThat(screen.settle()).isDisabled();
            screen.tab("#BlockedInvoices").click();
            assertThat(screen.blockedPane()).isVisible();
            screen.idle();
            assertThat(screen.errorToasts()).hasCount(0);
            screen.tab("#Bills").click();
            assertThat(screen.settle()).isEnabled();
            return "Tabs and the button behave as expected";
        });
    }

    @Test @Order(13)
    void settleBeforeSearch() {
        check("Settle Bill before any search", "Press Settle Bill on a newly opened screen", "A message appears, no window and no script error", () -> {
            int before = screen.consoleErrors.size();
            screen.clearToasts();
            screen.settle().click();
            assertThat(screen.toasts().first()).isVisible();
            is(screen.consoleErrors.subList(before, screen.consoleErrors.size()).stream().noneMatch(e -> e.contains("TypeError")),
                    "Settle Bill raises a script error");
            assertThat(screen.paymentWindow()).hasCount(0);
            return norm(screen.toasts().first().innerText());
        });
    }

    @Test @Order(14)
    void closedCounter() {
        check("No payment without an open till", "Tick a bill on a closed counter and press Settle Bill", "The till message appears and no Payment Window opens", () -> {
            Loaded p = patient(1);
            screen.billTick(firstOwing(p.search.bills)).check();
            screen.pick(screen.cashCounter(), counter);
            screen.idle();
            if (!screen.counterClosed().isVisible()) throw new Blocked("the till for " + counter + " is open, so this cannot be checked");
            screen.clearToasts();
            screen.settle().click();
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText(Pattern.compile("till", Pattern.CASE_INSENSITIVE))).first()).isVisible();
            assertThat(screen.paymentWindow()).hasCount(0);
            return "Payment is refused";
        });
    }

    @Test @Order(15)
    void recoveryList() {
        check("Recovery List loads", "Open the Recovery List tab", "The list loads with its columns, filter and Refresh", () -> {
            com.microsoft.playwright.Response r = page.waitForResponse(x -> x.url().contains("/api/ccwdlocal/recovery-list"),
                    () -> screen.tab("#RecoveryListing").click());
            screen.idle();
            Locator pane = screen.form().locator("#RecoveryListing");
            assertThat(pane.locator("input[ng-model='RecoveryListFilter.text']")).isVisible();
            assertThat(pane.locator("button[ng-click='fnBW927FetchRecoveryList()']")).isVisible();
            for (String column : new String[]{"MRN No.", "Patient Name", "Write Off Amount", "Outstanding Amount", "Recovery Status"}) {
                assertThat(pane.locator("th").filter(new Locator.FilterOptions().setHasText(column)).first()).isVisible();
            }
            com.google.gson.JsonObject body = com.google.gson.JsonParser.parseString(r.text()).getAsJsonObject();
            is(body.get("success").getAsBoolean(), "The Recovery List does not load: " + text(body, "message"));
            return "The Recovery List loads";
        });
    }

    @Test @Order(16)
    void regTypeAll() {
        check("Reg. Type All finds a patient", "Find a patient who has bills with Reg. Type All", "The same patient's bills are listed", () -> {
            Loaded p = patient(1);
            screen.openFresh();
            screen.regType("3").check();
            screen.idle();
            screen.dateRange().uncheck();
            SelfPaymentSettlementPage.BillSearch all = screen.find(p.mrn);
            is(all.found, "With Reg. Type All the screen says \"Patient Not Found!\" for MRN " + p.mrn + ", which Reg. Type "
                    + ("1".equals(p.type) ? "IPD" : "OPD") + " finds");
            return "The patient is found";
        });
    }
}
