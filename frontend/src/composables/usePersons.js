import { ref } from 'vue'
import api, { errorMessage } from '../services/api'
import { FAMILY_COLOR } from '../utils/color'

// Liste des personnes partagee par tous les ecrans (chargee une fois,
// rechargee apres chaque modification sur l'ecran Famille).
const persons = ref([])
// Change a chaque modification de photo, pour forcer le navigateur a la recharger
const photoVersion = ref(Date.now())
// Etat du chargement : loading (en cours), error (message, ou '' si OK), loaded (au moins un succes)
const loading = ref(false)
const error = ref('')
const loaded = ref(false)

// Ne rejette jamais : en cas d'echec, error contient le message a afficher (et la
// liste precedente est conservee). Renvoie true si le chargement a reussi.
async function reload() {
  loading.value = true
  try {
    persons.value = await api.getPersons()
    photoVersion.value = Date.now()
    error.value = ''
    loaded.value = true
    return true
  } catch (e) {
    error.value = errorMessage(e, 'Impossible de charger la famille.')
    return false
  } finally {
    loading.value = false
  }
}

function byId(id) {
  return persons.value.find(p => p.id === id) || null
}

// Personnes d'un evenement (liste vide = toute la famille), dans l'ordre recu
function personsOf(ids) {
  return (ids || []).map(byId).filter(Boolean)
}

// Couleurs a afficher pour une occurrence : une par personne s'il y en a
// plusieurs (rayures), sinon sa couleur effective calculee par le serveur.
function colorsOf(occ) {
  const colors = personsOf(occ.personIds).map(p => p.color)
  return colors.length > 1 ? colors : [occ.color || FAMILY_COLOR]
}

function photoUrl(person) {
  return person && person.hasPhoto ? api.photoUrl(person.id, photoVersion.value) : null
}

export function usePersons() {
  if (!loaded.value && !loading.value) void reload()
  return { persons, loading, error, loaded, reload, byId, personsOf, colorsOf, photoUrl }
}
