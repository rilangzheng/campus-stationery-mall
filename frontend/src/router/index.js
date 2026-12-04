import { createRouter, createWebHistory } from 'vue-router'
import CatalogView from '../views/shop/CatalogView.vue'
import ProductView from '../views/shop/ProductView.vue'
import AuthView from '../views/auth/AuthView.vue'
import CartView from '../views/cart/CartView.vue'
import CheckoutView from '../views/order/CheckoutView.vue'
import OrderDetailView from '../views/order/OrderDetailView.vue'
import OrdersView from '../views/order/OrdersView.vue'
import CategoriesView from '../views/admin/CategoriesView.vue'
import ProductsView from '../views/admin/ProductsView.vue'
import StatisticsView from '../views/admin/StatisticsView.vue'
import CustomersView from '../views/admin/CustomersView.vue'
import AdminOrdersView from '../views/admin/OrdersView.vue'
import AdminOrderDetailView from '../views/admin/OrderDetailView.vue'
export default createRouter({history:createWebHistory(), routes:[
  {path:'/', redirect:'/products'},
  {path:'/products', component:CatalogView},
  {path:'/products/:id', component:ProductView},
  {path:'/login', component:AuthView},
  {path:'/register', component:AuthView},
  {path:'/cart', component:CartView},
  {path:'/checkout', component:CheckoutView},
  {path:'/orders/:id', component:OrderDetailView},
  {path:'/orders',component:OrdersView},
  {path:'/admin/categories',component:CategoriesView},
  {path:'/admin/products',component:ProductsView},
  {path:'/admin/orders',component:AdminOrdersView},
  {path:'/admin/statistics',component:StatisticsView},
  {path:'/admin/customers',component:CustomersView},
  {path:'/admin/customers/:id',component:CustomersView},
  {path:'/admin/orders/:id',component:AdminOrderDetailView},
  {path:'/:pathMatch(.*)*', component:{template:'<section class="state"><h1>页面不存在</h1><RouterLink to="/products">返回商品列表</RouterLink></section>'}}
], scrollBehavior:()=>({top:0})})
