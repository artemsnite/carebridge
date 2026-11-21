import { useRef, useState } from 'react'
import { Button, Monogram } from '@/components/core'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { Upload04Icon } from '@/components/icons/bulk/upload-04'

const MAX_SIZE = 5 * 1024 * 1024

/**
 * Те же проверки, что на сервере (413, 415), — до отправки, чтобы не гонять заведомо
 * неподходящий файл. Возвращает текст ошибки или `undefined`, если файл подходит.
 */
export function checkPhoto(file: File) {
  if (!['image/jpeg', 'image/png'].includes(file.type))
    return 'Подойдёт фото в формате JPEG или PNG'
  if (file.size > MAX_SIZE) return 'Фото больше 5 МБ — выберите поменьше'
  return undefined
}

export interface PhotoPickerProps {
  /** Имя — для монограммы, пока фото нет */
  name: string
  photoUrl?: string
  /** Пояснение под кнопками: кто увидит фото */
  hint: string
  /** Нет права менять — только монограмма или фото, без кнопок */
  readOnly?: boolean
  uploading?: boolean
  removing?: boolean
  /** Ошибка с сервера, уже человеческим текстом */
  error?: string
  onUpload: (file: File) => void
  onRemove: () => void
}

/** Фото человека (AUTH-05, PROFILE-01): JPEG или PNG до 5 МБ, монограмма, пока фото нет. */
export function PhotoPicker({
  name,
  photoUrl,
  hint,
  readOnly = false,
  uploading = false,
  removing = false,
  error,
  onUpload,
  onRemove,
}: PhotoPickerProps) {
  const input = useRef<HTMLInputElement>(null)
  const [localError, setLocalError] = useState<string>()

  const pick = (file: File | undefined) => {
    if (!file) return
    const problem = checkPhoto(file)
    setLocalError(problem)
    if (!problem) onUpload(file)
  }

  const message = localError ?? error

  return (
    <div className="flex flex-wrap items-center gap-5 px-(--gutter) py-4">
      <Monogram name={name} src={photoUrl} size="lg" />
      {!readOnly && (
        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap gap-2.5">
            <Button
              variant="secondary"
              size="sm"
              icon={Upload04Icon}
              loading={uploading}
              onClick={() => input.current?.click()}
            >
              {photoUrl ? 'Заменить фото' : 'Загрузить фото'}
            </Button>
            {photoUrl && (
              <Button
                variant="quiet"
                size="sm"
                icon={Delete02Icon}
                loading={removing}
                onClick={onRemove}
              >
                Удалить
              </Button>
            )}
          </div>
          <p className="text-sm text-ink-2">JPEG или PNG до 5 МБ. {hint}</p>
          {message && (
            <p role="alert" className="text-sm font-semibold text-clay">
              {message}
            </p>
          )}
        </div>
      )}
      <input
        ref={input}
        type="file"
        accept="image/jpeg,image/png"
        className="sr-only"
        tabIndex={-1}
        aria-hidden
        onChange={(event) => {
          pick(event.target.files?.[0])
          event.target.value = ''
        }}
      />
    </div>
  )
}
