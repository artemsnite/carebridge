import { dative, firstName, lowerFirst, pastTense } from './names'

describe('names', () => {
  it('дательный падеж для подписей эскалации и звонка', () => {
    expect(dative('мама')).toBe('маме')
    expect(dative('Бабушка Зоя')).toBe('Бабушке Зое')
    expect(dative('Мария')).toBe('Марии')
    expect(dative('Олег')).toBe('Олегу')
    expect(dative('Андрей')).toBe('Андрею')
    expect(dative('Игорь')).toBe('Игорю')
  })

  it('имя без отчества и строчная буква внутри фразы', () => {
    expect(firstName('Нина Сергеевна')).toBe('Нина')
    expect(lowerFirst('Мама')).toBe('мама')
  })

  it('род глагола по тому, как называют подопечного', () => {
    expect(pastTense('Мама', 'принял', 'приняла')).toBe('приняла')
    expect(pastTense('Бабушка Зоя', 'принял', 'приняла')).toBe('приняла')
    expect(pastTense('Папа', 'принял', 'приняла')).toBe('принял')
    expect(pastTense('Дедушка Коля', 'принял', 'приняла')).toBe('принял')
    expect(pastTense('Иван Петрович', 'принял', 'приняла')).toBe('принял')
  })
})
