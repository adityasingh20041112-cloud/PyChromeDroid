"""
Demo Workflow - Example automation script for PyChromeDroid.
This script demonstrates the full capability of browser automation + decision workflows.
"""

from pychromedroid.browser import AppBrowser
from pychromedroid.android_bridge import app_log, pause_for_user, notify_user
from pychromedroid.workflow import retry, wait_for_selector, branch, WorkflowState


def main():
    app_log("=" * 50)
    app_log("PyChromeDroid Demo Workflow Started")
    app_log("=" * 50)

    with AppBrowser() as browser:
        page = browser.page
        
        # Step 1: Navigate to test page
        app_log("Step 1: Navigating to example.com...")
        browser.goto("https://example.com")
        app_log(f"Page title: {browser.title}")

        # Step 2: Check if we need to handle a login/decision point
        # This demonstrates the decision workflow capability
        if page.locator("#login-required").count() > 0:
            app_log("Login required detected - pausing for user action")
            pause_for_user("Please log in inside the in-app browser window, then tap Resume in the app.")
        
        # Step 3: Extract data and make decisions
        app_log("Step 3: Analyzing page content...")
        heading = browser.get_text("h1")
        app_log(f"Main heading: {heading}")

        # Decision branch based on page content
        if "Example Domain" in heading:
            app_log("Detected Example Domain - running standard workflow")
            run_standard_workflow(browser)
        else:
            app_log("Unknown page type - running fallback workflow")
            run_fallback_workflow(browser)

        # Step 4: Demonstrate state persistence
        app_log("Step 4: Saving workflow state...")
        from pychromedroid.android_bridge import save_state, load_state
        save_state("last_run", {"timestamp": timestamp(), "page": browser.url})
        saved = load_state("last_run")
        app_log(f"Saved state: {saved}")

        app_log("=" * 50)
        app_log("Demo Workflow Completed Successfully!")
        app_log("=" * 50)


def run_standard_workflow(browser: AppBrowser):
    """Standard workflow for Example Domain."""
    app_log("Running standard workflow...")
    
    # Click the "More information..." link if it exists
    if browser.is_visible("a[href='https://www.iana.org/domains/example']"):
        retry(lambda: browser.click("a[href='https://www.iana.org/domains/example']"))
        app_log("Clicked 'More information' link")
        
        # Wait for navigation
        wait_for_selector(browser, "h1", timeout=10)
        app_log(f"New page title: {browser.title}")
    else:
        app_log("Link not found, skipping click")


def run_fallback_workflow(browser: AppBrowser):
    """Fallback workflow for unknown pages."""
    app_log("Running fallback workflow...")
    app_log(f"Current URL: {browser.url}")
    app_log("Taking screenshot...")
    browser.screenshot("/root/scripts/fallback_screenshot.png")
    app_log("Screenshot saved")


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        from pychromedroid.android_bridge import app_log
        app_log(f"[ERROR] Workflow failed: {e}", "error")
        raise
