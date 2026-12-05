ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN (
        'INTAKE_REMINDER', 'INTAKE_ESCALATION', 'SOS_ALERT',
        'SOS_RESPONSE', 'SOS_RESOLVED', 'MEMBER_JOINED', 'EVENT_REMINDER'
    ));
