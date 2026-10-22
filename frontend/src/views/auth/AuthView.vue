<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth } from '../../stores/auth.js'
import { validateAccount } from './validation.js'
import {safeNext} from './navigation.js'
const route = useRoute(), router = useRouter()
const registering = computed(()=>route.path === '/register')
const form = reactive({username:'',email:'',password:'',confirmPassword:''})
const errors = ref({}), message = ref('')
const busy = computed(()=>auth.state.loading || auth.state.pending)
watch(()=>route.path,()=>{form.password='';form.confirmPassword=''; errors.value={};message.value='';form.email='';form.username=''})
async function submit() {
  errors.value = validateAccount(form,registering.value); message.value = ''
  if (Object.keys(errors.value).length) return
  try {
    if (registering.value) {
      await auth.register({username:form.username.trim(),email:form.email.trim(),password:form.password})
      form.password='';form.confirmPassword=''
      await router.replace({path:'/login',query:{registered:'1',next:safeNext(route.query.next)}})
    } else {
      await auth.login({username:form.username.trim(),password:form.password})
      form.password='';await router.replace(safeNext(route.query.next))
    }
  } catch(e) {
    message.value = e.code === 'CSRF_INVALID' ? '请求校验已刷新，请再次提交。' : e.message
    errors.value = e.fieldErrors || {}
    if (e.code === 'USERNAME_EXISTS') errors.value.username = '用户名已被使用。'
    if (e.code === 'EMAIL_EXISTS') errors.value.email = '邮箱已被使用。'
    if (e.code === 'ALREADY_AUTHENTICATED') await auth.initialize()
  }
}
</script>
<template>
  <section class="auth-panel">
    <span class="eyebrow">青禾校园商城</span><h1>{{ registering ? '创建你的账号' : '欢迎回来' }}</h1>
    <p class="auth-intro">{{ registering ? '创建账号，选购你的日常好物。' : '登录后管理购物车，查看订单进度。' }}</p>
    <div v-if="auth.state.user" class="auth-signed"><p>你已登录为 {{ auth.state.user.username }}。</p><RouterLink class="text-button" to="/products">前往商品列表 →</RouterLink></div>
    <form v-else novalidate @submit.prevent="submit">
      <p v-if="!registering && route.query.registered==='1'" class="success-message" role="status">注册成功，请使用刚创建的账号登录。</p>
      <p v-if="message" class="form-error" role="alert">{{ message }}</p>
      <label for="username">用户名</label><input id="username" v-model="form.username" autocomplete="username" maxlength="20" :aria-invalid="!!errors.username" aria-describedby="username-error"><small id="username-error" class="field-error">{{ errors.username }}</small>
      <template v-if="registering"><label for="email">邮箱</label><input id="email" v-model="form.email" type="email" autocomplete="email" maxlength="254" :aria-invalid="!!errors.email" aria-describedby="email-error"><small id="email-error" class="field-error">{{ errors.email }}</small></template>
      <label for="password">密码</label><input id="password" v-model="form.password" type="password" :autocomplete="registering?'new-password':'current-password'" maxlength="64" :aria-invalid="!!errors.password" aria-describedby="password-help password-error"><small id="password-help" class="field-help">8至64位字母、数字或符号，不含空格。</small><small id="password-error" class="field-error">{{ errors.password }}</small>
      <template v-if="registering"><label for="confirm-password">确认密码</label><input id="confirm-password" v-model="form.confirmPassword" type="password" autocomplete="new-password" maxlength="64" :aria-invalid="!!errors.confirmPassword" aria-describedby="confirm-error"><small id="confirm-error" class="field-error">{{ errors.confirmPassword }}</small></template>
      <button class="auth-submit" type="submit" :disabled="busy">{{ busy ? '处理中…' : registering ? '注册账号' : '登录' }}</button>
      <p class="auth-switch">{{ registering ? '已有账号？' : '还没有账号？' }} <RouterLink :to="{path:registering?'/login':'/register',query:{next:safeNext(route.query.next)}}">{{ registering?'前往登录':'创建账号' }}</RouterLink></p>
    </form>
  </section>
</template>
