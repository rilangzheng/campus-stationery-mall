// AI辅助：前端提供即时提示，后端仍执行完整校验；密码不裁剪。
export function validateAccount(input, registering) {
  const errors = {}
  if (!/^[a-zA-Z0-9_]{3,20}$/.test(input.username.trim())) errors.username = '用户名须为3至20位字母、数字或下划线。'
  if (!/^[!-~]{8,64}$/.test(input.password)) errors.password = '密码须为8至64位可打印ASCII字符，不能包含空格。'
  if (registering) {
    const email = input.email.trim()
    if (email.length > 254 || !/^[\x21-\x7E]+$/.test(email) || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) errors.email = '请输入有效邮箱，最长254位。'
    if (input.confirmPassword !== input.password) errors.confirmPassword = '两次输入的密码不一致。'
  }
  return errors
}
