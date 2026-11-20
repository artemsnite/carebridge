import { useRef, useState } from 'react'
import { Button } from '@/components/core'
import { checkPhoto } from '@/components/forms'
import { Camera01Icon } from '@/components/icons/bulk/camera-01'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { LoadingIcon } from '@/components/icons/bulk/loading'
import { Upload04Icon } from '@/components/icons/bulk/upload-04'

export interface PackagePhotoProps {
  /** Название препарата — для подписи к фото */
  name: string
  photoUrl?: string
  /** Кто увидит фото: «так мама и сиделка её узнают» */
  hint: string
  /** Нет права менять — только фото, без кнопок; без фото не показываем ничего */
  readOnly?: boolean
  uploading?: boolean
  removing?: boolean
  /** Ошибка с сервера, уже человеческим текстом */
  error?: string
  onUpload: (file: File) => void
  onRemove: () => void
}

/**
 * Фото упаковки (MED-01) — крупно, 16:9, а не монограммой: по нему сиделка и подопечный узнают
 * коробку на полке. Пока фото нет, сама рамка — кнопка «Сфотографируйте упаковку»;
 * на телефоне она открывает камеру или галерею. Нажатие на фото открывает его целиком.
 */
export function PackagePhoto({
  name,
  photoUrl,
  hint,
  readOnly = false,
  uploading = false,
  removing = false,
  error,
  onUpload,
  onRemove,
}: PackagePhotoProps) {
  const input = useRef<HTMLInputElement>(null)
  const [localError, setLocalError] = useState<string>()
  const message = localError ?? error

  if (readOnly && !photoUrl) return null

  const choose = () => input.current?.click()
  const pick = (file: File | undefined) => {
    if (!file) return
    const problem = checkPhoto(file)
    setLocalError(problem)
    if (!problem) onUpload(file)
  }

  const frame = 'relative block aspect-video w-full overflow-hidden rounded-sm md:w-90'

  return (
    <div className="flex flex-col gap-3 px-(--gutter) py-4 md:flex-row md:items-end md:gap-5">
      {photoUrl ? (
        <a
          href={photoUrl}
          target="_blank"
          rel="noreferrer"
          className={`${frame} border-[1.5px] border-rule-strong bg-band`}
          title="Открыть фото целиком"
        >
          <img src={photoUrl} alt={`Упаковка: ${name}`} className="size-full object-cover" />
          {uploading && <Uploading />}
        </a>
      ) : (
        <button
          type="button"
          onClick={choose}
          disabled={uploading}
          className={`${frame} cb-paper-grid grid cursor-pointer place-items-center border-2 border-dashed border-rule-strong text-ink-2 hover:border-ink hover:text-ink`}
        >
          <span className="flex flex-col items-center gap-1.5 px-4 text-center">
            <Camera01Icon size={36} className="cb-icon" />
            <b className="text-base font-semibold text-ink">Сфотографируйте упаковку</b>
            <span className="text-sm">JPEG или PNG до 5 МБ</span>
          </span>
          {uploading && <Uploading />}
        </button>
      )}

      {!readOnly && (
        <div className="flex flex-col gap-2 md:max-w-80">
          {photoUrl && (
            <div className="flex flex-wrap gap-2.5">
              <Button
                variant="secondary"
                size="sm"
                icon={Upload04Icon}
                loading={uploading}
                onClick={choose}
              >
                Заменить фото
              </Button>
              <Button
                variant="quiet"
                size="sm"
                icon={Delete02Icon}
                loading={removing}
                onClick={onRemove}
              >
                Удалить
              </Button>
            </div>
          )}
          <p className="text-sm text-ink-2">{hint}</p>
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

/** Полупрозрачная бумага поверх фото, пока оно загружается */
function Uploading() {
  return (
    <span className="absolute inset-0 grid place-items-center bg-sheet/75 text-sm font-semibold text-ink">
      <span className="flex items-center gap-2">
        <LoadingIcon size={20} className="cb-icon cb-btn__spin" />
        Загружаем фото…
      </span>
    </span>
  )
}
