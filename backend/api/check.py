"""Vercel Python Serverless Function entrypoint for POST /api/check (and /check)."""

from __future__ import annotations

import os
import sys

# Ensure backend/server.py is importable when Vercel loads api/check.py.
_BACKEND_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if _BACKEND_DIR not in sys.path:
    sys.path.insert(0, _BACKEND_DIR)

from server import SafeBrowsingRequestHandler  # noqa: E402


class handler(SafeBrowsingRequestHandler):
    """Vercel serverless handler delegating to SafeBrowsingRequestHandler."""
