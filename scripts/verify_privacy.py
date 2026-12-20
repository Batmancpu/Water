#!/usr/bin/env python3
"""Fail closed when the Android app regains runtime network or telemetry paths."""
from pathlib import Path
import argparse
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
FORBIDDEN_DEPENDENCIES = re.compile(
    r"(?:firebase-analytics|firebase-crashlytics|sentry-android|"
    r"com\.amplitude|com\.mixpanel|com\.segment\.analytics|"
    r"com\.adjust\.sdk|com\.bugsnag|com\.datadog|newrelic)", re.I
)
FORBIDDEN_RUNTIME_APIS = re.compile(
    r"(?:java\.net\.(?:URL|HttpURLConnection|Socket)|"
    r"okhttp3\.|retrofit2\.|io\.ktor\.client|"
    r"FirebaseCrashlytics|Sentry\.capture|MixpanelAPI|Amplitude\.getInstance)",
)
errors = []

def fail(path, message):
    errors.append(f"{path.relative_to(ROOT)}: {message}")

for path in [ROOT / "sample/src/main/AndroidManifest.xml", *ROOT.glob("glasmio-*/src/main/AndroidManifest.xml")]:
    text = path.read_text(encoding="utf-8")
    if "android.permission.INTERNET" in text:
        fail(path, "declares INTERNET permission")

for path in [*ROOT.glob("*.gradle.kts"), *ROOT.glob("**/*.gradle.kts"), *ROOT.glob("**/*.toml")]:
    if "build" in path.parts or ".gradle" in path.parts:
        continue
    if FORBIDDEN_DEPENDENCIES.search(path.read_text(encoding="utf-8")):
        fail(path, "contains a known analytics/crash-reporting dependency")

for root in [ROOT / "sample/src/main", *ROOT.glob("glasmio-*/src/main")]:
    for path in root.rglob("*"):
        if path.suffix not in {".kt", ".java"}:
            continue
        text = path.read_text(encoding="utf-8")
        match = FORBIDDEN_RUNTIME_APIS.search(text)
        if match:
            fail(path, f"contains a network/reporting API reference ({match.group(0)})")

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--variant", choices=("debug", "demo"), default="debug")
args = parser.parse_args()
intermediates = ROOT / "sample/build/intermediates"
manifests = [
    path for path in intermediates.rglob("AndroidManifest.xml")
    if "merged_manifest" in path.parts or "merged_manifests" in path.parts
    if args.variant in path.parts and "androidTest" not in path.as_posix() and "/test/" not in path.as_posix()
]
if not manifests:
    errors.append(f"no merged {args.variant} application manifest found under sample/build/intermediates")
for path in manifests:
    text = path.read_text(encoding="utf-8")
    if "android.permission.INTERNET" in text:
        fail(path, "merged application manifest declares INTERNET permission")

if errors:
    print("Privacy/offline audit FAILED:")
    print("\n".join(f"- {error}" for error in errors))
    sys.exit(1)
print(f"Privacy/offline audit passed for {args.variant}: source manifests, app source, dependency declarations, and {len(manifests)} merged manifest(s) contain no runtime network permission or known telemetry client.")
