import {auth} from '../stores/auth.js'
export function imageFileError(file){
  if(!file)return '请选择图片。'
  if(!['image/jpeg','image/png','image/webp'].includes(file.type))return '请选择JPEG、PNG或WebP图片。'
  if(file.size===0)return '图片文件为空，请重新选择。'
  if(file.size>2097152)return '图片超过2MB，请压缩后重试。'
  return ''
}
export function uploadProductImage(file){
  const error=imageFileError(file);if(error)throw new Error(error)
  const body=new FormData();body.append('file',file)
  return auth.mutate('/api/admin/uploads/images',body)
}
