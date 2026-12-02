import * as Network from "expo-network";

/**
 * This Expo SDK's expo-network has no change-event listener, only a point-in-time check - so
 * the sync engine polls this instead of reacting to a connectivity event. `isInternetReachable`
 * is `undefined` on some platforms/states, so only treat it as a hard "no" when it's explicitly
 * `false`; an active connection with an unknown reachability is worth attempting a sync against.
 */
export async function isOnline(): Promise<boolean> {
  try {
    const state = await Network.getNetworkStateAsync();
    return Boolean(state.isConnected) && state.isInternetReachable !== false;
  } catch {
    return false;
  }
}
