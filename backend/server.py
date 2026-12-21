#!/usr/bin/env python3
"""Local HTTP backend for checking URLs against Google Safe Browsing API v5."""

from __future__ import annotations

import json
import os
import socket
import sys
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

HOST = "127.0.0.1"
PORT = 8000
API_KEY_ENV_VAR = "GOOGLE_SAFE_BROWSING_API_KEY"
SAFE_BROWSING_URLS_SEARCH_ENDPOINT = "https://safebrowsing.googleapis.com/v5alpha1/urls:search"
CHECK_PATHS = ("/check",)
REQUEST_TIMEOUT_SECONDS = 10
MAX_REQUEST_BODY_BYTES = 16 * 1024


class SafeBrowsingConfigError(Exception):
    """Raised when required server configuration is missing."""


class SafeBrowsingUpstreamError(Exception):
    """Raised when Google Safe Browsing cannot be reached or returns an error."""

    def __init__(self, message: str, status_code: int = HTTPStatus.BAD_GATEWAY) -> None:
        super().__init__(message)
        self.status_code = status_code


def validate_http_url(value: Any) -> str:
    """Validate that value is a non-empty HTTP or HTTPS URL and return it."""
    if not isinstance(value, str):
        raise ValueError("Field 'url' must be a string.")

    url = value.strip()
    if not url:
        raise ValueError("Field 'url' must not be empty.")

    if any(ch.isspace() or ord(ch) < 32 for ch in url):
        raise ValueError("Field 'url' must not contain whitespace or control characters.")

    try:
        parsed = urlsplit(url)
        port = parsed.port
    except ValueError as exc:
        raise ValueError("Field 'url' is not a valid URL.") from exc

    if parsed.scheme.lower() not in ("http", "https"):
        raise ValueError("Field 'url' must use the http or https scheme.")

    if not parsed.netloc or not parsed.hostname:
        raise ValueError("Field 'url' must include a valid host.")

    if port is not None and not (1 <= port <= 65535):
        raise ValueError("Field 'url' contains an out-of-range port.")

    return url


def get_api_key() -> str:
    """Read the Google Safe Browsing API key strictly from the environment."""
    api_key = os.environ.get(API_KEY_ENV_VAR, "").strip()
    if not api_key:
        raise SafeBrowsingConfigError(
            f"Missing {API_KEY_ENV_VAR} environment variable."
        )
    return api_key


def _extract_google_error_message(raw_body: bytes) -> str | None:
    """Extract a safe error description from a Google API JSON error payload."""
    if not raw_body:
        return None
    try:
        payload = json.loads(raw_body.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError):
        return None

    if not isinstance(payload, dict):
        return None

    error_obj = payload.get("error")
    if isinstance(error_obj, dict):
        message = error_obj.get("message")
        if isinstance(message, str) and message.strip():
            return message.strip()
    return None


def check_url_with_safe_browsing(url: str, timeout: float = REQUEST_TIMEOUT_SECONDS) -> dict[str, Any]:
    """Query Google Safe Browsing API v5alpha1 urls.search for a single URL."""
    api_key = get_api_key()

    query = urlencode([("urls", url), ("alt", "json")])
    request_url = f"{SAFE_BROWSING_URLS_SEARCH_ENDPOINT}?{query}"

    req = Request(
        request_url,
        method="GET",
        headers={
            "Accept": "application/json",
            "X-Goog-Api-Key": api_key,
        },
    )

    try:
        with urlopen(req, timeout=timeout) as resp:
            raw_body = resp.read()
    except HTTPError as exc:
        err_body = b""
        try:
            err_body = exc.read()
        except OSError:
            pass
        google_msg = _extract_google_error_message(err_body)
        if exc.code in (HTTPStatus.UNAUTHORIZED, HTTPStatus.FORBIDDEN):
            detail = f": {google_msg}" if google_msg else ""
            raise SafeBrowsingUpstreamError(
                f"Google Safe Browsing rejected the request (HTTP {exc.code}){detail}",
                status_code=HTTPStatus.BAD_GATEWAY,
            ) from None
        detail = f": {google_msg}" if google_msg else ""
        raise SafeBrowsingUpstreamError(
            f"Google Safe Browsing returned HTTP {exc.code}{detail}",
            status_code=HTTPStatus.BAD_GATEWAY,
        ) from None
    except (TimeoutError, socket.timeout):
        raise SafeBrowsingUpstreamError(
            "Timed out while contacting Google Safe Browsing service.",
            status_code=HTTPStatus.GATEWAY_TIMEOUT,
        ) from None
    except URLError as exc:
        reason = getattr(exc, "reason", None)
        if isinstance(reason, (TimeoutError, socket.timeout)):
            raise SafeBrowsingUpstreamError(
                "Timed out while contacting Google Safe Browsing service.",
                status_code=HTTPStatus.GATEWAY_TIMEOUT,
            ) from None
        raise SafeBrowsingUpstreamError(
            "Unable to reach Google Safe Browsing service.",
            status_code=HTTPStatus.BAD_GATEWAY,
        ) from None
    except OSError:
        raise SafeBrowsingUpstreamError(
            "Network error while contacting Google Safe Browsing service.",
            status_code=HTTPStatus.BAD_GATEWAY,
        ) from None

    try:
        data = json.loads(raw_body.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError):
        raise SafeBrowsingUpstreamError(
            "Received invalid JSON from Google Safe Browsing service.",
            status_code=HTTPStatus.BAD_GATEWAY,
        ) from None

    if not isinstance(data, dict):
        raise SafeBrowsingUpstreamError(
            "Received unexpected response format from Google Safe Browsing service.",
            status_code=HTTPStatus.BAD_GATEWAY,
        )

    threats = data.get("threats") or []
    if not isinstance(threats, list):
        raise SafeBrowsingUpstreamError(
            "Received unexpected 'threats' format from Google Safe Browsing service.",
            status_code=HTTPStatus.BAD_GATEWAY,
        )

    threat_types: list[str] = []
    seen: set[str] = set()
    for threat in threats:
        if not isinstance(threat, dict):
            continue
        raw_types = threat.get("threatTypes") or []
        if not isinstance(raw_types, list):
            continue
        for item in raw_types:
            if isinstance(item, str) and item and item not in seen:
                seen.add(item)
                threat_types.append(item)

    matched = len(threats) > 0
    return {
        "match": matched,
        "threatTypes": threat_types,
    }


def _process_request(
    method: str,
    raw_path: str,
    content_length_header: str | None,
    read_body,
) -> tuple[int, dict[str, str], dict[str, Any]]:
    """Shared request router for both the local HTTP server and WSGI app."""
    path = urlsplit(raw_path).path
    upper_method = method.upper()

    if upper_method != "POST":
        if path in CHECK_PATHS:
            return (
                HTTPStatus.METHOD_NOT_ALLOWED,
                {"Allow": "POST"},
                {"error": "Method not allowed. Use POST /check."},
            )
        return HTTPStatus.NOT_FOUND, {}, {"error": "Not found."}

    if path not in CHECK_PATHS:
        return HTTPStatus.NOT_FOUND, {}, {"error": "Not found."}

    if content_length_header is None or content_length_header == "":
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Missing Content-Length header."}

    try:
        content_length = int(content_length_header)
    except ValueError:
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Invalid Content-Length header."}

    if content_length <= 0:
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Request body must not be empty."}

    if content_length > MAX_REQUEST_BODY_BYTES:
        return (
            HTTPStatus.REQUEST_ENTITY_TOO_LARGE,
            {},
            {"error": f"Request body exceeds maximum size of {MAX_REQUEST_BODY_BYTES} bytes."},
        )

    raw_body = read_body(content_length)
    if len(raw_body) != content_length:
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Incomplete request body."}

    try:
        parsed = json.loads(raw_body.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError):
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Request body must be valid UTF-8 JSON."}

    if not isinstance(parsed, dict):
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Request body must be a JSON object."}

    if "url" not in parsed:
        return HTTPStatus.BAD_REQUEST, {}, {"error": "Missing required 'url' field."}

    try:
        validated_url = validate_http_url(parsed["url"])
    except ValueError as exc:
        return HTTPStatus.BAD_REQUEST, {}, {"error": str(exc)}

    try:
        result = check_url_with_safe_browsing(validated_url)
    except SafeBrowsingConfigError as exc:
        return HTTPStatus.INTERNAL_SERVER_ERROR, {}, {"error": str(exc)}
    except SafeBrowsingUpstreamError as exc:
        return exc.status_code, {}, {"error": str(exc)}

    return HTTPStatus.OK, {}, result


def app(environ: dict[str, Any], start_response) -> list[bytes]:
    """Top-level WSGI application entrypoint for Vercel and WSGI servers."""
    method = environ.get("REQUEST_METHOD", "GET")
    raw_path = environ.get("PATH_INFO", "/")
    content_length = environ.get("CONTENT_LENGTH")
    wsgi_input = environ.get("wsgi.input")

    def read_body(length: int) -> bytes:
        if wsgi_input is None:
            return b""
        return wsgi_input.read(length)

    status_code, extra_headers, payload = _process_request(
        method=method,
        raw_path=raw_path,
        content_length_header=content_length,
        read_body=read_body,
    )
    body = json.dumps(payload).encode("utf-8")
    status_phrase = HTTPStatus(status_code).phrase
    headers = [
        ("Content-Type", "application/json; charset=utf-8"),
        ("Content-Length", str(len(body))),
        *extra_headers.items(),
    ]
    start_response(f"{int(status_code)} {status_phrase}", headers)
    return [body]


class SafeBrowsingRequestHandler(BaseHTTPRequestHandler):
    """HTTP request handler exposing POST /check."""

    server_version = "QRSafetyScannerBackend/1.0"

    def _send_json(self, status_code: int, payload: dict[str, Any], extra_headers: dict[str, str] | None = None) -> None:
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        if extra_headers:
            for header_name, header_value in extra_headers.items():
                self.send_header(header_name, header_value)
        self.end_headers()
        self.wfile.write(body)

    def _dispatch(self) -> None:
        status_code, extra_headers, payload = _process_request(
            method=self.command,
            raw_path=self.path,
            content_length_header=self.headers.get("Content-Length"),
            read_body=self.rfile.read,
        )
        self._send_json(status_code, payload, extra_headers=extra_headers or None)

    def do_POST(self) -> None:
        self._dispatch()

    def do_GET(self) -> None:
        self._dispatch()

    def do_PUT(self) -> None:
        self._dispatch()

    def do_DELETE(self) -> None:
        self._dispatch()

    def do_PATCH(self) -> None:
        self._dispatch()

    def do_OPTIONS(self) -> None:
        self._dispatch()


def create_server(host: str = HOST, port: int = PORT) -> ThreadingHTTPServer:
    """Create and return the configured ThreadingHTTPServer instance."""
    return ThreadingHTTPServer((host, port), SafeBrowsingRequestHandler)


def main() -> None:
    if not os.environ.get(API_KEY_ENV_VAR, "").strip():
        print(
            f"Warning: {API_KEY_ENV_VAR} is not set. /check requests will return an error until it is configured.",
            file=sys.stderr,
        )

    server = create_server(HOST, PORT)
    print(f"Listening on http://{HOST}:{PORT}")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nShutting down server...")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
