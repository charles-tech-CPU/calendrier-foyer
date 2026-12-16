<template>
  <div class="overlay" @click.self="$emit('close')" @keydown.esc="$emit('close')">
    <div class="panel">
      <div class="panel-header">
        <h2 style="margin:0">{{ isEditing ? 'Modifier' : 'Nouvel' }} évènement</h2>
        <button class="icon secondary" @click="$emit('close')">✕</button>
      </div>

      <p v-if="loadingEvent" class="loading-hint">Chargement de l'évènement…</p>
      <div v-else-if="loadError" class="error-banner" role="alert">
        <span>⚠️ {{ loadError }}</span>
        <button type="button" class="secondary" @click="loadEvent">Réessayer</button>
      </div>

      <form v-else @submit.prevent="save">
        <!-- 1. C'est quoi ? (grosses icones) -->
        <label>C'est quoi ?</label>
        <div class="tile-grid">
          <button
            v-for="c in categories" :key="c.id"
            type="button"
            class="tile"
            :class="{ selected: form.categoryId === c.id }"
            @click="pickCategory(c)"
          >
            <span class="tile-icon">{{ c.icon }}</span>
            <span class="tile-label">{{ c.name }}</span>
          </button>
          <button type="button" class="tile add" @click="showCategoryModal = true">
            <span class="tile-icon">➕</span>
            <span class="tile-label">Nouvelle</span>
          </button>
        </div>
        <p v-if="categoriesError" class="error">
          ⚠️ {{ categoriesError }}
          <button type="button" class="secondary" @click="reloadCategories">Réessayer</button>
        </p>

        <!-- 2. Pour qui ? (photos) : une ou plusieurs personnes, ou toute la famille -->
        <label>Pour qui ? <span class="hint-inline">(touche plusieurs photos si besoin)</span></label>
        <div class="tile-grid persons">
          <button
            type="button"
            class="tile"
            :class="{ selected: !form.personIds.length }"
            :aria-pressed="!form.personIds.length"
            @click="form.personIds = []"
          >
            <PersonAvatar :person="null" :size="56" />
            <span class="tile-label">Toute la famille</span>
          </button>
          <button
            v-for="p in persons" :key="p.id"
            type="button"
            class="tile"
            :class="{ selected: form.personIds.includes(p.id) }"
            :aria-pressed="form.personIds.includes(p.id)"
            :style="form.personIds.includes(p.id) ? { borderColor: p.color } : {}"
            @click="togglePerson(p.id)"
          >
            <span v-if="form.personIds.includes(p.id)" class="tile-check" :style="{ background: p.color }">✔</span>
            <PersonAvatar :person="p" :size="56" />
            <span class="tile-label">{{ p.firstName }}</span>
          </button>
        </div>
        <p v-if="personsError" class="error">
          ⚠️ {{ personsError }}
          <button type="button" class="secondary" @click="reloadPersons">Réessayer</button>
        </p>
        <p v-else-if="personsLoaded && !persons.length" class="hint">
          Ajoute les membres de la famille depuis l'écran « 👨‍👩‍👧 Famille » pour pouvoir leur associer des évènements.
        </p>

        <label for="event-1">Titre</label>
        <input id="event-1" v-model="form.title" required placeholder="Ex: Garderie, Rendez-vous..." />

        <!-- 3. Quand ? Un seul jour, ou une periode (ex: vacances du ... au ...) -->
        <label>Quand ?</label>
        <div class="choice-row">
          <button type="button" class="choice" :class="{ selected: !form.isPeriod }" @click="form.isPeriod = false">
            📅 Un seul jour
          </button>
          <button type="button" class="choice" :class="{ selected: form.isPeriod }" @click="setPeriod">
            🗓️ Plusieurs jours
          </button>
        </div>

        <template v-if="form.isPeriod">
          <div class="inline">
            <div style="flex:1">
              <label for="event-2">Du</label>
              <input id="event-2" v-model="form.startDate" type="date" required />
            </div>
            <div style="flex:1">
              <label for="event-3">Au (inclus)</label>
              <input id="event-3" v-model="form.endDate" type="date" required :min="form.startDate" />
            </div>
          </div>
          <p v-if="periodDays > 1" class="hint">🗓️ {{ periodDays }} jours</p>
        </template>

        <template v-else>
          <label for="event-4">Date</label>
          <input id="event-4" v-model="form.startDate" type="date" required />

          <label class="inline" style="margin-top:14px">
            <input v-model="form.allDay" type="checkbox" style="width:auto; min-height:auto" />
            Journée entière
          </label>
        </template>

        <template v-if="!form.allDay">
          <div class="inline">
            <div style="flex:1">
              <label for="event-5">Heure de début</label>
              <input id="event-5" v-model="form.startTime" type="time" required />
            </div>
            <div style="flex:1">
              <label for="event-6">Heure de fin (optionnel)</label>
              <input id="event-6" v-model="form.endTime" type="time" />
            </div>
          </div>
        </template>

        <label for="event-7">Lieu (optionnel)</label>
        <input id="event-7" v-model="form.location" placeholder="Ex: Garderie Lormont" />

        <label for="event-8">Description (optionnel)</label>
        <textarea id="event-8" v-model="form.description"></textarea>

        <!-- La couleur d'un evenement personnel est celle de ses personnes -->
        <template v-if="!form.personIds.length">
          <label for="event-9">Couleur</label>
          <input id="event-9" v-model="form.color" type="color" style="padding:4px; max-width:100px" />
        </template>

        <label>🔔 Rappel</label>
        <div class="choice-row">
          <button
            v-for="r in reminderChoices" :key="String(r.value)"
            type="button"
            class="choice"
            :class="{ selected: form.reminderMinutes === r.value }"
            @click="form.reminderMinutes = r.value"
          >
            {{ r.label }}
          </button>
        </div>

        <label for="event-10">Répétition</label>
        <select id="event-10" v-model="form.recurrenceFrequency">
          <option value="NONE">Aucune (une seule fois)</option>
          <option value="DAILY">Tous les jours</option>
          <option value="WEEKLY">Toutes les semaines</option>
          <option value="MONTHLY">Tous les mois</option>
          <option value="YEARLY">Tous les ans</option>
        </select>

        <template v-if="form.recurrenceFrequency !== 'NONE'">
          <label for="event-11">Tous les combien de {{ intervalUnit }} ?</label>
          <input id="event-11" v-model.number="form.recurrenceInterval" type="number" min="1" />

          <template v-if="form.recurrenceFrequency === 'WEEKLY'">
            <label>Jours concernés</label>
            <div class="checkbox-days">
              <label v-for="d in daysOfWeek" :key="d.code">
                <input v-model="form.selectedDays" type="checkbox" :value="d.code" />
                {{ d.label }}
              </label>
            </div>
          </template>

          <label for="event-12">Se termine le (optionnel, laisser vide = jamais)</label>
          <input id="event-12" v-model="form.recurrenceEndDate" type="date" />
        </template>

        <p v-if="error" class="error">{{ error }}</p>

        <div class="inline" style="margin-top:18px; justify-content:space-between">
          <button v-if="isEditing" type="button" class="danger" :disabled="saving" @click="remove">Supprimer</button>
          <div class="inline" style="margin-left:auto">
            <button type="button" class="secondary" @click="$emit('close')">Annuler</button>
            <button type="submit" :disabled="saving">Enregistrer</button>
          </div>
        </div>
      </form>
    </div>
  </div>

  <CategoryModal
    v-if="showCategoryModal"
    :category="null"
    @close="showCategoryModal = false"
    @saved="onCategoryCreated"
  />
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import api, { errorMessage } from '../services/api'
import CategoryModal from './CategoryModal.vue'
import PersonAvatar from './PersonAvatar.vue'
import { useCategories } from '../composables/useCategories'
import { usePersons } from '../composables/usePersons'
import { refreshReminders } from '../composables/useReminders'
import { FAMILY_COLOR } from '../utils/color'

const props = defineProps({
  eventId: { type: Number, default: null },
  defaultDate: { type: String, required: true },
  defaultPersonId: { type: Number, default: null }
})
const emit = defineEmits(['close', 'saved', 'deleted'])

const { persons, error: personsError, loaded: personsLoaded, reload: reloadPersons } = usePersons()
const {
  categories, error: categoriesError, reload: reloadCategories, byId: categoryById
} = useCategories()
const showCategoryModal = ref(false)
const isEditing = computed(() => props.eventId !== null)
const error = ref('')
const saving = ref(false)
// Chargement de l'evenement a modifier : tant qu'il n'est pas la, le formulaire
// (rempli par defaut) est masque pour ne pas risquer d'ecraser l'evenement
const loadingEvent = ref(false)
const loadError = ref('')

const daysOfWeek = [
  { code: 'MON', label: 'Lun' }, { code: 'TUE', label: 'Mar' }, { code: 'WED', label: 'Mer' },
  { code: 'THU', label: 'Jeu' }, { code: 'FRI', label: 'Ven' }, { code: 'SAT', label: 'Sam' }, { code: 'SUN', label: 'Dim' }
]

const intervalUnit = computed(() => ({
  DAILY: 'jour(s)', WEEKLY: 'semaine(s)', MONTHLY: 'mois', YEARLY: 'année(s)'
}[form.recurrenceFrequency] || ''))

// Rappel en minutes avant le debut (null = aucun). Journee entiere : compte a partir de 8h.
const TIMED_REMINDERS = [
  { value: null, label: 'Aucun' }, { value: 0, label: "À l'heure" }, { value: 5, label: '5 min avant' },
  { value: 15, label: '15 min avant' }, { value: 30, label: '30 min avant' }, { value: 60, label: '1 h avant' },
  { value: 120, label: '2 h avant' }, { value: 1440, label: 'La veille' }
]
const ALL_DAY_REMINDERS = [
  { value: null, label: 'Aucun' }, { value: 0, label: 'Le matin (8 h)' }, { value: 1440, label: 'La veille (8 h)' }
]

const form = reactive({
  title: '', description: '', location: '', color: FAMILY_COLOR,
  categoryId: null, personIds: props.defaultPersonId === null ? [] : [props.defaultPersonId], reminderMinutes: 0,
  isPeriod: false, endDate: '',
  allDay: true, startDate: props.defaultDate, startTime: '09:00', endTime: '',
  recurrenceFrequency: 'NONE', recurrenceInterval: 1, selectedDays: [], recurrenceEndDate: ''
})

async function loadEvent() {
  loadingEvent.value = true
  loadError.value = ''
  try {
    fillForm(await api.getEvent(props.eventId))
  } catch (e) {
    loadError.value = errorMessage(e, "Impossible de charger cet évènement.")
  } finally {
    loadingEvent.value = false
  }
}

function fillForm(e) {
  form.title = e.title
  form.description = e.description || ''
  form.location = e.location || ''
  form.color = e.color || FAMILY_COLOR
  form.categoryId = e.categoryId ?? null
  form.personIds = [...(e.personIds || [])]
  form.reminderMinutes = e.reminderMinutes ?? null
  form.allDay = e.allDay
  form.startDate = e.startDate
  form.isPeriod = e.endDate !== null
  form.endDate = e.endDate || ''

  form.startTime = e.startTime ? e.startTime.slice(0, 5) : '09:00'
  form.endTime = e.endTime ? e.endTime.slice(0, 5) : ''
  form.recurrenceFrequency = e.recurrenceFrequency
  form.recurrenceInterval = e.recurrenceInterval
  form.selectedDays = e.recurrenceDaysOfWeek ? e.recurrenceDaysOfWeek.split(',') : []
  form.recurrenceEndDate = e.recurrenceEndDate || ''
}

if (isEditing.value) void loadEvent()

// Toucher une photo l'ajoute ou la retire ; retirer la derniere revient a "toute la famille"
function togglePerson(id) {
  form.personIds = form.personIds.includes(id)
    ? form.personIds.filter(x => x !== id)
    : [...form.personIds, id]
}

// Une periode est toujours en journee entiere ; on propose par defaut une semaine
function setPeriod() {
  form.isPeriod = true
  form.allDay = true
  if (!form.endDate || form.endDate <= form.startDate) {
    const [y, m, d] = form.startDate.split('-').map(Number)
    form.endDate = new Date(y, m - 1, d + 6).toLocaleDateString('sv-SE')
  }
}

const periodDays = computed(() => {
  if (!form.startDate || !form.endDate) return 0
  return Math.round((new Date(form.endDate) - new Date(form.startDate)) / 86400000) + 1
})

const reminderChoices = computed(() => (form.allDay ? ALL_DAY_REMINDERS : TIMED_REMINDERS))

// Un evenement avec horaire previent 15 min avant par defaut, une journee entiere le matin
watch(() => form.allDay, allDay => {
  if (allDay && !ALL_DAY_REMINDERS.some(r => r.value === form.reminderMinutes)) {
    form.reminderMinutes = 0
  } else if (!allDay && !isEditing.value && form.reminderMinutes === 0) {
    form.reminderMinutes = 15
  }
})

// Toucher la categorie deja choisie la retire. Choisir une icone remplit le titre
// s'il est vide (ou s'il venait d'une autre icone), et un anniversaire se repete
// tout seul chaque annee.
function pickCategory(c) {
  const previousName = categoryById(form.categoryId)?.name
  if (form.categoryId === c.id) {
    form.categoryId = null
    if (form.title === c.name) form.title = ''
    return
  }
  form.categoryId = c.id
  if (!form.title || form.title === previousName) {
    form.title = c.name
  }
  if (c.icon === '🎂' && !isEditing.value) {
    form.allDay = true
    form.recurrenceFrequency = 'YEARLY'
  }
}

async function onCategoryCreated(created) {
  showCategoryModal.value = false
  await reloadCategories()
  pickCategory(created)
}

async function save() {
  error.value = ''
  if (form.isPeriod && form.endDate <= form.startDate) {
    error.value = 'La date de fin doit être après la date de début.'
    return
  }
  const payload = {
    title: form.title,
    description: form.description || null,
    location: form.location || null,
    color: form.personIds.length ? null : (form.color || null),
    categoryId: form.categoryId,
    personIds: form.personIds,
    reminderMinutes: form.reminderMinutes,
    allDay: form.isPeriod || form.allDay,
    endDate: form.isPeriod ? form.endDate : null,
    startDate: form.startDate,
    startTime: form.isPeriod || form.allDay ? null : form.startTime,
    endTime: form.isPeriod || form.allDay ? null : (form.endTime || null),
    recurrenceFrequency: form.recurrenceFrequency,
    recurrenceInterval: form.recurrenceFrequency === 'NONE' ? 1 : form.recurrenceInterval,
    recurrenceDaysOfWeek: form.recurrenceFrequency === 'WEEKLY' && form.selectedDays.length ? form.selectedDays.join(',') : null,
    recurrenceEndDate: form.recurrenceFrequency === 'NONE' ? null : (form.recurrenceEndDate || null)
  }
  saving.value = true
  try {
    if (isEditing.value) {
      await api.updateEvent(props.eventId, payload)
    } else {
      await api.createEvent(payload)
    }
    refreshReminders()
    emit('saved')
  } catch (e) {
    error.value = errorMessage(e, "Erreur lors de l'enregistrement.")
  } finally {
    saving.value = false
  }
}

async function remove() {
  error.value = ''
  saving.value = true
  try {
    await api.deleteEvent(props.eventId)
    refreshReminders()
    emit('deleted')
  } catch (e) {
    error.value = errorMessage(e, "Impossible de supprimer cet évènement.")
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.hint-inline { font-weight: 400; color: var(--text-muted); font-size: 14px; }
.persons .tile { position: relative; }
/* Coche sur chaque personne choisie : on voit d'un coup d'oeil qu'on peut en choisir plusieurs */
.tile-check {
  position: absolute; top: 4px; right: 6px;
  width: 24px; height: 24px; border-radius: 50%;
  color: #fff; font-size: 14px; font-weight: 800;
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 0 0 2px var(--surface);
}
.choice-row { display: flex; flex-wrap: wrap; gap: 8px; }
.choice {
  background: var(--surface-2); color: var(--text); border: 3px solid transparent;
  border-radius: 24px; padding: 10px 16px;
}
.choice.selected { border-color: var(--primary); background: var(--primary-soft); }
</style>
