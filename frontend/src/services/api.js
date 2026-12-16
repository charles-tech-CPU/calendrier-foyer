import axios from 'axios'

// Ports du backend : HTTP en LAN (http://<ip>), HTTPS via Tailscale
// (https://serveur-foyer.tail0af124.ts.net).
const PORT_BACKEND_HTTP = 8084
const PORT_BACKEND_HTTPS = 8384

// L'API suit le protocole de la page : une page HTTPS qui appelle une API HTTP est
// bloquee par le navigateur ("contenu mixte").
const BASE_URL = window.location.protocol === 'https:'
  ? `https://${window.location.hostname}:${PORT_BACKEND_HTTPS}/api`
  : `http://${window.location.hostname}:${PORT_BACKEND_HTTP}/api`
// Sans timeout, axios attend indefiniment (wifi de la tablette qui decroche, serveur
// fige) : l'ecran resterait bloque sur "chargement". L'envoi de photo a plus de marge.
const TIMEOUT_MS = 15000
const UPLOAD_TIMEOUT_MS = 60000
const client = axios.create({ baseURL: BASE_URL, timeout: TIMEOUT_MS })

// Toute requete en echec est tracee dans la console avec son contexte (methode,
// URL, parametres, statut, message du serveur), avant d'etre traitee par l'ecran.
client.interceptors.response.use(
  response => response,
  error => {
    const config = error.config || {}
    console.error(
      `[API] ${(config.method || '?').toUpperCase()} ${config.url || '?'} a echoue :`,
      {
        params: config.params,
        status: error.response?.status ?? null,
        code: error.code ?? null,
        serverMessage: error.response?.data?.error ?? null,
        message: error.message
      }
    )
    return Promise.reject(error)
  }
)

// Message clair a afficher pour une erreur d'appel a l'API
export function errorMessage(error, fallback = 'Une erreur est survenue.') {
  if (!error) return fallback
  if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
    return 'Le serveur met trop de temps à répondre. Réessaie dans un instant.'
  }
  if (!error.response) {
    return 'Serveur injoignable. Vérifie la connexion (wifi) puis réessaie.'
  }
  const serverMessage = error.response.data?.error
  if (serverMessage) return serverMessage
  if (error.response.status >= 500) {
    return `Le serveur a rencontré un problème (erreur ${error.response.status}). Réessaie dans un instant.`
  }
  return fallback
}

// Construit AAAA-MM-JJ a partir des composantes LOCALES de la date (jamais
// toISOString(), qui convertit en UTC et peut decaler la date d'un jour
// pour un fuseau horaire comme la France - ex: minuit local le 1er octobre
// deviendrait "30 septembre" en UTC).
function iso(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

export default {
  getOccurrences(from, to) {
    return client.get('/events', { params: { from: iso(from), to: iso(to) } }).then(r => r.data)
  },
  getEvent(id) {
    return client.get(`/events/${id}`).then(r => r.data)
  },
  createEvent(payload) {
    return client.post('/events', payload).then(r => r.data)
  },
  updateEvent(id, payload) {
    return client.put(`/events/${id}`, payload).then(r => r.data)
  },
  deleteEvent(id) {
    return client.delete(`/events/${id}`)
  },

  // Cocher / decocher "c'est fait" une occurrence precise (date = AAAA-MM-JJ)
  markDone(eventId, date) {
    return client.put(`/events/${eventId}/done/${date}`)
  },
  unmarkDone(eventId, date) {
    return client.delete(`/events/${eventId}/done/${date}`)
  },

  getCategories() {
    return client.get('/categories').then(r => r.data)
  },
  createCategory(payload) {
    return client.post('/categories', payload).then(r => r.data)
  },
  updateCategory(id, payload) {
    return client.put(`/categories/${id}`, payload).then(r => r.data)
  },
  deleteCategory(id) {
    return client.delete(`/categories/${id}`)
  },

  getPersons() {
    return client.get('/persons').then(r => r.data)
  },
  createPerson(payload) {
    return client.post('/persons', payload).then(r => r.data)
  },
  updatePerson(id, payload) {
    return client.put(`/persons/${id}`, payload).then(r => r.data)
  },
  deletePerson(id) {
    return client.delete(`/persons/${id}`)
  },
  uploadPhoto(id, blob) {
    const form = new FormData()
    form.append('file', blob, 'photo.jpg')
    return client.put(`/persons/${id}/photo`, form, { timeout: UPLOAD_TIMEOUT_MS })
  },
  deletePhoto(id) {
    return client.delete(`/persons/${id}/photo`)
  },
  // URL directe (balise <img>) ; version = anti-cache apres changement de photo
  photoUrl(id, version) {
    return `${BASE_URL}/persons/${id}/photo?v=${version}`
  }
}
