<script setup>
// FR-WATCH-03.8 공통 확인 창. 부모가 v-model로 열고 닫는다. 제목·문구·버튼 글자는 props로 받는다.
// 「확인」은 confirm만 보낸다(닫는 것은 부모 몫: 요청 전에 닫을지 뒤에 닫을지 부모가 정한다).
// 「취소」·Esc·창 밖 클릭은 cancel을 보내고 닫는다. 닫히면 열기 전에 포커스가 있던 요소로 포커스를 돌려준다.
import { nextTick, useId, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  message: { type: String, default: '' },
  confirmText: { type: String, default: '확인' },
  cancelText: { type: String, default: '취소' },
})
const emit = defineEmits(['update:modelValue', 'confirm', 'cancel'])

const titleId = useId()

let opener = null

// 창이 열리며 포커스가 옮겨 가기 전(watch는 화면 갱신 전에 돈다)에 열기 전 요소를 기억한다
watch(
  () => props.modelValue,
  async (open, wasOpen) => {
    if (open && !wasOpen) {
      opener = document.activeElement
    } else if (!open && wasOpen) {
      const target = opener
      opener = null
      await nextTick()
      if (target && target.isConnected) target.focus()
    }
  },
)

function cancel() {
  emit('cancel')
  emit('update:modelValue', false)
}

// v-dialog가 Esc·창 밖 클릭으로 닫으려 할 때만 false가 온다
function onModelUpdate(value) {
  if (value) emit('update:modelValue', true)
  else cancel()
}
</script>

<template>
  <v-dialog
    :model-value="modelValue"
    max-width="480"
    :aria-labelledby="titleId"
    @update:model-value="onModelUpdate"
  >
    <v-card class="pa-6">
      <h2 :id="titleId" class="text-h6 font-weight-bold mb-2">{{ title }}</h2>
      <p class="text-body-2 mb-4">{{ message }}</p>
      <div class="d-flex justify-end ga-2">
        <v-btn
          type="button"
          color="grey-darken-4"
          variant="outlined"
          rounded="pill"
          @click="cancel"
        >
          {{ cancelText }}
        </v-btn>
        <v-btn type="button" color="primary" variant="flat" rounded="pill" @click="emit('confirm')">
          {{ confirmText }}
        </v-btn>
      </div>
    </v-card>
  </v-dialog>
</template>
