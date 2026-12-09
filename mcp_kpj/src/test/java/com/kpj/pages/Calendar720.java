package com.kpj.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Picks a date in devhis's angularjs-datepicker (720kb) the way a user does: click the date box, move with the calendar's
 * Prev / Next arrows to the month, click the day.
 *
 * <p>Why not type: the {@code .txtDate} boxes have keydown / paste / drop handlers that block typed dates (live check
 * 09/12/2026 - typed key presses leave the default date in place, so a save sends today's date). The calendar lives inside the
 * box's {@code .datepicker} wrapper: header {@code ._720kb-datepicker-calendar-month} ("December 2026"), arrows
 * {@code a[ng-click='prevMonth()']} / {@code a[ng-click='nextMonth()']}, this month's days {@code a[ng-repeat='item in days']}
 * ({@code ._720kb-datepicker-disabled} when outside the allowed range).</p>
 */
public final class Calendar720 {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEADER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private Calendar720() { }

    /** Picks {@code ddMMyyyy} in the calendar of the date box {@code input}; returns the value the box shows afterwards. */
    public static String pick(Page page, Locator input, String ddMMyyyy) {
        return pick(page, input, LocalDate.parse(ddMMyyyy, DMY));
    }

    public static String pick(Page page, Locator input, LocalDate date) {
        Locator box = input.first();
        Locator wrap = box.locator("xpath=ancestor::div[contains(concat(' ', normalize-space(@class), ' '), ' datepicker ')][1]");
        Locator cal = wrap.locator("._720kb-datepicker-calendar").first();
        try {
            box.click(new Locator.ClickOptions().setTimeout(10000));
            page.waitForTimeout(400);
            if (!cal.isVisible()) { box.click(new Locator.ClickOptions().setTimeout(10000)); page.waitForTimeout(400); }
            YearMonth want = YearMonth.from(date);
            for (int i = 0; i < 60; i++) {
                YearMonth shown = shownMonth(cal);
                if (shown == null || shown.equals(want)) break;
                String arrow = shown.isAfter(want) ? "prevMonth()" : "nextMonth()";
                cal.locator("a[ng-click='" + arrow + "']").first().click(new Locator.ClickOptions().setTimeout(5000));
                page.waitForTimeout(150);
            }
            String day = String.valueOf(date.getDayOfMonth());
            Locator days = cal.locator("a[ng-repeat='item in days']:not(._720kb-datepicker-disabled)");
            int n = days.count();
            for (int i = 0; i < n; i++) {
                Locator d = days.nth(i);
                if (day.equals(d.innerText().trim())) { d.click(new Locator.ClickOptions().setTimeout(5000)); break; }
            }
            page.waitForTimeout(500);
        } catch (Exception e) {
            System.out.println("Calendar720.pick " + date.format(DMY) + ": " + String.valueOf(e.getMessage()).split("\n")[0]);
        }
        try { return box.inputValue(); } catch (Exception e) { return ""; }
    }

    private static YearMonth shownMonth(Locator cal) {
        try {
            String t = cal.locator("._720kb-datepicker-calendar-month").first().innerText().replace(' ', ' ').replaceAll("\\s+", " ").trim();
            return YearMonth.parse(t, HEADER);
        } catch (Exception e) {
            return null;
        }
    }
}
