/**
 * Имена так, как их пишут в тексте. Круг называют по-семейному («Мама», «Бабушка Зоя»),
 * а внутри фразы это слово идёт со строчной: «так мама узнает упаковку».
 */
export function lowerFirst(name: string) {
  return name.charAt(0).toLowerCase() + name.slice(1)
}

/** Имя без фамилии и отчества: «Нина Сергеевна» → «Нина» */
export function firstName(name: string) {
  return name.trim().split(/\s+/)[0] ?? name
}

/**
 * Дательный падеж для подписей «напомнили маме», «напишем Олегу», «Позвонить Анне».
 * Упрощённое правило по окончанию каждого слова — для семейных обращений и имён его хватает:
 * «Мама» → «Маме», «Бабушка Зоя» → «Бабушке Зое», «Мария» → «Марии», «Олег» → «Олегу»,
 * «Андрей» → «Андрею», «Игорь» → «Игорю». Неизвестное окончание оставляем как есть.
 */
export function dative(name: string) {
  return name
    .split(/(\s+)/)
    .map((word) => {
      if (/^\s+$/.test(word) || word.length < 2) return word
      const lower = word.toLowerCase()
      if (lower.endsWith('ия')) return `${word.slice(0, -1)}и`
      if (/[ая]$/.test(lower)) return `${word.slice(0, -1)}е`
      if (/[йь]$/.test(lower)) return `${word.slice(0, -1)}ю`
      if (/[бвгджзклмнпрстфхцчшщ]$/.test(lower)) return `${word}у`
      return word
    })
    .join('')
}

/** Слова на «-а», которые всё равно мужского рода: «Папа принял», «Дедушка принял» */
const MASCULINE = ['папа', 'дедушка', 'деда', 'дед', 'дядя', 'отец', 'батя']

/**
 * Прошедшее время по роду того, как называют подопечного: «Мама приняла», «Папа принял».
 * Род угадываем по первому слову: на «-а»/«-я» — женский, кроме известных мужских.
 */
export function pastTense(name: string, masculine: string, feminine: string) {
  const word = name.trim().split(/\s+/)[0]?.toLowerCase() ?? ''
  const isFeminine = /[ая]$/.test(word) && !MASCULINE.includes(word)
  return isFeminine ? feminine : masculine
}
