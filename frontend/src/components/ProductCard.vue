<script setup>
import ProductImage from './ProductImage.vue'
defineProps({product:Object, returnQuery:Object})
</script>
<template><RouterLink class="product-card" :to="{path:'/products/'+product.id, query:returnQuery}"><ProductImage :product="product"/><div class="card-body"><span class="category-label">{{ product.categoryName }}</span><h3>{{ product.name }}</h3><p>{{ product.specification }}</p><div class="card-bottom"><strong class="price">¥{{ product.price }}</strong><span :class="{'stock-empty':product.stock === 0}">{{ product.stock === 0 ? '暂时缺货' : '库存 '+product.stock }}</span></div></div></RouterLink></template>
