import { useEffect, useState } from "react";

/** Returns `value`, but only after it has stopped changing for `delayMs` - used to avoid firing a
 * server search request on every keystroke. */
export function useDebouncedValue<T>(value: T, delayMs = 400): T {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    const timeout = setTimeout(() => setDebounced(value), delayMs);
    return () => clearTimeout(timeout);
  }, [value, delayMs]);

  return debounced;
}
