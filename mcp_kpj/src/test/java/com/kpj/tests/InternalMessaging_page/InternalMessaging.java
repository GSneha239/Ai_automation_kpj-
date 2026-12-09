package com.kpj.tests.InternalMessaging_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// The page object is also named InternalMessaging - referenced by its fully-qualified name.

/**
 * <b>Internal Messaging</b>, recorded from the dashboard 2026-12-09.
 *
 * <ol>
 *   <li>Click the <b>bell icon</b> in the top bar: Internal Messaging opens (From / To Date = today, MRN, Search, the <b>Inbox</b> and <b>Sent</b> lists).</li>
 *   <li>Click <b>+</b>: the <b>CHAT WINDOW</b> opens (Location preselected, Department, the people, MRN, the message box, Send, E-mail, Close).</li>
 *   <li>Department <b>3RD FLOOR STORE</b>: its people are listed. Tick one (recorded: the second, Employee 1300).</li>
 *   <li>Type a message and click the <b>send arrow</b> &rarr; the toast "Message sent Successfully." (checked, with a picture taken while it is on screen).</li>
 *   <li><b>Close</b> the chat window.</li>
 *   <li>Added check: the message is in the <b>Sent</b> list - to that person, today, with the text typed - and the list has one more item.</li>
 * </ol>
 *
 * <p>&#9888; Every run SENDS a real message (to the person ticked) and adds one line to the Sent list. The text is new each run (it ends with a time stamp).</p>
 *
 * <p>Options: {@code -Dim.department=} (3RD FLOOR STORE), {@code -Dim.to=} (Employee 1300; when not listed the second person is ticked, as recorded), {@code -Dim.message=} (text; a time stamp is added).</p>
 */
public class InternalMessaging extends DevHisBase {

    private static final String DEPARTMENT = "3RD FLOOR STORE";
    private static final String RECIPIENT = "Employee 1300";
    private static final String SUCCESS = "message\\s*sent\\s*success";
    private static final String[] INBOX = {"Select", "Location", "From", "Date", "Message", "Patient Name", "Read", "View", "Forward", "File", "Replied"};
    private static final String[] SENT = {"Select", "Location", "To", "Date", "Message", "Patient Name", "Read", "View", "File"};
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter LISTED = DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.ENGLISH);

    public InternalMessaging() { super("InternalMessaging"); }

    public static void main(String[] args) {
        InternalMessaging t = new InternalMessaging();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Internal Messaging", "Bell icon > Internal Messaging",
                "&#9888; SENDS a real message to the person ticked and adds it to the Sent list. Checks the success toast and the Sent list.");

        final String department = System.getProperty("im.department", DEPARTMENT);
        final String wantedTo = System.getProperty("im.to", RECIPIENT);
        final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy-HHmmss"));
        final String text = System.getProperty("im.message", "Kindly confirm that the 3rd floor store stock count is updated.") + " Ref " + stamp;

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", "Sign in as " + USER, "Authenticated; Patient Dashboard", "Logged in as " + USER, "PASS");

        com.kpj.pages.InternalMessaging_page.InternalMessaging im = new com.kpj.pages.InternalMessaging_page.InternalMessaging(page);

        // 1) the bell icon
        boolean opened = im.openViaBell();
        String badge = im.bellBefore;
        String from = im.fromDate(), to = im.toDate();
        List<String> inboxCols = im.inboxColumns(), sentCols = im.sentColumns();
        List<String> missing = new java.util.ArrayList<>();
        for (String c : INBOX) if (!inboxCols.contains(c)) missing.add("Inbox " + c);
        for (String c : SENT) if (!sentCols.contains(c)) missing.add("Sent " + c);
        boolean today = from.equals(LocalDate.now().format(DMY)) && to.equals(LocalDate.now().format(DMY));
        boolean screen = opened && im.hasFilters() && !from.isEmpty() && !to.isEmpty() && missing.isEmpty();
        int sentBefore = im.total("grid2"), inboxBefore = im.total("grid1");
        step(page, "Click the bell icon", "Click the bell icon in the top bar" + (badge.isEmpty() ? "" : " (it shows " + badge + ")"), "Internal Messaging opens with the date filter, Search and the Inbox and Sent lists",
                !opened ? "The screen did not open (" + page.url() + "). " + im.lastProblem
                        : screen ? "Internal Messaging opened: From " + from + " To " + to + (today ? " (today)" : " (NOT today)") + "; Inbox " + inboxBefore + " item(s), Sent " + sentBefore + " item(s); Inbox columns " + inboxCols + ", Sent columns " + sentCols
                                 : "Opened but not complete. Missing: " + missing + (im.hasFilters() ? "" : "; no MRN filter / Search"), screen ? "PASS" : "FAIL");
        if (!screen) { addSummary("Result", "FAILED - Internal Messaging did not open"); return; }

        // 2) the + button: the chat window
        boolean chat = im.openChat();
        Map<String, String> d = im.chatDetails();
        boolean offered = chat && !d.getOrDefault("location", "").isEmpty() && !d.getOrDefault("location", "").startsWith("--") && Integer.parseInt(d.getOrDefault("departments", "0")) > 0
                && "yes".equals(d.get("search")) && "yes".equals(d.get("mrn")) && "yes".equals(d.get("box")) && "yes".equals(d.get("send")) && "yes".equals(d.get("close"));
        step(page, "Click + (new message)", "Click the + button (openchatwindow)", "The CHAT WINDOW opens with Location, Department, the people, MRN, the message box, Send and Close",
                !chat ? "The chat window did not open. " + im.lastProblem
                      : (offered ? "CHAT WINDOW opened: Location \"" + d.get("location") + "\" preselected, " + d.get("departments") + " departments, a people search, MRN, the message box, Send, E-mail, file attachment and Close"
                                 : "Opened but incomplete: " + d), offered ? "PASS" : "FAIL");
        if (!offered) { addSummary("Result", "FAILED - the chat window is not complete"); return; }

        // 3) Department, the people
        String shown = im.pickDepartment(department);
        List<String> people = im.people();
        boolean listed = shown.equalsIgnoreCase(department) && !people.isEmpty();
        step(page, "Select the Department", "Pick \"" + department + "\" in Department (SearchDoctorByDepartment)", "The people of the department are listed",
                listed ? "Department shows \"" + shown + "\"; " + people.size() + " people listed" : "Department shows \"" + shown + "\"; " + people.size() + " people. " + im.lastProblem, listed ? "PASS" : "FAIL");
        if (people.isEmpty()) { addSummary("Result", "FAILED - nobody to send to"); return; }

        // 4) tick a person
        String ticked = im.tickPerson(wantedTo, 2);
        List<String> nowTicked = im.tickedPeople();
        String who = ticked.contains("|") ? ticked.substring(ticked.indexOf('|') + 1) : "";
        boolean one = !who.isEmpty() && nowTicked.size() == 1 && nowTicked.get(0).equalsIgnoreCase(who);
        step(page, "Select a recipient", "Tick the box of \"" + wantedTo + "\" (the second person, as recorded)", "Exactly that person is ticked",
                one ? "Ticked \"" + who + "\" (row " + ticked.substring(0, ticked.indexOf('|')) + " of " + people.size() + ")" + (who.equalsIgnoreCase(wantedTo) ? "" : " - \"" + wantedTo + "\" is not in this list, so the recorded position was used")
                    : "Ticked now: " + nowTicked + ". " + im.lastProblem, one ? "PASS" : "FAIL");
        if (!one) { addSummary("Result", "FAILED - no recipient ticked"); return; }

        // 5) the message
        String typed = im.typeMessage(text);
        boolean same = typed.equals(text);
        step(page, "Type the message", "Click the message box and type the message", "The message box holds the text",
                same ? "The box holds: \"" + typed + "\"" : "The box holds \"" + typed + "\" instead of \"" + text + "\". " + im.lastProblem, same ? "PASS" : "FAIL");
        if (!same) { addSummary("Result", "FAILED - the message was not typed"); return; }

        // 6) Send and the success toast
        String toast = im.send();
        boolean success = Pattern.compile(SUCCESS, Pattern.CASE_INSENSITIVE).matcher(toast).find() && !toast.toLowerCase().contains("undefined");
        evidence(im.toastShot, "Click Send and verify the success message", "Click the send arrow (sendmsg)", "\"Message sent Successfully.\"",
                toast.isEmpty() ? "FAILS: no message appeared within 15 s. " + im.lastProblem
                        : success ? "The message appeared: \"" + toast + "\"" + (im.toastOnScreen ? " (visible in the screenshot)" : " (read from the screen)")
                                  : "FAILS: the screen said \"" + im.lastAllToasts + "\"", success ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);
        if (!success) { addSummary("Result", "FAILED - no success message"); return; }

        // 7) the window after the send
        String left = im.message();
        List<String> stillTicked = im.tickedPeople();
        String bubble = im.sentBubble(stamp);
        boolean bubbled = !bubble.isEmpty() && bubble.contains(who);
        step(page, "Check the chat window after sending", "Look at the conversation, the message box and the ticked people", "The message shows in the chat (from you to the person), the message box is empty and nobody stays ticked",
                (bubbled ? "The chat shows the message (\"" + bubble.replaceAll("\\s+", " ") + "\")" : "The chat does NOT show the sent message" + (bubble.isEmpty() ? "" : " to " + who + " (\"" + bubble + "\")"))
                        + "; message box: " + (left.isEmpty() ? "empty" : "still holds \"" + left + "\"") + "; ticked people: " + stillTicked.size(),
                bubbled && left.isEmpty() && stillTicked.isEmpty() ? "PASS" : "FAIL");

        // 8) Close
        boolean closed = im.closeChat();
        step(page, "Click Close", "Click Close (closechatwindow)", "The chat window closes and Internal Messaging is shown", closed ? "The chat window closed; the screen is " + page.url() : "The chat window is still open. " + im.lastProblem, closed ? "PASS" : "FAIL");
        if (!closed) { addSummary("Result", "FAILED - the chat window did not close"); return; }

        // 9) the message is in the Sent list
        boolean refreshed = false;
        List<Map<String, String>> rows = im.sentRows();
        Map<String, String> mine = find(rows, stamp);
        if (mine == null) { im.search(); refreshed = true; rows = im.sentRows(); mine = find(rows, stamp); }
        int sentAfter = im.total("grid2");
        boolean inList = mine != null;
        boolean toRight = inList && mine.getOrDefault("To", "").equalsIgnoreCase(who);
        boolean recent = false;
        if (inList) try {
            LocalDateTime sent = LocalDateTime.parse(mine.getOrDefault("Date", ""), LISTED);
            recent = !sent.isBefore(LocalDateTime.now().minusMinutes(10)) && !sent.isAfter(LocalDateTime.now().plusMinutes(2));
        } catch (Exception ignore) { }
        boolean counted = sentBefore >= 0 && sentAfter == sentBefore + 1;
        step(page, "Verify the message in the Sent list", "Look for the new message in the Sent list" + (refreshed ? " (after clicking Search)" : ""), "The Sent list holds the message to \"" + who + "\", sent just now, and has one more item",
                !inList ? "The message is NOT in the Sent list (" + rows.size() + " row(s) shown, " + sentAfter + " item(s))"
                        : "Found: To \"" + mine.get("To") + "\", " + mine.get("Date") + ", Location \"" + mine.get("Location") + "\"; Sent list " + sentBefore + " -> " + sentAfter + " item(s)"
                          + (refreshed ? " (the list showed it only after Search)" : " (shown without Search)") + (toRight ? "" : "; the recipient is NOT " + who) + (recent ? "" : "; the time is not just now"),
                inList && toRight && recent && counted ? "PASS" : "FAIL");

        if (!badge.isEmpty() && !badge.equals("0") && inboxBefore == 0)
            addSummary("Note", "The bell icon showed " + badge + " but the Inbox listed 0 items when it opened (its date filter is today only)");
        addSummary("Sent to", who + " (department " + shown + ")");
        addSummary("Message", text);
        addSummary("Result", success && inList && toRight && recent && counted ? "Sent, the success message appeared and the message is in the Sent list" : "See the failed step(s)");
    }

    private static Map<String, String> find(List<Map<String, String>> rows, String stamp) {
        for (Map<String, String> r : rows) if (r.getOrDefault("Message", "").contains(stamp)) return r;
        return null;
    }

    /** A step with the given picture; when none could be taken the report takes its own. */
    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(page, name, desc, expected, actual, status);
    }
}
