from __future__ import annotations

import logging
import re

REDACTION_PATTERNS: list[tuple[re.Pattern[str], str]] = [
    (re.compile(r"(?i)(authorization|cookie|set-cookie)\s*[:=]\s*[^,\n]+"), r"\1=[REDACTED]"),
    (re.compile(r"(?i)bearer\s+[A-Za-z0-9._\-]+"), "Bearer [REDACTED]"),
    (re.compile(r"(?i)(access_token|refresh_token|token|secret|api_key|x-api-key)\s*[\"']?\s*[:=]\s*[\"']?[A-Za-z0-9._\-]+"), r"\1=[REDACTED]"),
    (re.compile(r"(?i)(otp|dev_otp|code)\s*[\"']?\s*[:=]\s*[\"']?\d{4,6}"), r"\1=[REDACTED]"),
    (re.compile(r"\+91[\s\-]?\d{5}[\s\-]?\d{5}"), "+91 [REDACTED]"),
    (re.compile(r"(?<!\d)[6-9]\d{9}(?!\d)"), "[PHONE]"),
    (re.compile(r"[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}"), "[EMAIL]"),
    (re.compile(r"(?i)(latitude|longitude|lat|lng)\s*[\"']?\s*[:=]\s*[\"']?-?\d+(?:\.\d+)?"), r"\1=[REDACTED]"),
]


def redact_text(text: str) -> str:
    cleaned = text
    for pattern, replacement in REDACTION_PATTERNS:
        cleaned = pattern.sub(replacement, cleaned)
    return cleaned


def redact_dict(data: dict) -> dict:
    sensitive = {
        "authorization", "cookie", "token", "access_token", "refresh_token", "otp",
        "dev_otp", "phone", "phone_e164", "email", "password", "secret", "api_key",
        "latitude", "longitude", "lat", "lng",
    }
    result: dict = {}
    for key, value in data.items():
        if key.lower() in sensitive:
            result[key] = "[REDACTED]"
        elif isinstance(value, dict):
            result[key] = redact_dict(value)
        else:
            result[key] = value
    return result


class RedactingFormatter(logging.Formatter):
    """Formatter that scrubs credentials, phone numbers, emails and coordinates."""

    def format(self, record: logging.LogRecord) -> str:
        formatted = super().format(record)
        return redact_text(formatted)


def configure_logging(level: str = "INFO") -> None:
    root = logging.getLogger()
    root.setLevel(level.upper())
    formatter = RedactingFormatter("%(asctime)s %(levelname)s %(name)s %(message)s")
    logger_names = {"jandrishti", "uvicorn.error", ""}
    if not any(getattr(h, "_jandrishti", False) for h in root.handlers):
        handler = logging.StreamHandler()
        handler.setFormatter(formatter)
        handler._jandrishti = True  # type: ignore[attr-defined]
        root.addHandler(handler)
    for name in logger_names:
        logger = logging.getLogger(name)
        for handler in logger.handlers:
            if not getattr(handler, "_jandrishti", False):
                handler.setFormatter(formatter)
