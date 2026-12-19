"""
PyChromeDroid Python SDK
Provides browser automation via CDP/Playwright and Android bridge communication.
"""

from .browser import AppBrowser
from .android_bridge import app_log, pause_for_user
from .workflow import retry

__all__ = ["AppBrowser", "app_log", "pause_for_user", "retry"]
__version__ = "1.0.0"
