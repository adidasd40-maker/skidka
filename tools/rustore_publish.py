"""Публикация обновления «СкидКа» в RuStore через Publishing API.

Полный цикл: токен -> черновик версии -> загрузка APK -> отправка на модерацию.

Ключ подписи берётся из файла, выгруженного в RuStore Консоли
(«Разработчик» -> «API RuStore»), в формате Base64 (PKCS#8).

Пример:
    python tools/rustore_publish.py \
        --version-name 1.2.4 --version-code 7 \
        --whats-new "Исправлены названия макетов" \
        --apk "E:/Карты/SkidKa-1.2.4.apk" \
        --mode moderate
"""

from __future__ import annotations

import argparse
import base64
import datetime
import json
import sys
from pathlib import Path

import requests
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding

AUTH_URL = "https://public-api-m.rustore.ru/public/auth/"
API = "https://public-api.rustore.ru/public/v1/application"

DEFAULT_KEY = r"E:\Карты\Текстовый документ.txt"
DEFAULT_KEY_ID = "2351035454"
DEFAULT_PACKAGE = "ru.bereza.skidka"
DEFAULT_APP_NAME = "СкидКа"


def step(text: str) -> None:
    print(f"==> {text}", flush=True)


def fail(text: str) -> None:
    print(f"ОШИБКА: {text}", file=sys.stderr, flush=True)
    sys.exit(1)


def get_token(key_file: str, key_id: str) -> str:
    step(f"Получаю токен RuStore API (keyId {key_id})")

    raw = Path(key_file).read_text(encoding="utf-8").strip()
    key = serialization.load_der_private_key(base64.b64decode(raw), password=None)

    timestamp = datetime.datetime.now().astimezone().isoformat(timespec="milliseconds")
    signature = base64.b64encode(
        key.sign((key_id + timestamp).encode(), padding.PKCS1v15(), hashes.SHA512())
    ).decode()

    payload = {"keyId": key_id, "timestamp": timestamp, "signature": signature}
    try:
        response = requests.post(AUTH_URL, json=payload, timeout=30)
    except requests.exceptions.SSLError:
        # в этом окружении цепочка сертификатов хоста авторизации не проверяется
        response = requests.post(AUTH_URL, json=payload, timeout=30, verify=False)
    if not response.ok:
        fail(
            "не удалось получить токен "
            f"({response.status_code}): {response.text[:200]}\n"
            "Проверьте, что файл ключа соответствует ID ключа в Консоли и не был перевыпущен."
        )

    data = response.json()
    body = data.get("body") or data
    token = body.get("jwe")
    if not token:
        fail(f"в ответе нет токена: {json.dumps(data, ensure_ascii=False)[:300]}")
    step(f"Токен получен, действует {body.get('ttl')} сек")
    return token


def create_draft(token: str, package: str, app_name: str, whats_new: str) -> int:
    step("Создаю черновик версии")
    response = requests.post(
        f"{API}/{package}/version",
        headers={"Public-Token": token},
        json={
            "appName": app_name,
            "appType": "MAIN",
            "whatsNew": whats_new,
            "publishType": "INSTANTLY",
        },
        timeout=60,
    )
    data = response.json() if response.content else {}
    if not response.ok:
        fail(f"черновик не создан ({response.status_code}): {response.text[:300]}")

    payload = data.get("content", data.get("body", data))
    version_id = payload if isinstance(payload, int) else (payload or {}).get("versionId")
    if not version_id:
        fail(f"в ответе нет versionId: {json.dumps(data, ensure_ascii=False)[:300]}")

    step(f"Черновик создан, versionId = {version_id}")
    return int(version_id)


def upload_apk(token: str, package: str, version_id: int, apk: Path) -> None:
    step(f"Загружаю APK ({apk.stat().st_size / 1024 / 1024:.1f} МБ)")
    with apk.open("rb") as handle:
        response = requests.post(
            f"{API}/{package}/version/{version_id}/apk",
            headers={"Public-Token": token},
            params={"isMainApk": "true", "servicesType": "Unknown"},
            files={"file": (apk.name, handle, "application/vnd.android.package-archive")},
            timeout=900,
        )
    if not response.ok:
        fail(f"APK не загружен ({response.status_code}): {response.text[:300]}")
    step("APK загружен")




def upload_screenshots(token: str, package: str, version_id: int, folder: str) -> None:
    path = Path(folder)
    files = sorted(p for p in path.glob("*.png")) + sorted(p for p in path.glob("*.jpg"))
    if not files:
        return
    step(f"Загружаю скриншоты: {len(files)} шт.")
    for ordinal, file in enumerate(files, start=1):
        with file.open("rb") as handle:
            response = requests.post(
                f"{API}/{package}/version/{version_id}/image/screenshot/PORTRAIT/{ordinal}",
                headers={"Public-Token": token},
                files={"file": (file.name, handle, "image/png")},
                timeout=180,
            )
        if not response.ok:
            fail(
                f"скриншот {file.name} не загружен ({response.status_code}): {response.text[:200]}\n"
                "Скриншоты принимаются только для черновика версии."
            )
    step("Скриншоты загружены")

def send_to_moderation(token: str, package: str, version_id: int, priority: int) -> None:
    step(f"Отправляю версию {version_id} на модерацию (приоритет {priority})")
    response = requests.post(
        f"{API}/{package}/version/{version_id}/commit",
        headers={"Public-Token": token},
        params={"priorityUpdate": priority},
        timeout=120,
    )
    if not response.ok:
        fail(f"модерация не запущена ({response.status_code}): {response.text[:300]}")
    print()
    print(f"Готово: версия отправлена на модерацию (versionId {version_id}).")


def main() -> None:
    parser = argparse.ArgumentParser(description="RuStore Publishing API")
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--version-code", required=True, type=int)
    parser.add_argument("--apk", required=True)
    parser.add_argument("--whats-new", required=True)
    parser.add_argument("--mode", choices=["draft", "moderate"], default="moderate")
    parser.add_argument("--skip-upload", action="store_true",
                        help="не загружать APK, черновик уже содержит файл")
    parser.add_argument("--version-id", type=int, default=0,
                        help="переиспользовать существующий черновик")
    parser.add_argument("--screenshots", default="", help="каталог с PNG 1080x1920")
    parser.add_argument("--key-file", default=DEFAULT_KEY)
    parser.add_argument("--key-id", default=DEFAULT_KEY_ID)
    parser.add_argument("--package", default=DEFAULT_PACKAGE)
    parser.add_argument("--app-name", default=DEFAULT_APP_NAME)
    parser.add_argument("--priority", type=int, default=3)
    args = parser.parse_args()

    apk = Path(args.apk)
    if not apk.exists():
        fail(f"APK не найден: {apk}")
    if len(args.whats_new) > 500:
        fail(f"«Что нового» длиннее 500 символов ({len(args.whats_new)})")
    if not Path(args.key_file).exists():
        fail(f"файл ключа не найден: {args.key_file}")

    step(f"Версия {args.version_name} ({args.version_code}), пакет {args.package}")

    token = get_token(args.key_file, args.key_id)
    version_id = args.version_id or create_draft(
        token, args.package, args.app_name, args.whats_new
    )
    if args.version_id:
        step(f"Использую существующий черновик {version_id}")
    if not args.skip_upload:
        upload_apk(token, args.package, version_id, apk)

    if args.screenshots:
        upload_screenshots(token, args.package, version_id, args.screenshots)

    if args.mode == "draft":
        print()
        print(f"Черновик {version_id} готов, APK загружен. На модерацию не отправлялся.")
        return

    send_to_moderation(token, args.package, version_id, args.priority)


if __name__ == "__main__":
    main()
