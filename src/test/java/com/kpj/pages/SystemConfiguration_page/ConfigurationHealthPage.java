package com.kpj.pages.SystemConfiguration_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import java.util.List;
import java.util.Map;

/**
 * System Configuration &gt; Configuration Health ({@code #/ConfigurationHealth}).
 * The screen only reads the setup: it has no form, Save or Delete, so this page object has no write action.
 */
public class ConfigurationHealthPage extends BasePage {

    public static final String ROUTE = "#/ConfigurationHealth";
    private static final String ROOT = ".chp";

    public ConfigurationHealthPage(Page page) { super(page); }

    // ---- navigation ------------------------------------------------------

    public boolean navigateViaMenu() {
        for (int attempt = 0; attempt < 3 && !onScreen(); attempt++) {
            try {
                page.waitForFunction("() => [...document.querySelectorAll('a')].some(a=>/^\\s*system\\s*configuration\\s*$/i.test(a.textContent||'') && a.offsetParent!==null)",
                        null, new Page.WaitForFunctionOptions().setTimeout(15000));
            } catch (Exception ignore) { }
            page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>/^\\s*system\\s*configuration\\s*$/i.test(x.textContent||'') && x.offsetParent!==null); if(a) a.click(); }");
            waitForAngular(1200);
            Locator link = page.locator("a[href='" + ROUTE + "']").first();
            try { link.click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.querySelector(\"a[href='#/ConfigurationHealth']\"); if(a) a.click(); }"); }
            waitForLoaded(30000);
        }
        return onScreen();
    }

    public boolean onScreen() {
        return page.url().contains("ConfigurationHealth") && page.locator(ROOT).count() > 0;
    }

    /** True once the checks have finished (result time shown or error shown, and Re-check enabled again). */
    public boolean waitForLoaded(int timeoutMs) {
        try {
            page.waitForFunction("() => { const b=document.querySelector('.chp-recheck'); return !!b && !b.disabled"
                    + " && !!document.querySelector('.chp-when, .chp-msg-err'); }", null,
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs));
            waitForAngular(500);
            return true;
        } catch (Exception e) { return false; }
    }

    // ---- reading ---------------------------------------------------------

    private String text(String selector) {
        Locator l = page.locator(selector).first();
        return l.count() == 0 || !l.isVisible() ? "" : l.innerText().replaceAll("\\s+", " ").trim();
    }

    public String heading()      { return text("#mainHeader"); }
    public String panelTitle()   { return text(".chp-head > span"); }
    public String lastChecked()  { return text(".chp-when"); }
    public String errorMessage() { return text(".chp-msg-err"); }
    public String okMessage()    { return text(".chp-msg-ok"); }

    public int tile(String css) {
        String t = text(".chp-t-" + css + " b");
        return t.matches("\\d+") ? Integer.parseInt(t) : -1;
    }

    /** Names of screen parts that should be present but are not visible. */
    public String missingParts() {
        String[][] parts = {{"Re-check button", ".chp-recheck"}, {"Errors count", ".chp-t-error"}, {"Warnings count", ".chp-t-warn"},
                {"Passed count", ".chp-t-pass"}, {"Checked on screen count", ".chp-t-screen"}, {"Group by buttons", ".chp-tools .btn-group"},
                {"Show passed checkbox", ".chp-chk input"}};
        StringBuilder sb = new StringBuilder();
        for (String[] p : parts) if (!page.locator(p[1]).first().isVisible()) sb.append(p[0]).append("; ");
        return sb.toString();
    }

    /** Anything on the screen that could enter, save or delete data (expected: none). */
    @SuppressWarnings("unchecked")
    public List<String> editControls() {
        return (List<String>) page.evaluate("() => [...document.querySelectorAll('.chp input, .chp select, .chp textarea, .chp button, .chp a')]"
                + ".filter(e => e.type==='checkbox' ? !e.closest('.chp-chk')"
                + "   : /^(INPUT|SELECT|TEXTAREA)$/.test(e.tagName) || /\\b(save|add|new|create|insert|update|edit|delete|remove|submit)\\b/i.test(e.innerText||''))"
                + ".map(e => e.tagName + ' ' + (e.innerText || e.type || '').trim())");
    }

    /** Groups on screen: name, badge, open (Boolean), rows [{status,title,rule,href}]. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> groups() {
        return (List<Map<String, Object>>) page.evaluate("() => { const n=e=>e?e.textContent.replace(/\\s+/g,' ').trim():'';"
                + " return [...document.querySelectorAll('.chp-grp')].map(g=>({ name:n(g.querySelector('.chp-grp-name')), badge:n(g.querySelector('.chp-badge')),"
                + "  open: g.querySelector('.chp-grp-head').getAttribute('aria-expanded')==='true',"
                + "  rows:[...g.querySelectorAll('.chp-list > li')].filter(l=>l.offsetParent!==null).map(l=>({ status:n(l.querySelector('.chp-st')),"
                + "    title:n(l.querySelector('.chp-body b')), rule:n(l.querySelector('.chp-no')).replace(/^Rule\\s*/,''),"
                + "    href:(l.querySelector('.chp-meta a')||{getAttribute:()=>''}).getAttribute('href')||'' })) })); }");
    }

    // ---- actions (view only) ----------------------------------------------

    public void groupBy(boolean affectedScreen) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(affectedScreen ? "Affected screen" : "Configuration area")).click();
        waitForAngular(500);
    }

    public void showPassed(boolean on) {
        page.locator(".chp-chk input").setChecked(on);
        waitForAngular(500);
    }

    public void expandAll()   { link("Expand all"); }
    public void collapseAll() { link("Collapse all"); }

    private void link(String label) {
        page.locator(".chp-tools a", new Page.LocatorOptions().setHasText(label)).click();
        waitForAngular(500);
    }

    public void toggleGroup(int index) {
        page.locator(".chp-grp-head").nth(index).click();
        waitForAngular(400);
    }

    public void clickRecheck() { page.locator(".chp-recheck").click(); }

    public boolean recheckBusy() {
        return page.locator(".chp-recheck").isDisabled() && page.locator(".chp-recheck i.fa-spin").count() > 0;
    }

    /** Clicks a "How to fix" link and returns the help tab it opens. */
    public Page openHelp(String href) {
        return page.waitForPopup(() -> page.locator(".chp-meta a[href='" + href + "']").first().click());
    }
}
