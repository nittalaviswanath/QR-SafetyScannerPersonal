# QR Safety Scanner Local Backend

A lightweight Python 3 standard-library HTTP server that checks URLs against the **Google Safe Browsing API v5 (`v5alpha1/urls:search`)**.

- Binds to `127.0.0.1:8000`
- Exposes `POST /check`
- Uses only Python 3's standard library (no third-party packages required)
- Reads the API key exclusively from the `GOOGLE_SAFE_BROWSING_API_KEY` environment variable

## API Reference

### `POST /check`

**Request body:**

```json
{
  "url": "https://example.com"
}
```

- Validates that `url` is a non-empty `http` or `https` URL with a valid host.

**Success responses (`200 OK`):**

- No threats found:

```json
{
  "match": false,
  "threatTypes": []
}
```

- Threat matched:

```json
{
  "match": true,
  "threatTypes": ["SOCIAL_ENGINEERING"]
}
```

**Error responses:**

- `400 Bad Request`: Missing/invalid JSON or invalid/non-HTTP(S) `url`
- `404 Not Found`: Unknown path
- `405 Method Not Allowed`: Non-`POST` request to `/check`
- `500 Internal Server Error`: `GOOGLE_SAFE_BROWSING_API_KEY` environment variable is missing
- `502 Bad Gateway` / `504 Gateway Timeout`: Google Safe Browsing API returned an error, timed out, or could not be reached

## Running Locally

1. **Open a terminal** and navigate to the `backend` folder:

   ```bash
   cd /Users/siva/AndroidStudioProjects/QRSafetyScanner/backend
   ```

2. **Verify Python 3 is available:**

   ```bash
   python3 --version
   ```

3. **Set your Google Safe Browsing API key in the current shell session** (do not commit it or save it into any source file):

   ```bash
   export GOOGLE_SAFE_BROWSING_API_KEY="your-api-key-here"
   ```

   *(Make sure the **Safe Browsing API** is enabled for that key in Google Cloud Console.)*

4. **Start the server:**

   ```bash
   python3 server.py
   ```

   You should see:

   ```text
   Listening on http://127.0.0.1:8000
   ```

5. **Test the endpoint in another terminal:**

   - Safe URL:

     ```bash
     curl -s -X POST http://127.0.0.1:8000/check \
       -H "Content-Type: application/json" \
       -d '{"url": "https://example.com"}'
     ```

   - Known Google Safe Browsing test phishing URL:

     ```bash
     curl -s -X POST http://127.0.0.1:8000/check \
       -H "Content-Type: application/json" \
       -d '{"url": "https://testsafebrowsing.appspot.com/s/phishing.html"}'
     ```

6. **Connecting from Android (optional):**

   - **Android Emulator:** Use `http://10.0.2.2:8000/check` (maps to host `127.0.0.1:8000`).
   - **Physical Android device over USB:** Run `adb reverse tcp:8000 tcp:8000`, then use `http://127.0.0.1:8000/check` from the device.

## Running Tests

```bash
python3 -m unittest discover -s /Users/siva/AndroidStudioProjects/QRSafetyScanner/backend -v
```
