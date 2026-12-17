"""Run once per minute on a host independent of the bot server."""
import json
import os
from pathlib import Path
import sys
import urllib.parse
import urllib.request


def healthy(url):
    try:
        with urllib.request.urlopen(url, timeout=8) as response:
            return response.status == 200 and json.load(response)["status"] == "UP"
    except (OSError, ValueError, KeyError, TypeError):
        return False


def telegram(text):
    token = os.environ["TELEGRAM_TOKEN"]
    message = {"chat_id": os.environ["TELEGRAM_CHAT_ID"], "text": text}
    url = f"https://api.telegram.org/bot{token}/sendMessage"
    with urllib.request.urlopen(url, urllib.parse.urlencode(message).encode(), timeout=8) as response:
        if not json.load(response)["ok"]:
            raise OSError("Delivery failed")


def update(path, online, send):
    state = json.loads(path.read_text()) if path.exists() else {"failed": 0, "alerted": False}
    state["failed"] = 0 if online else state["failed"] + 1
    if online and state["alerted"]:
        send("Mecha Mises · Dienst wieder erreichbar.")
        state["alerted"] = False
    elif state["failed"] >= 2 and not state["alerted"]:
        send("Mecha Mises · Dienst nicht erreichbar. Health-Check zweimal fehlgeschlagen.")
        state["alerted"] = True
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(state))
    temp.replace(path)


if __name__ == "__main__":
    try:
        update(Path(os.environ["MONITOR_STATE"]), healthy(os.environ["HEALTH_URL"]), telegram)
    except (OSError, ValueError, KeyError, TypeError):
        # Do not log request URLs: Telegram URLs contain the bot token.
        sys.exit("Monitor failed. Check state directory, configuration and Telegram delivery.")
