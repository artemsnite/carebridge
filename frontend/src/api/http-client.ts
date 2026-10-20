import axios, { type AxiosRequestConfig } from 'axios'

/**
 * Единственное место, где настраивается транспорт к API.
 * Сессия живёт в httpOnly-cookie, поэтому важен withCredentials, а токенов в JS нет.
 */
export const api = axios.create({
  baseURL: '/api/v1',
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
})

/** Мутатор для сгенерированного orval клиента (см. orval.config.ts). */
export const httpClient = async <T>(config: AxiosRequestConfig): Promise<T> => {
  const response = await api.request<T>(config)
  return response.data
}
