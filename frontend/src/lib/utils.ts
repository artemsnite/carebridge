import { type ClassValue, clsx } from 'clsx'
import { twMerge } from 'tailwind-merge'

/** Склеивает классы Tailwind и убирает конфликтующие. Нужен компонентам shadcn/ui. */
export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}
