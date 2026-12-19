"""
Browser automation wrapper using Playwright CDP connection.
"""
from playwright.sync_api import sync_playwright, Browser, BrowserContext, Page
from typing import Optional, List


class AppBrowser:
    """High-level browser automation for the in-app Chromium instance."""
    
    def __init__(self, cdp_url: str = "http://127.0.0.1:9222"):
        self.cdp_url = cdp_url
        self._playwright = None
        self.browser: Optional[Browser] = None
        self.context: Optional[BrowserContext] = None
        self.page: Optional[Page] = None

    def __enter__(self):
        self._playwright = sync_playwright().start()
        self.browser = self._playwright.chromium.connect_over_cdp(self.cdp_url)
        
        # Use existing context or create new one
        if self.browser.contexts:
            self.context = self.browser.contexts[0]
        else:
            self.context = self.browser.new_context(
                viewport={"width": 1080, "height": 1920}
            )
        
        # Use existing page or create new one
        if self.context.pages:
            self.page = self.context.pages[0]
        else:
            self.page = self.context.new_page()
            
        return self

    def __exit__(self, exc_type, exc_val, exc_tb):
        if self._playwright:
            self._playwright.stop()

    def goto(self, url: str, wait_until: str = "domcontentloaded", timeout: int = 30000):
        """Navigate to URL."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        self.page.goto(url, wait_until=wait_until, timeout=timeout)

    def click(self, selector: str, timeout: int = 5000):
        """Click element."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        self.page.click(selector, timeout=timeout)

    def fill(self, selector: str, value: str, timeout: int = 5000):
        """Fill input field."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        self.page.fill(selector, value, timeout=timeout)

    def wait_for_selector(self, selector: str, timeout: int = 10000, state: str = "visible"):
        """Wait for element to appear."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        self.page.wait_for_selector(selector, timeout=timeout, state=state)

    def is_visible(self, selector: str) -> bool:
        """Check if element is visible."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.locator(selector).is_visible()

    def get_text(self, selector: str) -> str:
        """Get text content of element."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.locator(selector).inner_text()

    def get_attribute(self, selector: str, attr: str) -> str:
        """Get attribute of element."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.locator(selector).get_attribute(attr)

    def evaluate(self, script: str):
        """Evaluate JavaScript in page context."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.evaluate(script)

    def screenshot(self, path: str = None, full_page: bool = False):
        """Take screenshot."""
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.screenshot(path=path, full_page=full_page)

    @property
    def title(self) -> str:
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.title()

    @property
    def url(self) -> str:
        if not self.page:
            raise RuntimeError("Browser not connected")
        return self.page.url

    def new_page(self) -> Page:
        """Create new tab/page."""
        if not self.context:
            raise RuntimeError("Browser not connected")
        return self.context.new_page()

    def close_page(self, page: Page = None):
        """Close page (current or specified)."""
        target = page or self.page
        if target:
            target.close()

    def get_all_pages(self) -> List[Page]:
        """Get all open pages."""
        if not self.context:
            return []
        return self.context.pages

    def switch_to_page(self, index: int):
        """Switch to page by index."""
        pages = self.get_all_pages()
        if 0 <= index < len(pages):
            self.page = pages[index]
        else:
            raise IndexError(f"Page index {index} out of range (0-{len(pages)-1})")


def quick_connect(cdp_url: str = "http://127.0.0.1:9222") -> AppBrowser:
    """Quick connection helper."""
    return AppBrowser(cdp_url)
