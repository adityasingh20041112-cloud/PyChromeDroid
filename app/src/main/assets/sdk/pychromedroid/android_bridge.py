"""
Android Bridge - Communication between Python scripts and the Android app.
"""
import requests
import json
import time
from typing import Optional, Dict, Any


BRIDGE_URL = "http://127.0.0.1:8765"
_TIMEOUT = 5


def _post(endpoint: str, payload: Dict[str, Any] = None, timeout: int = None) -> Optional[Dict]:
    """Internal POST helper."""
    try:
        resp = requests.post(
            f"{BRIDGE_URL}{endpoint}",
            json=payload or {},
            timeout=timeout or _TIMEOUT
        )
        if resp.status_code == 200:
            return resp.json()
    except requests.exceptions.RequestException as e:
        print(f"[BRIDGE] POST {endpoint} failed: {e}", flush=True)
    return None


def _get(endpoint: str, timeout: int = None) -> Optional[Dict]:
    """Internal GET helper."""
    try:
        resp = requests.get(
            f"{BRIDGE_URL}{endpoint}",
            timeout=timeout or _TIMEOUT
        )
        if resp.status_code == 200:
            return resp.json()
    except requests.exceptions.RequestException as e:
        print(f"[BRIDGE] GET {endpoint} failed: {e}", flush=True)
    return None


def app_log(message: str, level: str = "info"):
    """Send log message to Android UI console."""
    print(message, flush=True)
    _post("/log", {"message": message, "level": level})


def pause_for_user(reason: str = "Manual action required", timeout: int = 0):
    """
    Pause script execution and wait for user to tap 'Resume' in the Android app.
    
    Args:
        reason: Message shown to user explaining why script paused
        timeout: Optional timeout in seconds (0 = wait forever)
    """
    app_log(f"[PAUSED] {reason}", "warning")
    payload = {"reason": reason}
    if timeout > 0:
        payload["timeout"] = timeout
    
    result = _post("/pause", payload, timeout=timeout if timeout > 0 else None)
    
    if result and result.get("resumed"):
        app_log("[RESUMED] Continuing workflow...", "info")
    elif result is None and timeout > 0:
        app_log(f"[TIMEOUT] Resumed after {timeout}s timeout", "warning")
    else:
        app_log("[RESUMED] Continuing...", "info")


def ask_user(question: str, options: list = None, default: str = None) -> str:
    """
    Ask user a question and wait for response.
    Note: Requires Android UI support for input dialogs.
    """
    payload = {"question": question}
    if options:
        payload["options"] = options
    if default:
        payload["default"] = default
    
    result = _post("/ask", payload, timeout=300)  # 5 min timeout for user input
    if result and "answer" in result:
        return result["answer"]
    return default or ""


def notify_user(title: str, message: str, level: str = "info"):
    """Show notification toast in Android app."""
    _post("/notify", {"title": title, "message": message, "level": level})


def get_bridge_status() -> bool:
    """Check if bridge server is reachable."""
    result = _get("/status")
    return result is not None and result.get("status") == "running"


def save_state(key: str, value: Any) -> bool:
    """Save persistent state in Android app."""
    result = _post("/state/save", {"key": key, "value": value})
    return result is not None and result.get("ok", False)


def load_state(key: str, default: Any = None) -> Any:
    """Load persistent state from Android app."""
    result = _post("/state/load", {"key": key})
    if result and "value" in result:
        return result["value"]
    return default


# Convenience aliases
log = app_log
pause = pause_for_user
ask = ask_user
notify = notify_user
