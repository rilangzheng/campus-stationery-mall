import { createRouter, createWebHistory } from 'vue-router'
import CatalogView from '../views/shop/CatalogView.vue'
import ProductView from '../views/shop/ProductView.vue'
import AuthView from '../views/auth/AuthView.vue'
export default createRouter({history:createWebHistory(), routes:[
  {path:'/', redirect:'/products'},
  {path:'/products', component:CatalogView},
  {path:'/products/:id', component:ProductView},
  {path:'/login', component:AuthView},
  {path:'/register', component:AuthView},
  {path:'/:pathMatch(.*)*', component:{template:'<section class="state"><h1>页面不存在</h1><RouterLink to="/products">返回商品列表</RouterLink></section>'}}
], scrollBehavior:()=>({top:0})})
