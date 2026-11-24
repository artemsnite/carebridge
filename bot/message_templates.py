from collections.abc import Mapping


MAX_TELEGRAM_TEXT_LENGTH = 4096
MAX_PARAMETER_LENGTH = 256


class TemplateValidationError(ValueError):
    pass


TEMPLATE_FIELDS: dict[str, tuple[frozenset[str], frozenset[str]]] = {
    "INTAKE_REMINDER": (
        frozenset({"medicationName"}),
        frozenset({"personDative"}),
    ),
    "INTAKE_ESCALATION_OWNER": (
        frozenset({"medicationName"}),
        frozenset({"personName", "personGender", "nextRecipientDative"}),
    ),
    "INTAKE_ESCALATION_CIRCLE": (
        frozenset({"medicationName"}),
        frozenset({"personName", "personGender"}),
    ),
    "SOS_ALERT": (
        frozenset({"personName", "address"}),
        frozenset(),
    ),
    "SOS_REPEAT": (
        frozenset({"personName", "address"}),
        frozenset(),
    ),
}


def validate_message_text(text: object) -> str:
    if not isinstance(text, str) or not text.strip():
        raise TemplateValidationError("Message text must be a non-empty string")
    if len(text) > MAX_TELEGRAM_TEXT_LENGTH:
        raise TemplateValidationError("Message text is too long")
    return text


def _not_marked(params: Mapping[str, str]) -> str:
    medication = params["medicationName"]
    name = params.get("personName")
    gender = params.get("personGender", "neutral")
    if name and gender in {"female", "male"}:
        verb = "отметила" if gender == "female" else "отметил"
        return f"{name} не {verb} {medication}."
    return f"Приём {medication} ещё не отмечен."


def render_message(template: str, parameters: Mapping[str, object]) -> str:
    if not isinstance(template, str) or template not in TEMPLATE_FIELDS:
        raise TemplateValidationError("Unknown message template")
    if not isinstance(parameters, Mapping):
        raise TemplateValidationError("Parameters must be an object")

    required, optional = TEMPLATE_FIELDS[template]
    if set(parameters) - (required | optional) or not required.issubset(parameters):
        raise TemplateValidationError("Wrong parameters for message template")

    params: dict[str, str] = {}
    for key, value in parameters.items():
        if (
            not isinstance(key, str)
            or not isinstance(value, str)
            or not value.strip()
            or len(value) > MAX_PARAMETER_LENGTH
            or any(ord(ch) < 32 or ord(ch) == 127 for ch in value)
        ):
            raise TemplateValidationError("Invalid message parameter")
        params[key] = value.strip()

    gender = params.get("personGender")
    if gender is not None and gender not in {"female", "male", "neutral"}:
        raise TemplateValidationError("Invalid personGender")
    if gender and "personName" not in params:
        raise TemplateValidationError("personGender requires personName")

    if template == "INTAKE_REMINDER":
        person = params.get("personDative")
        beginning = f"{person} пора принять" if person else "Пора принять"
        text = f"{beginning} {params['medicationName']}.\nОтметьте приём в CareBridge."
    elif template == "INTAKE_ESCALATION_OWNER":
        text = _not_marked(params) + " Проверьте, пожалуйста, всё ли в порядке."
        next_recipient = params.get("nextRecipientDative")
        if next_recipient:
            text += f" Если отметки не будет, напишем {next_recipient}."
    elif template == "INTAKE_ESCALATION_CIRCLE":
        text = _not_marked(params) + " Пишем участникам круга. Проверьте, пожалуйста, как дела."
    elif template == "SOS_ALERT":
        text = (
            f"Сигнал SOS: {params['personName']} нужна помощь.\n"
            f"Адрес: {params['address']}\n"
            "Откройте CareBridge, чтобы ответить «Еду»."
        )
    else:
        text = (
            f"Напоминание о SOS: {params['personName']} нужна помощь. "
            "Пока никто не ответил «Еду».\n"
            f"Адрес: {params['address']}\n"
            "Откройте CareBridge, чтобы ответить."
        )

    return validate_message_text(text)
