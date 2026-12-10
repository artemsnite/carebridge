-- Контракт 0.5.0: уведомление ведёт по нажатию к событию календаря (EVENT_REMINDER) или к задаче (TASK_ASSIGNED)
ALTER TABLE notifications ADD COLUMN event_id UUID;
ALTER TABLE notifications ADD COLUMN task_id UUID;
