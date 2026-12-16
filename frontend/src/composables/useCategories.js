import { ref } from 'vue'
import api, { errorMessage } from '../services/api'

// Categories (nom + icone) creees par le foyer, partagees par tous les ecrans.
const categories = ref([])
// Etat du chargement : loading (en cours), error (message, ou '' si OK), loaded (au moins un succes)
const loading = ref(false)
const error = ref('')
const loaded = ref(false)

// Icone affichee pour un evenement sans categorie
export const DEFAULT_ICON = '📌'

// Ne rejette jamais : en cas d'echec, error contient le message a afficher (et la
// liste precedente est conservee). Renvoie true si le chargement a reussi.
async function reload() {
  loading.value = true
  try {
    categories.value = await api.getCategories()
    error.value = ''
    loaded.value = true
    return true
  } catch (e) {
    error.value = errorMessage(e, 'Impossible de charger les catégories.')
    return false
  } finally {
    loading.value = false
  }
}

function byId(id) {
  return categories.value.find(c => c.id === id) || null
}

export function useCategories() {
  if (!loaded.value && !loading.value) void reload()
  return { categories, loading, error, loaded, reload, byId }
}
