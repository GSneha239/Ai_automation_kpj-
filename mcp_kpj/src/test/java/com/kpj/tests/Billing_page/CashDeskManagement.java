package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.CashDeskManagementPage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static com.kpj.pages.Billing_page.PortedBillingScreen.*;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Test cases taken from the live Till screens. The lifecycle test needs -Dcashdesk.write=true; it opens and closes a
 * real till with an RM1 float. It does not verify the closing, so a second run is BLOCKED until someone verifies it.
 */
public class CashDeskManagement extends PortedBillingTestBase<CashDeskManagementPage> {

    public CashDeskManagement() { super("Billing_Cash_Desk_Management", "Billing > Cash Desk Management"); }

    @Override protected CashDeskManagementPage createScreen(Page page) { return new CashDeskManagementPage(page); }
    @Override protected String reportNote() { return "Till opening, closing and history. Opens and closes a real test till; does not verify it."; }
    @Override protected String dataSummary() { return "till with an RM1 float, remarks AUTO-TEST"; }
    @Override protected String readOnlyNote() { return "Only Open Till and Close Till may save"; }
    @Override protected void afterCheck() { screen.writesAllowed = false; }

    private final String counter = System.getProperty("cashdesk.counter", "ACCIDENT AND EMERGENCY");
    private final String shift = System.getProperty("cashdesk.shift", "BOTH SHIFT (07:00 - 19:00)");

    private void needNewTill() {
        if (!screen.canOpenTill()) {
            throw new Blocked("this user cannot open a new till: a till is already open, or a closing is waiting for verification");
        }
    }

    @Test @Order(1)
    void screenLoads() {
        check("Till screens load", "Open Cash Desk Management", "Three tabs, the till details, float table and buttons are shown", () -> {
            for (String tab : new String[]{"Till Opening", "Till Closing", "Till History"}) {
                assertThat(screen.text(tab)).isVisible();
            }
            for (String label : new String[]{"Hospital", "Cash Counter", "Cash Desk User", "Business Date", "Shift", "Till Status",
                    "Opening Date & Time", "Opening Float Amount", "Remarks", "Opened By"}) {
                assertThat(screen.label(label)).isVisible();
            }
            assertThat(screen.button("Open Till")).isVisible();
            assertThat(screen.button("Clear")).isVisible();
            return "All fields and buttons are shown";
        });
    }

    @Test @Order(2)
    void denominationLabels() {
        check("Each denomination is listed once", "Read the Denomination column", "No denomination appears twice", () -> {
            List<String> all = screen.denominations();
            is(!all.isEmpty(), "No denominations are listed");
            same(all.stream().distinct().count(), (long) all.size(), "A denomination is listed twice: " + all);
            return all.toString();
        });
    }

    @Test @Order(3)
    void openValidations() {
        check("Open Till asks for counter, shift and float", "Press Open Till after each choice", "A message asks for the missing value", () -> {
            needNewTill();
            screen.expectToast(() -> screen.button("Open Till").click(), "Please select Cash Counter!");
            screen.pickFrom(screen.dropdown("Cash Counter"), counter);
            screen.expectToast(() -> screen.button("Open Till").click(), "Please select Shift!");
            screen.pickFrom(screen.dropdown("Shift"), shift);
            screen.clearToasts();
            screen.button("Open Till").click();
            assertThat(screen.toasts().filter(new Locator.FilterOptions().setHasText("Please enter the opening float")).first()).isVisible();
            return "All three messages are shown";
        });
    }

    @Test @Order(4)
    void floatTotal() {
        check("Opening float is totalled from quantities", "Enter quantities, then press Clear", "The total follows the quantities and Clear resets it", () -> {
            needNewTill();
            screen.quantity("RM1").fill("3");
            screen.quantity("RM5").fill("2");
            assertThat(screen.totalRow("Total Opening Float")).hasText(Pattern.compile("^\\s*13\\.00\\s*$"));
            assertThat(screen.box("Opening Float Amount")).hasValue("13.00");
            screen.button("Clear").click();
            assertThat(screen.totalRow("Total Opening Float")).hasText(Pattern.compile("^\\s*0\\.00\\s*$"));
            return "Total 13.00, then cleared";
        });
    }

    @Test @Order(5)
    void openAndCloseTill() {
        check("Open a till, then close it", "Open with RM1, check Till Closing, count RM1 and close", "The till opens, then closes as Balanced, waiting for verification", () -> {
            if (!"true".equalsIgnoreCase(System.getProperty("cashdesk.write"))) throw new Blocked("saving is off; run with -Dcashdesk.write=true");
            needNewTill();
            screen.pickFrom(screen.dropdown("Cash Counter"), counter);
            screen.pickFrom(screen.dropdown("Shift"), shift);
            screen.quantity("RM1").fill("1");
            screen.remarks().fill("AUTO-TEST till");
            screen.openTill();
            assertThat(screen.box("Till Reference No")).hasValue(Pattern.compile("^TILL-\\d{8}-\\d+$"));
            String reference = screen.box("Till Reference No").inputValue();
            addSummary("Till used", reference);

            screen.tab("Till Closing");
            assertThat(screen.box("Expected Cash")).hasValue("1.00");
            screen.expectToast(() -> screen.button("Close Till").click(), "Closing Remarks are mandatory when the till is Short!");
            screen.quantity("RM1").fill("1");
            assertThat(screen.box("Difference")).hasValue("0.00");
            assertThat(screen.text("Balanced")).isVisible();
            screen.remarks().fill("AUTO-TEST close");
            screen.closeTill(false);
            assertThat(screen.button("Close Till")).isVisible();
            screen.closeTill(true);
            assertThat(screen.text("Pending Verification")).isVisible();
            assertThat(page.locator("tr:visible").filter(new Locator.FilterOptions().setHasText(reference)).first()).containsText("Balanced");
            return reference + " opened and closed, waiting for verification";
        });
    }

    @Test @Order(6)
    void pendingBlocksNewTill() {
        check("A closing waiting for verification blocks a new till", "Look at Till Opening", "A warning says to complete verification first", () -> {
            Locator warning = screen.text("is pending verification. Please complete verification before opening a new till.");
            if (!warning.isVisible()) throw new Blocked("no closing is waiting for verification");
            assertThat(screen.text("Pending Verification")).isVisible();
            return norm(warning.innerText());
        });
    }

    @Test @Order(7)
    void history() {
        check("Till History search", "Open Till History and press Search", "The list has all columns and shows verified closings or says there are none", () -> {
            screen.tab("Till History");
            for (String label : new String[]{"From Date", "To Date", "Cash Counter", "Cash Desk User", "Shift", "Reconciliation Status"}) {
                assertThat(screen.label(label)).isVisible();
            }
            screen.button("Search").click();
            screen.idle();
            for (String column : new String[]{"Till Reference No", "Business Date", "Opening Float", "Expected Cash", "Actual Cash",
                    "Difference", "Status", "Verified By"}) {
                assertThat(page.locator("th:visible").filter(new Locator.FilterOptions().setHasText(column)).first()).isVisible();
            }
            assertThat(screen.button("Export to Excel")).isVisible();
            assertThat(screen.errorToasts()).hasCount(0);
            return "Search and columns work";
        });
    }
}
