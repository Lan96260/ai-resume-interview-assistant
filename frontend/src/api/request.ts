import axios from 'axios'

const BASE = '/api'

export interface ApiResult<T = unknown> {
  code: number
  message?: string
  data: T
}

/* 拦截器已把响应展开为 data，这里做类型增强以便调用方直接取值 */
declare module 'axios' {
  export interface AxiosInstance {
    request<T = any>(config: AxiosRequestConfig): Promise<T>
    get<T = any>(url: string, config?: AxiosRequestConfig): Promise<T>
    delete<T = any>(url: string, config?: AxiosRequestConfig): Promise<T>
    head<T = any>(url: string, config?: AxiosRequestConfig): Promise<T>
    options<T = any>(url: string, config?: AxiosRequestConfig): Promise<T>
    post<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T>
    put<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T>
    patch<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T>
  }
}

export const http = axios.create({
  baseURL: BASE,
  timeout: 60000
})

http.interceptors.request.use((config) => {
  try {
    const token = sessionStorage.getItem('ai_token')
    if (token) config.headers.Authorization = `Bearer ${token}`
  } catch (e) {
    /* ignore */
  }
  return config
})

http.interceptors.response.use(
  (resp) => {
    const j = resp.data as ApiResult
    if (j && typeof j === 'object' && 'code' in j) {
      if (j.code !== 0) {
        return Promise.reject(new Error(j.message || '请求失败'))
      }
      return j.data
    }
    return resp.data
  },
  (error) => {
    let msg = error?.response?.statusText || error.message || '网络错误'
    try {
      const d = error?.response?.data
      if (d && d.message) msg = d.message
    } catch (e) {
      /* ignore */
    }
    if (error?.response?.status === 401) {
      try {
        sessionStorage.removeItem('ai_token')
      } catch (e2) {
        /* ignore */
      }
    }
    return Promise.reject(new Error(msg))
  }
)

/** 兼容旧式 fetch 调用：返回 data 或抛错。仅在需 SSE/Blob 时使用 */
export async function api<T = unknown>(path: string, options: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {}
  if (options.body && !(options.body instanceof FormData)) headers['Content-Type'] = 'application/json'
  try {
    const t = sessionStorage.getItem('ai_token')
    if (t) headers['Authorization'] = `Bearer ${t}`
  } catch (e) {
    /* ignore */
  }
  const resp = await fetch(BASE + path, { ...options, headers })
  if (!resp.ok) {
    let msg = resp.statusText
    try {
      const j = await resp.json()
      if (j && j.message) msg = j.message
    } catch (e) {
      /* ignore */
    }
    throw new Error(msg)
  }
  const ct = resp.headers.get('content-type') || ''
  if (!ct.includes('application/json')) return resp as unknown as T
  const j = (await resp.json()) as ApiResult<T>
  if (j.code !== 0) throw new Error(j.message || '请求失败')
  return j.data
}

export default http