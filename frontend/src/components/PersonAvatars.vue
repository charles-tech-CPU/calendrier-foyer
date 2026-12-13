<template>
  <!-- Les photos des personnes d'un evenement, legerement superposees ;
       aucune personne = avatar "toute la famille" -->
  <div class="avatars" :title="names">
    <PersonAvatar v-if="!list.length" :person="null" :size="size" />
    <PersonAvatar
      v-for="(p, i) in list" :key="p.id"
      :person="p"
      :size="itemSize"
      :style="i > 0 ? { marginLeft: -Math.round(itemSize / 3) + 'px' } : {}"
    />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import PersonAvatar from './PersonAvatar.vue'
import { usePersons } from '../composables/usePersons'

const props = defineProps({
  personIds: { type: Array, default: () => [] },
  size: { type: Number, default: 48 }
})

const { personsOf } = usePersons()
const list = computed(() => personsOf(props.personIds))
// A plusieurs, les photos sont un peu plus petites pour tenir sur la ligne
const itemSize = computed(() => (list.value.length > 1 ? Math.round(props.size * 0.8) : props.size))
const names = computed(() => list.value.map(p => p.firstName).join(', '))
</script>

<style scoped>
.avatars { display: flex; align-items: center; flex-shrink: 0; }
</style>
