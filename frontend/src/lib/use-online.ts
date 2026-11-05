import { useSyncExternalStore } from 'react'

function subscribe(onChange: () => void) {
  window.addEventListener('online', onChange)
  window.addEventListener('offline', onChange)
  return () => {
    window.removeEventListener('online', onChange)
    window.removeEventListener('offline', onChange)
  }
}

/**
 * Есть ли у браузера сеть. `navigator.onLine` знает только о подключении к сети, а не о том,
 * отвечает ли сервер, — поэтому ошибки запросов показываются отдельно («Не обновилось»).
 */
export function useOnline() {
  return useSyncExternalStore(
    subscribe,
    () => navigator.onLine,
    () => true,
  )
}
