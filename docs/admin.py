#!/usr/bin/env python3
"""Small, dependency-free Mecha Mises API client. See API.md."""
import argparse
import getpass
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("method", choices=("GET", "POST", "PUT", "DELETE"))
    parser.add_argument("path", help="Path relative to /api/v1, e.g. /queues?page=1")
    parser.add_argument("--json", action="store_true", help="Read a JSON body from standard input")
    parser.add_argument("--request-id", type=uuid.UUID, help="Idempotency-Key UUID for draft publication")
    args = parser.parse_args()
    base = os.getenv("MECHA_API_URL", "http://127.0.0.1:8080/mecha_mises/api/v1").rstrip("/")
    url = urllib.parse.urlsplit(base)
    local = url.scheme == "http" and url.hostname in ("localhost", "127.0.0.1", "::1")
    if not url.hostname or url.username or (url.scheme != "https" and not local) or url.query or url.fragment:
        parser.error("Use an HTTPS API base URL or local loopback HTTP.")
    if not args.path.startswith("/") or args.path.startswith("//") or ".." in args.path.split("/"):
        parser.error("Use an API path starting with one slash.")
    if args.method == "POST" and args.path.startswith("/drafts/") and args.path.endswith("/post"):
        if not args.request_id:
            parser.error("Publishing requires --request-id UUID.")
    data = None
    if args.json:
        data = sys.stdin.buffer.read()
        json.loads(data)
    token = os.environ.get("MECHA_API_KEY") or getpass.getpass("API key: ")
    headers = {"Authorization": "Bearer " + token, "Content-Type": "application/json"}
    if args.request_id:
        headers["Idempotency-Key"] = str(args.request_id)
    request = urllib.request.Request(base + args.path, data=data, method=args.method, headers=headers)
    with urllib.request.build_opener(NoRedirect).open(request, timeout=180) as response:
        payload = response.read()
        if response.status != 204:
            sys.stdout.buffer.write(payload + b"\n")


if __name__ == "__main__":
    try:
        main()
    except urllib.error.HTTPError as error:
        sys.exit(f"HTTP {error.code}")
    except (ValueError, OSError):
        sys.exit("Invalid input or connection failure. Check the operation status before retrying.")
