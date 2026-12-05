import { describe, expect, it, vi } from 'vitest'
import { cn } from './utils'

describe('cn', () => {
  it('склеивает классы и пропускает пустые', () => {
    expect(cn('p-2', false && 'hidden', ['text-ink', undefined])).toBe('p-2 text-ink')
  })

  it('в разработке предупреждает о конфликте — в сборке tailwind-merge нет (PERF-03)', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {})
    cn('p-2', 'p-4')
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('p-2'))
    warn.mockRestore()
  })
})
