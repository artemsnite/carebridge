import { createFileRoute } from '@tanstack/react-router'

/**
 * Всё внутри круга. Пока API получения круга не реализован, экраны используют только ID из адреса.
 */
export const Route = createFileRoute('/circles/$circleId')({})
