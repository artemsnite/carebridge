import { safeRedirect } from './redirect'

describe('safeRedirect', () => {
  it('пропускает пути внутри приложения', () => {
    expect(safeRedirect('/invite/abc')).toBe('/invite/abc')
  })

  it('не пускает на чужие сайты', () => {
    expect(safeRedirect('https://evil.example')).toBeUndefined()
    expect(safeRedirect('//evil.example')).toBeUndefined()
    expect(safeRedirect(undefined)).toBeUndefined()
  })
})
