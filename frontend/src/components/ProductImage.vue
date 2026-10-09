<script setup>
import { ref, watch } from 'vue'
const props = defineProps({product:Object})
const failed = ref(false)
watch(()=>props.product.imagePath, ()=>failed.value = false)
</script>
<template><div class="product-image"><img v-if="product.imagePath && !failed" :src="product.imagePath" :alt="product.name" loading="lazy" @error="failed = true"><div v-else class="placeholder"><span aria-hidden="true">✎</span><small>{{ product.categoryName }}</small></div></div></template>
