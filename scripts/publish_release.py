#!/usr/bin/env python3
"""
Publica o APK release do Lumi Home no MinIO (bucket/prefixo configurados no .env)
usando apenas biblioteca padrão do Python 3 e AWS Signature V4 (path-style).
"""

import argparse
import datetime as dt
import hashlib
import hmac
import json
import pathlib
import sys
import urllib.error
import urllib.parse
import urllib.request

EMPTY_SHA256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"


def load_env(path: pathlib.Path) -> dict[str, str]:
    if not path.exists():
        raise FileNotFoundError(f".env não encontrado em {path}")
    values: dict[str, str] = {}
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        values[k.strip()] = v.strip().strip('"').strip("'")
    return values


def resolve_object_key(prefix: str, relative_key: str) -> str:
    clean_prefix = prefix.strip().lstrip("/")
    if clean_prefix and not clean_prefix.endswith("/"):
        clean_prefix += "/"
    clean_key = relative_key.strip().lstrip("/")
    if not clean_prefix or clean_key.startswith(clean_prefix):
        return clean_key
    return f"{clean_prefix}{clean_key}"


def hmac_sha256(key: bytes, msg: str) -> bytes:
    return hmac.new(key, msg.encode("utf-8"), hashlib.sha256).digest()


def derive_signing_key(secret_key: str, date_stamp: str, region: str, service: str = "s3") -> bytes:
    k_date = hmac_sha256(("AWS4" + secret_key).encode("utf-8"), date_stamp)
    k_region = hmac_sha256(k_date, region)
    k_service = hmac_sha256(k_region, service)
    return hmac_sha256(k_service, "aws4_request")


def sign_request(
    method: str,
    endpoint: str,
    region: str,
    bucket: str,
    object_key: str,
    access_key: str,
    secret_key: str,
    payload_sha256: str,
    content_type: str | None = None,
    extra_headers: dict[str, str] | None = None,
) -> tuple[str, dict[str, str]]:
    endpoint = endpoint.rstrip("/")
    parsed = urllib.parse.urlparse(endpoint)
    default_port = 443 if parsed.scheme == "https" else 80
    host = f"{parsed.hostname}:{parsed.port}" if parsed.port and parsed.port != default_port else parsed.hostname

    segments = [bucket.strip("/")] + [s for s in object_key.lstrip("/").split("/") if s]
    encoded_path = "/" + "/".join(urllib.parse.quote(seg, safe="~") for seg in segments)
    url = f"{endpoint}{encoded_path}"

    now = dt.datetime.now(dt.timezone.utc)
    amz_date = now.strftime("%Y%m%dT%H%M%SZ")
    date_stamp = now.strftime("%Y%m%d")

    headers: dict[str, str] = {
        "host": host,
        "x-amz-content-sha256": payload_sha256,
        "x-amz-date": amz_date,
    }
    if content_type:
        headers["content-type"] = content_type
    if extra_headers:
        for k, v in extra_headers.items():
            headers[k.lower()] = v

    sorted_keys = sorted(headers.keys())
    canonical_headers = "".join(f"{k}:{headers[k]}\n" for k in sorted_keys)
    signed_headers = ";".join(sorted_keys)

    canonical_request = "\n".join([
        method.upper(),
        encoded_path,
        "",
        canonical_headers,
        signed_headers,
        payload_sha256,
    ])
    credential_scope = f"{date_stamp}/{region}/s3/aws4_request"
    string_to_sign = "\n".join([
        "AWS4-HMAC-SHA256",
        amz_date,
        credential_scope,
        hashlib.sha256(canonical_request.encode("utf-8")).hexdigest(),
    ])
    sig_key = derive_signing_key(secret_key, date_stamp, region, "s3")
    signature = hmac.new(sig_key, string_to_sign.encode("utf-8"), hashlib.sha256).hexdigest()

    headers["Authorization"] = (
        f"AWS4-HMAC-SHA256 Credential={access_key}/{credential_scope}, "
        f"SignedHeaders={signed_headers}, Signature={signature}"
    )
    # urllib fills Host automatically from URL.
    send_headers = {k: v for k, v in headers.items() if k != "host"}
    return url, send_headers


def s3_put(
    endpoint: str,
    region: str,
    bucket: str,
    object_key: str,
    access_key: str,
    secret_key: str,
    data: bytes,
    content_type: str,
) -> int:
    payload_sha = hashlib.sha256(data).hexdigest()
    url, headers = sign_request(
        method="PUT",
        endpoint=endpoint,
        region=region,
        bucket=bucket,
        object_key=object_key,
        access_key=access_key,
        secret_key=secret_key,
        payload_sha256=payload_sha,
        content_type=content_type,
    )
    req = urllib.request.Request(url, data=data, headers=headers, method="PUT")
    with urllib.request.urlopen(req, timeout=180) as resp:
        return resp.status


def s3_get(
    endpoint: str,
    region: str,
    bucket: str,
    object_key: str,
    access_key: str,
    secret_key: str,
    range_header: str | None = None,
) -> tuple[int, bytes]:
    extra = {"range": range_header} if range_header else None
    url, headers = sign_request(
        method="GET",
        endpoint=endpoint,
        region=region,
        bucket=bucket,
        object_key=object_key,
        access_key=access_key,
        secret_key=secret_key,
        payload_sha256=EMPTY_SHA256,
        extra_headers=extra,
    )
    req = urllib.request.Request(url, headers=headers, method="GET")
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.status, resp.read()


def main() -> int:
    parser = argparse.ArgumentParser(description="Publica release Lumi Home no MinIO.")
    parser.add_argument("--env", default=".env", help="Caminho para o arquivo .env")
    parser.add_argument("--apk", default="app/build/outputs/apk/release/app-release.apk", help="Caminho do APK release")
    parser.add_argument("--version-code", type=int, required=True, help="versionCode do APK")
    parser.add_argument("--version-name", required=True, help="versionName do APK")
    parser.add_argument("--notes", default="", help="Notas da versão")
    parser.add_argument("--verify", action="store_true", help="Valida leitura com credenciais READ após upload")
    args = parser.parse_args()

    env = load_env(pathlib.Path(args.env))
    endpoint = env["S3_ENDPOINT"]
    region = env.get("S3_REGION", "us-east-1") or "us-east-1"
    bucket = env["S3_BUCKET"]
    prefix = env["S3_PREFIX"]
    write_key = env["S3_WRITE_ACCESS_KEY_ID"]
    write_secret = env["S3_WRITE_SECRET_ACCESS_KEY"]
    read_key = env.get("S3_READ_ACCESS_KEY_ID", write_key)
    read_secret = env.get("S3_READ_SECRET_ACCESS_KEY", write_secret)

    apk_path = pathlib.Path(args.apk)
    if not apk_path.exists():
        print(f"ERRO: APK não encontrado: {apk_path}", file=sys.stderr)
        return 1

    apk_bytes = apk_path.read_bytes()
    sha256 = hashlib.sha256(apk_bytes).hexdigest()
    size_bytes = len(apk_bytes)
    published_at = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

    apk_rel = f"releases/lumihome-{args.version_name}-{args.version_code}.apk"
    apk_key = resolve_object_key(prefix, apk_rel)
    manifest_key = resolve_object_key(prefix, "latest.json")

    manifest = {
        "versionCode": args.version_code,
        "versionName": args.version_name,
        "apkKey": apk_rel,
        "sha256": sha256,
        "sizeBytes": size_bytes,
        "publishedAt": published_at,
        "releaseNotes": args.notes,
    }
    manifest_bytes = json.dumps(manifest, indent=2, ensure_ascii=False).encode("utf-8")

    try:
        print(f"Enviando APK ({size_bytes / (1024 * 1024):.2f} MB) para {bucket}/{apk_key} ...")
        st_apk = s3_put(
            endpoint, region, bucket, apk_key, write_key, write_secret,
            apk_bytes, "application/vnd.android.package-archive",
        )
        print(f"APK enviado (HTTP {st_apk})")

        print(f"Enviando manifesto para {bucket}/{manifest_key} ...")
        st_man = s3_put(
            endpoint, region, bucket, manifest_key, write_key, write_secret,
            manifest_bytes, "application/json",
        )
        print(f"Manifesto enviado (HTTP {st_man})")

        if args.verify:
            st_r, body = s3_get(endpoint, region, bucket, manifest_key, read_key, read_secret)
            parsed = json.loads(body.decode("utf-8"))
            st_range, head_bytes = s3_get(
                endpoint, region, bucket, apk_key, read_key, read_secret, range_header="bytes=0-3"
            )
            print(
                f"Verificação READ ok: manifest HTTP {st_r} (v{parsed['versionName']}/{parsed['versionCode']}), "
                f"APK Range HTTP {st_range} ({len(head_bytes)} bytes, magic={head_bytes[:2]!r})"
            )
    except urllib.error.HTTPError as e:
        err_body = e.read().decode("utf-8", errors="replace")[:400]
        print(f"ERRO HTTP {e.code}: {err_body}", file=sys.stderr)
        return 1

    print(f"Publicado com sucesso: v{args.version_name} (build {args.version_code}), sha256={sha256}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
