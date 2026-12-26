"""Unit and HTTP handler tests for the Safe Browsing backend."""

from __future__ import annotations

import io
import json
import os
import unittest
from http import HTTPStatus
from unittest.mock import patch
from urllib.error import HTTPError, URLError
from urllib.request import Request

from server import (
    API_KEY_ENV_VAR,
    GROQ_API_KEY_ENV_VAR,
    HOST,
    PORT,
    SafeBrowsingRequestHandler,
    _normalize_category_response,
    validate_http_url,
)


class _FakeHTTPResponse:
    def __init__(self, payload: dict) -> None:
        self._body = json.dumps(payload).encode("utf-8")

    def read(self) -> bytes:
        return self._body

    def __enter__(self) -> "_FakeHTTPResponse":
        return self

    def __exit__(self, exc_type, exc, tb) -> bool:
        return False


class _RetainedBytesIO(io.BytesIO):
    """BytesIO that keeps its buffer accessible after BaseHTTPRequestHandler closes wfile."""

    def close(self) -> None:
        self.flush()


class _FakeSocket:
    def __init__(self, raw_request: bytes) -> None:
        self._rfile = io.BytesIO(raw_request)
        self.wfile = _RetainedBytesIO()

    def makefile(self, mode: str, *args, **kwargs):
        if "r" in mode:
            return self._rfile
        return self.wfile

    def sendall(self, data: bytes) -> None:
        self.wfile.write(data)

    def close(self) -> None:
        pass


class _TestableHandler(SafeBrowsingRequestHandler):
    def log_message(self, format: str, *args) -> None:  # noqa: A002
        pass


class ValidateUrlTests(unittest.TestCase):
    def test_accepts_http_and_https_urls(self) -> None:
        self.assertEqual(validate_http_url("http://example.com"), "http://example.com")
        self.assertEqual(
            validate_http_url("  https://example.com/path?a=1#frag  "),
            "https://example.com/path?a=1#frag",
        )
        self.assertEqual(
            validate_http_url("HTTP://EXAMPLE.COM:8080/a"),
            "HTTP://EXAMPLE.COM:8080/a",
        )

    def test_rejects_invalid_urls(self) -> None:
        invalid_inputs = [
            None,
            123,
            "",
            "   ",
            "example.com",
            "ftp://example.com/file",
            "javascript:alert(1)",
            "https://",
            "https:///path",
            "https://example.com/has space",
            "https://example.com:99999",
        ]
        for bad in invalid_inputs:
            with self.subTest(bad=bad):
                with self.assertRaises(ValueError):
                    validate_http_url(bad)


class CheckEndpointTests(unittest.TestCase):
    def test_default_bind_constants(self) -> None:
        self.assertEqual(HOST, "127.0.0.1")
        self.assertEqual(PORT, 8000)

    def _dispatch(
        self,
        method: str,
        path: str,
        body: bytes = b"",
        headers: dict[str, str] | None = None,
    ) -> tuple[int, dict[str, str], dict]:
        request_headers = {"Host": "127.0.0.1:8000"}
        if body:
            request_headers["Content-Type"] = "application/json"
            request_headers["Content-Length"] = str(len(body))
        if headers:
            request_headers.update(headers)

        header_lines = "".join(f"{k}: {v}\r\n" for k, v in request_headers.items())
        raw_request = f"{method} {path} HTTP/1.1\r\n{header_lines}\r\n".encode("ascii") + body

        fake_sock = _FakeSocket(raw_request)
        _TestableHandler(fake_sock, ("127.0.0.1", 54321), None)

        raw_response = fake_sock.wfile.getvalue()
        head_bytes, resp_body = raw_response.split(b"\r\n\r\n", 1)
        head_lines = head_bytes.decode("iso-8859-1").split("\r\n")
        status_code = int(head_lines[0].split(" ", 2)[1])
        resp_headers: dict[str, str] = {}
        for line in head_lines[1:]:
            if ":" in line:
                k, v = line.split(":", 1)
                resp_headers[k.strip().lower()] = v.strip()

        return status_code, resp_headers, json.loads(resp_body.decode("utf-8"))

    def _post_check(self, raw_body: bytes, path: str = "/check") -> tuple[int, dict]:
        status, _, payload = self._dispatch("POST", path, body=raw_body)
        return status, payload

    def test_missing_api_key_returns_clear_error(self) -> None:
        with patch.dict(os.environ, {}, clear=True):
            status, body = self._post_check(
                json.dumps({"url": "https://example.com"}).encode("utf-8")
            )

        self.assertEqual(status, HTTPStatus.INTERNAL_SERVER_ERROR)
        self.assertIn("GOOGLE_SAFE_BROWSING_API_KEY", body["error"])

    def test_safe_url_returns_match_false(self) -> None:
        captured: dict = {}

        def fake_urlopen(req: Request, timeout: float = 10):
            captured["url"] = req.full_url
            captured["headers"] = dict(req.header_items())
            captured["timeout"] = timeout
            return _FakeHTTPResponse({"cacheDuration": "300s"})

        with patch.dict(os.environ, {API_KEY_ENV_VAR: "test-secret-key"}, clear=True):
            with patch("server.urlopen", side_effect=fake_urlopen):
                status, body = self._post_check(
                    json.dumps({"url": "https://example.com/safe"}).encode("utf-8")
                )

        self.assertEqual(status, HTTPStatus.OK)
        self.assertEqual(body, {"match": False, "threatTypes": []})
        self.assertTrue(
            captured["url"].startswith("https://safebrowsing.googleapis.com/v5alpha1/urls:search?")
        )
        self.assertIn("alt=json", captured["url"])
        self.assertNotIn("test-secret-key", captured["url"])
        headers_lower = {k.lower(): v for k, v in captured["headers"].items()}
        self.assertEqual(headers_lower.get("x-goog-api-key"), "test-secret-key")

    def test_matched_url_returns_match_true_and_threat_types(self) -> None:
        upstream_payload = {
            "threats": [
                {
                    "url": "https://testsafebrowsing.appspot.com/s/phishing.html",
                    "threatTypes": ["SOCIAL_ENGINEERING", "MALWARE"],
                },
                {
                    "url": "testsafebrowsing.appspot.com/",
                    "threatTypes": ["SOCIAL_ENGINEERING"],
                },
            ],
            "cacheDuration": "300s",
        }

        with patch.dict(os.environ, {API_KEY_ENV_VAR: "test-secret-key"}, clear=True):
            with patch("server.urlopen", return_value=_FakeHTTPResponse(upstream_payload)):
                status, body = self._post_check(
                    json.dumps({"url": "https://testsafebrowsing.appspot.com/s/phishing.html"}).encode("utf-8")
                )

        self.assertEqual(status, HTTPStatus.OK)
        self.assertEqual(
            body,
            {"match": True, "threatTypes": ["SOCIAL_ENGINEERING", "MALWARE"]},
        )

    def test_invalid_url_returns_400(self) -> None:
        with patch.dict(os.environ, {API_KEY_ENV_VAR: "test-secret-key"}, clear=True):
            status, body = self._post_check(
                json.dumps({"url": "ftp://example.com"}).encode("utf-8")
            )

        self.assertEqual(status, HTTPStatus.BAD_REQUEST)
        self.assertIn("error", body)

    def test_missing_url_field_returns_400(self) -> None:
        status, body = self._post_check(json.dumps({"other": "https://example.com"}).encode("utf-8"))
        self.assertEqual(status, HTTPStatus.BAD_REQUEST)
        self.assertIn("Missing required 'url' field", body["error"])

    def test_invalid_json_returns_400(self) -> None:
        status, body = self._post_check(b"{not-json")
        self.assertEqual(status, HTTPStatus.BAD_REQUEST)
        self.assertIn("error", body)

    def test_unreachable_google_service_returns_502_without_key_leak(self) -> None:
        secret = "super-secret-api-key-value"
        with patch.dict(os.environ, {API_KEY_ENV_VAR: secret}, clear=True):
            with patch("server.urlopen", side_effect=URLError("connection refused")):
                status, body = self._post_check(
                    json.dumps({"url": "https://example.com"}).encode("utf-8")
                )

        self.assertEqual(status, HTTPStatus.BAD_GATEWAY)
        self.assertIn("Unable to reach Google Safe Browsing service", body["error"])
        self.assertNotIn(secret, json.dumps(body))

    def test_google_timeout_returns_504(self) -> None:
        with patch.dict(os.environ, {API_KEY_ENV_VAR: "test-secret-key"}, clear=True):
            with patch("server.urlopen", side_effect=URLError(TimeoutError("timed out"))):
                status, body = self._post_check(
                    json.dumps({"url": "https://example.com"}).encode("utf-8")
                )

        self.assertEqual(status, HTTPStatus.GATEWAY_TIMEOUT)
        self.assertIn("Timed out", body["error"])

    def test_google_http_error_returns_502_without_key_leak(self) -> None:
        secret = "super-secret-api-key-value"
        err_stream = io.BytesIO(
            json.dumps({"error": {"code": 403, "message": "API key not valid."}}).encode("utf-8")
        )
        http_err = HTTPError(
            url="https://safebrowsing.googleapis.com/v5alpha1/urls:search",
            code=403,
            msg="Forbidden",
            hdrs=None,
            fp=err_stream,
        )

        with patch.dict(os.environ, {API_KEY_ENV_VAR: secret}, clear=True):
            with patch("server.urlopen", side_effect=http_err):
                status, body = self._post_check(
                    json.dumps({"url": "https://example.com"}).encode("utf-8")
                )

        self.assertEqual(status, HTTPStatus.BAD_GATEWAY)
        self.assertIn("HTTP 403", body["error"])
        self.assertNotIn(secret, json.dumps(body))

    def test_get_check_returns_405(self) -> None:
        status, headers, body = self._dispatch("GET", "/check")
        self.assertEqual(status, HTTPStatus.METHOD_NOT_ALLOWED)
        self.assertEqual(headers.get("allow"), "POST")
        self.assertIn("error", body)

    def test_unknown_path_returns_404(self) -> None:
        status, body = self._post_check(b'{"url":"https://example.com"}', path="/other")
        self.assertEqual(status, HTTPStatus.NOT_FOUND)
        self.assertIn("error", body)

    def test_wsgi_app_post_check_and_405(self) -> None:
        from server import app as wsgi_app

        captured: list[tuple[str, list[tuple[str, str]]]] = []

        def start_response(status: str, headers: list[tuple[str, str]]) -> None:
            captured.append((status, headers))

        payload = json.dumps({"url": "https://example.com"}).encode("utf-8")
        environ = {
            "REQUEST_METHOD": "POST",
            "PATH_INFO": "/check",
            "CONTENT_LENGTH": str(len(payload)),
            "wsgi.input": io.BytesIO(payload),
        }
        with patch.dict(os.environ, {API_KEY_ENV_VAR: "test-key"}, clear=True):
            with patch("server.urlopen", return_value=_FakeHTTPResponse({})):
                chunks = wsgi_app(environ, start_response)
        self.assertTrue(captured[0][0].startswith("200 "))
        self.assertEqual(json.loads(b"".join(chunks).decode("utf-8")), {"match": False, "threatTypes": []})

        captured.clear()
        get_chunks = wsgi_app(
            {"REQUEST_METHOD": "GET", "PATH_INFO": "/check"},
            start_response,
        )
        self.assertTrue(captured[0][0].startswith("405 "))
        self.assertIn("error", json.loads(b"".join(get_chunks).decode("utf-8")))

    def test_categorize_missing_groq_key_returns_500(self) -> None:
        with patch.dict(os.environ, {}, clear=True):
            status, body = self._post_check(
                json.dumps({"url": "https://lionsgateplay.com/"}).encode("utf-8"),
                path="/categorize",
            )
        self.assertEqual(status, HTTPStatus.INTERNAL_SERVER_ERROR)
        self.assertIn("GROQ_API_KEY", body["error"])

    def test_categorize_returns_category_and_sends_only_host(self) -> None:
        captured: dict = {}

        def fake_urlopen(req: Request, timeout: float = 10):
            captured["url"] = req.full_url
            captured["headers"] = {k.lower(): v for k, v in req.header_items()}
            captured["body"] = json.loads(req.data.decode("utf-8"))
            return _FakeHTTPResponse(
                {"choices": [{"message": {"content": "Entertainment & Streaming"}}]}
            )

        with patch.dict(os.environ, {GROQ_API_KEY_ENV_VAR: "test-groq-key"}, clear=True):
            with patch("server.urlopen", side_effect=fake_urlopen):
                status, body = self._post_check(
                    json.dumps({"url": "https://www.lionsgateplay.com/watch?token=secret123"}).encode("utf-8"),
                    path="/categorize",
                )

        self.assertEqual(status, HTTPStatus.OK)
        self.assertEqual(
            body,
            {
                "host": "www.lionsgateplay.com",
                "category": "Entertainment & Streaming",
                "isShortLink": False,
            },
        )
        self.assertEqual(captured["headers"].get("authorization"), "Bearer test-groq-key")
        sent_messages = json.dumps(captured["body"]["messages"])
        self.assertIn("www.lionsgateplay.com", sent_messages)
        self.assertNotIn("secret123", sent_messages)

    def test_categorize_short_link_sets_flag(self) -> None:
        with patch.dict(os.environ, {GROQ_API_KEY_ENV_VAR: "test-groq-key"}, clear=True):
            with patch(
                "server.urlopen",
                return_value=_FakeHTTPResponse(
                    {"choices": [{"message": {"content": "25. Redirect / Short Link"}}]}
                ),
            ):
                status, body = self._post_check(
                    json.dumps({"url": "https://bit.ly/abc"}).encode("utf-8"),
                    path="/categorize",
                )

        self.assertEqual(status, HTTPStatus.OK)
        self.assertEqual(body["category"], "Redirect / Short Link")
        self.assertTrue(body["isShortLink"])

    def test_categorize_unknown_output_falls_back_to_unknown(self) -> None:
        self.assertEqual(_normalize_category_response("Something Random"), "Unknown")
        self.assertEqual(_normalize_category_response("  Gambling & Betting. "), "Gambling & Betting")

    def test_categorize_groq_error_does_not_leak_key(self) -> None:
        secret = "gsk_super_secret_key"
        err_stream = io.BytesIO(
            json.dumps({"error": {"message": "Invalid API Key"}}).encode("utf-8")
        )
        http_err = HTTPError(
            url="https://api.groq.com/openai/v1/chat/completions",
            code=401,
            msg="Unauthorized",
            hdrs=None,
            fp=err_stream,
        )
        with patch.dict(os.environ, {GROQ_API_KEY_ENV_VAR: secret}, clear=True):
            with patch("server.urlopen", side_effect=http_err):
                status, body = self._post_check(
                    json.dumps({"url": "https://example.com"}).encode("utf-8"),
                    path="/categorize",
                )

        self.assertEqual(status, HTTPStatus.BAD_GATEWAY)
        self.assertIn("HTTP 401", body["error"])
        self.assertNotIn(secret, json.dumps(body))

    def test_categorize_get_returns_405(self) -> None:
        status, headers, body = self._dispatch("GET", "/categorize")
        self.assertEqual(status, HTTPStatus.METHOD_NOT_ALLOWED)
        self.assertEqual(headers.get("allow"), "POST")
        self.assertIn("error", body)


if __name__ == "__main__":
    unittest.main()
