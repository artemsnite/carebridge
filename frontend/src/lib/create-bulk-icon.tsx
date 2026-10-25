import {
  type ComponentType,
  type CSSProperties,
  createElement,
  type ReactNode,
  type SVGProps,
} from 'react'

/** Одна фигура иконки: тег, атрибуты и вложенные фигуры — так их пишет scripts/generate-bulk-icons.mjs */
export type IconNode = [tag: string, attrs: Record<string, string | number>, children?: IconNode][]

export type BulkIconProps = SVGProps<SVGSVGElement> & {
  size?: number | string
  /**
   * Opacity of the secondary (duotone) layer, 0–1. Sets `--icon-secondary-opacity`
   * on this icon; omit it to inherit the variable from a parent (default 0.4).
   */
  secondaryOpacity?: number
  /** Shorthand for `secondaryOpacity={1}`: the icon reads as one solid color. */
  solid?: boolean
}

export type BulkIcon = ComponentType<BulkIconProps>

/** The secondary-layer opacity the Bulk set is drawn with; other source values scale relative to it. */
const BASE_SECONDARY_OPACITY = 0.4

// A handful of icons ship 0.3/0.5/… instead of 0.4 — keep their relative weight,
// so they follow the variable too. CSS clamps opacity above 1.
const secondaryOpacity = (opacity: number): CSSProperties => {
  const ratio = opacity / BASE_SECONDARY_OPACITY
  const variable = `var(--icon-secondary-opacity, ${BASE_SECONDARY_OPACITY})`
  return { opacity: ratio === 1 ? variable : `calc(${variable} * ${+ratio.toFixed(4)})` }
}

const renderNode = (node: IconNode): ReactNode[] =>
  node.map(([tag, { opacity, ...attrs }, children], i) =>
    createElement(
      tag,
      {
        // Фигуры иконки статичны и не переставляются, поэтому индекс — надёжный ключ
        key: i,
        ...attrs,
        style: opacity === undefined ? undefined : secondaryOpacity(Number(opacity)),
      },
      children && renderNode(children),
    ),
  )

// Duotone icons: the primary layer and the secondary layer both paint with
// currentColor, so `text-*` classes color them. The secondary layer's opacity is
// `--icon-secondary-opacity` — set it on any ancestor (e.g. `[--icon-secondary-opacity:0.6]`)
// or per icon via `secondaryOpacity`/`solid`.
export function createBulkIcon(
  displayName: string,
  node: IconNode,
  viewBox = '0 0 24 24',
): BulkIcon {
  const Icon = ({ size = 24, solid, secondaryOpacity, style, ...props }: BulkIconProps) => {
    const opacity = solid ? 1 : secondaryOpacity
    const labelled = Boolean(props['aria-label'])
    return (
      // biome-ignore lint/a11y/noSvgWithoutTitle: иконка декоративна (aria-hidden) или подписана aria-label с role="img"
      <svg
        xmlns="http://www.w3.org/2000/svg"
        width={size}
        height={size}
        viewBox={viewBox}
        fill="currentColor"
        focusable="false"
        role={labelled ? 'img' : undefined}
        aria-hidden={labelled ? undefined : true}
        style={
          opacity === undefined
            ? style
            : ({ ...style, '--icon-secondary-opacity': opacity } as CSSProperties)
        }
        {...props}
      >
        {renderNode(node)}
      </svg>
    )
  }
  Icon.displayName = displayName
  return Icon
}

/** A variant of `Icon` that always renders solid — for places that pass icons around as components. */
export function solidIcon(Icon: BulkIcon): BulkIcon {
  const Solid = (props: BulkIconProps) => <Icon {...props} solid />
  Solid.displayName = `Solid${Icon.displayName ?? ''}`
  return Solid
}
