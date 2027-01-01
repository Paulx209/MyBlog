import { createPinia } from 'pinia'
import { createApp } from 'vue'

import App from './App.vue'
import router from './router'
import { AUTH_SESSION_EXPIRED_EVENT } from './services/api'
import { clientLogger } from './services/logger'
import { trackVisits } from './services/visitTracking'
import { useAuthStore } from './stores/auth'
import './styles/main.css'

const app = createApp(App)
const pinia = createPinia()

app.config.errorHandler = (error, _instance, info) => {
  clientLogger.error(
    'vue.unhandled_error',
    { info, route: window.location.pathname },
    error,
  )
}

window.addEventListener('unhandledrejection', (event) => {
  clientLogger.error(
    'promise.unhandled_rejection',
    { reasonType: typeof event.reason, route: window.location.pathname },
    event.reason,
  )
})

window.addEventListener(AUTH_SESSION_EXPIRED_EVENT, () => {
  const auth = useAuthStore(pinia)
  auth.invalidateSession()
  const currentRoute = router.currentRoute.value
  if (currentRoute.meta.requiresAuth && currentRoute.name !== 'admin-login') {
    void router.replace({
      name: 'admin-login',
      query: { redirect: currentRoute.fullPath },
    })
  }
})

app.onUnmount(trackVisits(router))

app
  .use(pinia)
  .use(router)
  .mount('#app')
