"""
Workflow utilities for decision trees, retries, and state management.
"""
import time
import random
from typing import Callable, Any, Optional, List, Dict
from functools import wraps


def retry(
    fn: Callable,
    attempts: int = 3,
    delay: float = 1.5,
    backoff: float = 2.0,
    exceptions: tuple = (Exception,),
    on_retry: Callable[[Exception, int], None] = None
) -> Any:
    """
    Execute function with retry logic.
    
    Args:
        fn: Function to execute
        attempts: Maximum number of attempts
        delay: Initial delay between retries (seconds)
        backoff: Multiplier for delay after each retry
        exceptions: Exception types to catch and retry
        on_retry: Optional callback(exception, attempt_number) called before each retry
    
    Returns:
        Result of successful function call
    
    Raises:
        Last exception if all attempts fail
    """
    last_err = None
    current_delay = delay
    
    for attempt in range(1, attempts + 1):
        try:
            return fn()
        except exceptions as e:
            last_err = e
            if attempt < attempts:
                if on_retry:
                    on_retry(e, attempt)
                else:
                    print(f"[RETRY] Attempt {attempt}/{attempts} failed: {e}. Retrying in {current_delay:.1f}s...")
                time.sleep(current_delay)
                current_delay *= backoff
    
    raise last_err


def retry_async(
    fn: Callable,
    attempts: int = 3,
    delay: float = 1.5,
    backoff: float = 2.0,
    exceptions: tuple = (Exception,)
):
    """Async version of retry (for use with asyncio)."""
    import asyncio
    
    async def _retry():
        last_err = None
        current_delay = delay
        
        for attempt in range(1, attempts + 1):
            try:
                return await fn()
            except exceptions as e:
                last_err = e
                if attempt < attempts:
                    print(f"[RETRY] Attempt {attempt}/{attempts} failed: {e}. Retrying in {current_delay:.1f}s...")
                    await asyncio.sleep(current_delay)
                    current_delay *= backoff
        raise last_err
    
    return _retry()


def wait_for(
    condition: Callable[[], bool],
    timeout: float = 30.0,
    interval: float = 0.5,
    message: str = "Waiting for condition..."
) -> bool:
    """
    Wait until condition returns True or timeout expires.
    
    Returns:
        True if condition met, False if timeout
    """
    start = time.time()
    print(f"[WAIT] {message}")
    
    while time.time() - start < timeout:
        if condition():
            print(f"[WAIT] Condition met after {time.time() - start:.1f}s")
            return True
        time.sleep(interval)
    
    print(f"[WAIT] Timeout after {timeout}s")
    return False


def wait_for_selector(
    browser,
    selector: str,
    timeout: float = 30.0,
    state: str = "visible"
) -> bool:
    """
    Wait for Playwright selector to match condition.
    
    Args:
        browser: AppBrowser instance
        selector: CSS/XPath selector
        timeout: Max wait time (seconds)
        state: 'visible', 'hidden', 'attached', 'detached'
    """
    def check():
        try:
            if state == "visible":
                return browser.is_visible(selector)
            elif state == "hidden":
                return not browser.is_visible(selector)
        except:
            return False
        return False
    
    return wait_for(check, timeout, message=f"Waiting for selector '{selector}' to be {state}")


def branch(
    condition: Callable[[], bool],
    if_true: Callable[[], Any],
    if_false: Callable[[], Any] = None
) -> Any:
    """Simple if/else branch with optional false branch."""
    if condition():
        return if_true()
    elif if_false:
        return if_false()
    return None


def parallel(tasks: List[Callable[[], Any]], max_workers: int = 4) -> List[Any]:
    """Run multiple tasks in parallel threads."""
    from concurrent.futures import ThreadPoolExecutor, as_completed
    
    results = [None] * len(tasks)
    with ThreadPoolExecutor(max_workers=max_workers) as executor:
        future_to_index = {executor.submit(task): i for i, task in enumerate(tasks)}
        for future in as_completed(future_to_index):
            idx = future_to_index[future]
            try:
                results[idx] = future.result()
            except Exception as e:
                results[idx] = e
    return results


def sequence(steps: List[Callable[[], Any]], stop_on_error: bool = True) -> List[Any]:
    """Execute steps sequentially, optionally stopping on first error."""
    results = []
    for i, step in enumerate(steps):
        try:
            result = step()
            results.append(result)
        except Exception as e:
            results.append(e)
            if stop_on_error:
                print(f"[SEQUENCE] Step {i+1} failed: {e}. Stopping.")
                break
    return results


class WorkflowState:
    """Simple state machine for complex workflows."""
    
    def __init__(self, initial_state: str = "start"):
        self.state = initial_state
        self.history = [(initial_state, time.time())]
        self.data = {}
    
    def transition(self, new_state: str):
        print(f"[STATE] {self.state} -> {new_state}")
        self.state = new_state
        self.history.append((new_state, time.time()))
    
    def set(self, key: str, value: Any):
        self.data[key] = value
    
    def get(self, key: str, default: Any = None) -> Any:
        return self.data.get(key, default)
    
    def run(self, state_handlers: Dict[str, Callable[[], str]]):
        """
        Run state machine until terminal state.
        
        state_handlers: dict mapping state_name -> handler_function
        Handler should return next state name, or None to stop.
        """
        while self.state in state_handlers:
            handler = state_handlers[self.state]
            next_state = handler()
            if next_state is None:
                break
            self.transition(next_state)
        return self.state


def timestamp() -> str:
    """Current timestamp string."""
    return time.strftime("%Y-%m-%d %H:%M:%S")


def random_delay(min_sec: float = 0.5, max_sec: float = 2.0):
    """Sleep for random duration (anti-bot)."""
    delay = random.uniform(min_sec, max_sec)
    time.sleep(delay)
    return delay
