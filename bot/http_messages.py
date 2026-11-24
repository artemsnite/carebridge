import hmac
import logging
from collections.abc import Mapping

from aiohttp import web

from message_templates import TemplateValidationError, render_message, validate_message_text


LOGGER = logging.getLogger(__name__)
BOT_KEY = web.AppKey("bot", object)
INTERNAL_TOKEN_KEY = web.AppKey("internal_token", str)


def _read_request(data: object) -> tuple[int, str]:
    if not isinstance(data, dict):
        raise TemplateValidationError("Body must be an object")

    chat_id = data.get("chatId")
    if isinstance(chat_id, bool) or not isinstance(chat_id, (int, str)):
        raise TemplateValidationError("Invalid chatId")
    try:
        parsed_id = int(chat_id)
    except ValueError as exc:
        raise TemplateValidationError("Invalid chatId") from exc
    if parsed_id == 0:
        raise TemplateValidationError("Invalid chatId")

    if "text" in data:
        if "template" in data or "parameters" in data:
            raise TemplateValidationError("Provide text or template, not both")
        return parsed_id, validate_message_text(data["text"])

    if "template" not in data or "parameters" not in data:
        raise TemplateValidationError("Missing message body")
    if not isinstance(data["parameters"], Mapping):
        raise TemplateValidationError("Parameters must be an object")
    return parsed_id, render_message(data["template"], data["parameters"])


async def send_message_handler(request: web.Request) -> web.Response:
    expected_token = request.app.get(INTERNAL_TOKEN_KEY, "")
    supplied_token = request.headers.get("X-Internal-Token", "")
    if not expected_token or not hmac.compare_digest(supplied_token, expected_token):
        raise web.HTTPUnauthorized()

    try:
        data = await request.json()
        chat_id, text = _read_request(data)
    except (ValueError, TypeError, KeyError):
        raise web.HTTPBadRequest(text="Invalid request") from None

    bot = request.app[BOT_KEY]
    try:
        await bot.send_message(chat_id=chat_id, text=text)
    except Exception:
        LOGGER.exception("Telegram send failed")
        raise web.HTTPBadGateway() from None

    return web.Response(status=202)
