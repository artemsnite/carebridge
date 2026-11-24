import unittest

from message_templates import TemplateValidationError, render_message


class MessageTemplateTests(unittest.TestCase):
    def test_reminder_text(self):
        text = render_message("INTAKE_REMINDER", {
            "medicationName": "Метформин", "personDative": "Маме"
        })
        self.assertTrue(text.startswith("Маме пора принять Метформин"))

    def test_reminder_without_declension_uses_neutral_text(self):
        text = render_message("INTAKE_REMINDER", {"medicationName": "Лекарство"})
        self.assertTrue(text.startswith("Пора принять Лекарство"))

    def test_owner_escalation_text(self):
        text = render_message("INTAKE_ESCALATION_OWNER", {
            "medicationName": "Метформин",
            "personName": "Мама",
            "personGender": "female",
            "nextRecipientDative": "Олегу",
        })
        self.assertIn("Мама не отметила Метформин", text)
        self.assertIn("напишем Олегу", text)
        self.assertNotIn("позвоним", text)

    def test_second_escalation_for_whole_circle(self):
        text = render_message("INTAKE_ESCALATION_CIRCLE", {
            "medicationName": "Метформин",
            "personName": "Мама",
            "personGender": "female",
        })
        self.assertIn("Мама не отметила Метформин", text)
        self.assertIn("участникам круга", text)

    def test_masculine_and_neutral_variations(self):
        masculine = render_message("INTAKE_ESCALATION_OWNER", {
            "medicationName": "Препарат", "personName": "Папа", "personGender": "male"
        })
        neutral = render_message("INTAKE_ESCALATION_OWNER", {"medicationName": "Препарат"})
        self.assertIn("Папа не отметил Препарат", masculine)
        self.assertIn("Приём Препарат ещё не отмечен", neutral)

    def test_sos_alert_has_address_and_action_in_app(self):
        text = render_message("SOS_ALERT", {
            "personName": "Галине Ивановне", "address": "ул. Примерная, д. 1"
        })
        self.assertTrue(text.startswith("Сигнал SOS: Галине Ивановне нужна помощь."))
        self.assertIn("Адрес: ул. Примерная, д. 1", text)
        self.assertIn("CareBridge", text)
        self.assertIn("«Еду»", text)

    def test_sos_repeat_is_not_a_new_alert(self):
        text = render_message("SOS_REPEAT", {
            "personName": "Галине Ивановне", "address": "ул. Примерная, д. 1"
        })
        self.assertTrue(text.startswith("Напоминание о SOS"))
        self.assertIn("Пока никто не ответил «Еду»", text)

    def test_templates_do_not_promise_phone_calls(self):
        samples = {
            "INTAKE_REMINDER": {"medicationName": "Метформин"},
            "INTAKE_ESCALATION_OWNER": {"medicationName": "Метформин"},
            "INTAKE_ESCALATION_CIRCLE": {"medicationName": "Метформин"},
            "SOS_ALERT": {"personName": "Галине", "address": "Адрес"},
            "SOS_REPEAT": {"personName": "Галине", "address": "Адрес"},
        }
        for template, parameters in samples.items():
            with self.subTest(template=template):
                self.assertNotIn("позвоним", render_message(template, parameters).lower())

    def test_missing_or_unknown_parameters_are_rejected(self):
        with self.assertRaises(TemplateValidationError):
            render_message("SOS_ALERT", {"personName": "Галине"})
        with self.assertRaises(TemplateValidationError):
            render_message("INTAKE_REMINDER", {"medicationName": "М", "unknown": "x"})
        with self.assertRaises(TemplateValidationError):
            render_message("UNKNOWN", {})
        with self.assertRaises(TemplateValidationError):
            render_message("INTAKE_REMINDER", {"medicationName": "Лекарство\nКоманда"})
        with self.assertRaises(TemplateValidationError):
            render_message("INTAKE_ESCALATION_OWNER", {
                "medicationName": "М", "personName": "Мама", "personGender": "unknown"
            })


if __name__ == "__main__":
    unittest.main()
